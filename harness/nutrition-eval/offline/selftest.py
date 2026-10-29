"""Meaningful synthetic regressions; socket APIs blocked during grade AND compare."""
import copy
import io
import json
import os
import shutil
import socket
import sys
from contextlib import redirect_stdout
from pathlib import Path
from unittest.mock import patch
from artifacts import (Invalid, bounded, inside, load_config, load_run, need, parse, plain, sha,
                       trace_valid, tree, unchanged)
from reports import compare, cost_summary, summarize
from scoring import food_fields, label_fields, ocr_fact, ocr_fields

def run_selftest(module, output):
    results, network_calls, fixtures = [], [], module / "fixtures" / "grading-v1"
    config, config_hash = load_config(module / "grading-config.json")
    fixture_before = tree(plain(fixtures), config["limits"])
    archive_bytes = bounded(fixtures / "raw-runs.json", config["limits"]["fileBytes"])
    archive = parse(archive_bytes)
    goldens = parse(bounded(fixtures / "goldens.json", 65536))
    need(goldens["rawArchiveSha256"] == sha(archive_bytes), "GOLDEN_RAW_ARCHIVE_HASH_MISMATCH")
    need("SYNTHETIC" in archive["origin"] and "Not executed" in archive["origin"], "SYNTHETIC_ORIGIN_REQUIRED")
    raw = output / "raw-inputs"
    for name, definition in archive["runs"].items():
        destination = inside(raw, name)
        for filename, text in definition["files"].items():
            target = inside(destination, filename)
            target.parent.mkdir(parents=True, exist_ok=True)
            with target.open("x", encoding="utf-8", newline="\n") as stream:
                stream.write(text)

    def blocked(*args, **kwargs):
        network_calls.append("ATTEMPTED")
        raise AssertionError("NETWORK_FORBIDDEN")

    def check(name, action):
        try:
            action()
            results.append({"name": name, "pass": True})
        except Exception as error:
            # Errors contain only trusted assertion labels, never provider response bodies.
            results.append({"name": name, "pass": False, "reason": type(error).__name__ + ": " + str(error)[:160]})

    def assert_equal(actual, expected, label):
        if actual != expected:
            raise AssertionError(label + ": expected " + repr(expected) + " got " + repr(actual))

    def rejected(path, expected=None, tuning=None):
        try:
            load_run(path, tuning or config)
        except Invalid as error:
            if expected is not None:
                assert_equal(str(error), expected, "boundary diagnostic")
            return
        raise AssertionError("Malformed artifact accepted")

    def variant(name, run_name="correct"):
        target = output / "boundary-inputs" / name
        shutil.copytree(raw / run_name, target)
        return target

    def edit(root, name, transform):
        target = root / name
        value = json.loads(target.read_text(encoding="utf-8"))
        transform(value)
        target.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    summaries, loaded = {}, {}
    with patch.object(socket, "socket", blocked), patch.object(socket, "create_connection", blocked), \
            patch.object(socket, "getaddrinfo", blocked):
        def golden_runs():
            for name in archive["runs"]:
                loaded[name] = load_run(raw / name, config)
                summary, grades = summarize(loaded[name], config, config_hash)
                summaries[name] = summary
                for key, wanted in goldens["summaries"][name].items():
                    assert_equal(summary[key], wanted, name + "." + key)
                for grade in grades:
                    if name in goldens["cases"]:
                        wanted = goldens["cases"][name][grade["caseId"]]
                        assert_equal([grade["score"], grade["pass"], grade["criticalErrors"]], wanted,
                                     name + "/" + grade["caseId"])
                unchanged(loaded[name])
            food_truth = loaded["foods"]["cases"][0]["truth"]["food"]
            plural = food_fields({"foods": [{"name": "Apples", "calories": 80}]}, food_truth)
            need(all(row["status"] == "correct" for row in plural), "HARMLESS_FOOD_PLURAL_REJECTED")
        check("raw goldens: routes/basis/optional/conversions/unknown/food tolerances/failures", golden_runs)

        def basis_penalty():
            grades = {g["caseId"]: g for g in summaries["labels"]["caseGrades"]}
            need(grades["wrong-basis"]["score"] < grades["optional-missing"]["score"] - 40, "BASIS_NOT_DOMINANT")
            need(grades["mixed-columns"]["criticalErrors"] == 1, "MIXED_COLUMN_NOT_CRITICAL")
            need(not grades["unknown-zero"]["pass"] and grades["unknown-null"]["pass"], "UNKNOWN_ZERO_COLLAPSED")
            need(any(f["status"] == "wrong_unit" for f in grades["wrong-unit"]["fields"]), "UNIT_REASON_MISSING")
            need(any(f["status"] == "wrong_value" for f in grades["wrong-value"]["fields"]), "VALUE_REASON_MISSING")
        check("wrong basis dominates optional omission; coherent alternatives; null versus zero", basis_penalty)

        def ocr_repeat():
            noisy = summaries["noisy-ocr"]["repeatStability"][0]
            assert_equal(noisy["rawTextIdentical"], False, "raw OCR identity")
            assert_equal(noisy["score"]["variance"], 0, "noisy OCR score variance")
            need(noisy["latencyMilliseconds"]["variance"] > 0, "LATENCY_VARIANCE_LOST")
            need(all(x["factRecovery"]["fraction"] == 1 for x in noisy["factRecoveryEachRepeat"]), "NOISY_FACTS_LOST")
            failed = summaries["failed-ocr-repeat"]["repeatStability"][0]
            assert_equal(failed["unavailableTexts"], 1, "missing repeated OCR")
            assert_equal(failed["rawTextIdentical"], None, "incomplete OCR identity must be unavailable")
            need(failed["score"]["minimum"] == 0 and failed["score"]["variance"] > 0, "FAILED_REPEAT_HIDDEN")
            truth = loaded["correct"]["cases"][0]["truth"]["label"]
            corrupted = ocr_fields("Per 100 g\nEnergy 100 kcal\nProtein 2 ml\nSalt 0.5g", truth)
            need(corrupted["fraction"] < 1 and any(f["status"] == "wrong_unit" for f in corrupted["fields"]),
                 "OCR_UNIT_CORRUPTION_HIDDEN")
        check("noisy OCR/repeated text identities/fact recovery and variance", ocr_repeat)

        def reviewed_scoring_boundaries():
            protein = {"field": "Proteins", "value": 2, "unit": "g"}
            for text in ("Protein 9 g Salt 2 g", "Protein -2 g", "Protein - 2 g", "Protein 9 g 2 g"):
                assert_equal(ocr_fact(text, protein), "wrong_value", "corrupted OCR cannot borrow a correct value")
            assert_equal(ocr_fact("Protein 2 g Salt 0.5 g", protein), "correct", "valid same-row nutrient ownership")
            assert_equal(ocr_fact("Salt .5 g", {"field": "Salt", "value": .5, "unit": "g"}),
                         "correct", "valid leading-dot decimal")
            for field, text, value in (("TransFats", "Trans Fat 0 g", 0),
                                       ("TransFats", "Trans Fats 0 g", 0),
                                       ("PolyunsaturatedFats", "Polyunsaturated Fats 2.5 g", 2.5),
                                       ("SaturatedFats", "Saturated Fat 0.3 g", .3)):
                assert_equal(ocr_fact(text, {"field": field, "value": value, "unit": "g"}), "correct",
                             "approved corpus heading " + field)
            need(ocr_fact("Soluble Fiber 2 g", {"field": "DietaryFiber", "value": 2, "unit": "g"}) != "correct",
                 "SOLUBLE_FIBER_BORROWED_AS_TOTAL")
            truth = copy.deepcopy(loaded["correct"]["cases"][0]["truth"]["label"])
            truth["alternatives"] = truth["alternatives"][:1]
            truth["alternatives"][0].pop("energyAlternative", None)
            truth["alternatives"][0]["facts"][0]["value"] = 350
            truth["energyAlternative"] = {"value": 1480, "unit": "kJ", "samePrintedColumn": True}
            label = copy.deepcopy(loaded["correct"]["cases"][0]["actual"]["result"]["label"])
            label["facts"][0].update(value=1480, unit="kJ", source="Energy 1480 kJ")
            rows, _ = label_fields(label, truth)
            need(all(row["status"] == "correct" for row in rows), "APPROVED_PRINTED_KJ_REJECTED")
            assert_equal(ocr_fields("Per 100 g\nEnergy 1480 kJ\nProtein 2 g\nSalt 0.5 g", truth)["fraction"], 1,
                         "approved printed kJ OCR recovery")
            for mutate in (lambda x: x.update(name=123), lambda x: x["basis"].update(column="0"),
                           lambda x: x["basis"].update(source=None), lambda x: x["facts"][0].update(extra="invalid")):
                broken = copy.deepcopy(label); mutate(broken)
                need(any(row["status"] == "schema" for row in label_fields(broken, truth)[0]),
                     "MALFORMED_OPTIONAL_SCHEMA_ACCEPTED")
        check("reviewed OCR numeric ownership, signed values, headings, printed energy and complete schema", reviewed_scoring_boundaries)

        def usage_cost():
            labels = summaries["labels"]
            need(labels["aiTokens"]["total"]["availableTotal"] == 12
                 and labels["aiTokens"]["total"]["availableCalls"] == 1
                 and not labels["aiTokens"]["total"]["complete"], "UNAVAILABLE_TOKENS_INVENTED")
            need(not labels["costs"]["combined"]["complete"] and labels["costs"]["combined"]["amount"] is None,
                 "MISSING_COST_REPORTED_COMPLETE")
            b = summaries["noisy-ocr"]
            need(b["aiTokens"] is None and b["costs"]["ai"] is None and b["ocr"]["tokens"] is None, "OCR_TOKEN_INVENTED")
            need(b["costs"]["combined"]["complete"] and b["costs"]["combined"]["amount"] == 0,
                 "DOCUMENTED_FREE_ZERO_REJECTED")
            calls = copy.deepcopy(loaded["correct"]["cases"][0]["trace"]["calls"])
            calls[1]["aiCost"]["currency"] = "AUD"
            mixed = cost_summary(calls, "C")
            need(not mixed["combined"]["complete"] and mixed["combined"]["amount"] is None, "MIXED_CURRENCY_TOTAL_INVENTED")
            need(labels["callFailuresByStage"]["LABEL_PARSE"] == 1
                 and labels["failuresByStage"]["LABEL_PARSE"] >= 1, "FAILED_STAGE_HIDDEN")
        check("partial AI usage/separate incomplete costs/documented free OCR/failed calls", usage_cost)

        def comparisons():
            same = compare(summaries["correct"], summaries["correct"])
            need(same["compatibleForPairedAccuracy"] and same["perCase"][0]["paired"], "IDENTICAL_PAIR_REJECTED")
            changed = copy.deepcopy(summaries["correct"])
            changed["identity"]["productionSources"]["synthetic/source.kt"] = "9" * 64
            need(not compare(summaries["correct"], changed)["compatibleForPairedAccuracy"], "SOURCE_MISMATCH_HIDDEN")
            changed = copy.deepcopy(summaries["correct"])
            changed["identity"]["labelPromptSha256"] = "9" * 64
            need(not compare(summaries["correct"], changed)["compatibleForPairedAccuracy"], "PROMPT_MISMATCH_HIDDEN")
            changed = copy.deepcopy(summaries["correct"])
            changed["identity"]["effectiveConfig"]["ai"]["model"] = "synthetic/other-model"
            candidate = compare(summaries["correct"], changed)
            need(candidate["compatibleForPairedAccuracy"] and candidate["identityDifferences"], "CANDIDATE_AXIS_HIDDEN")
            changed = copy.deepcopy(summaries["correct"])
            changed["costs"]["ai"]["availableComponents"][0]["provenance"] = "Different synthetic plan"
            need(not compare(summaries["correct"], changed)["compatibleForCostComparison"], "PRICE_MISMATCH_HIDDEN")
            changed = copy.deepcopy(summaries["correct"])
            changed["gradingConfigSha256"] = "9" * 64
            need(not compare(summaries["correct"], changed)["gradingConfigCompatible"], "GRADER_MISMATCH_HIDDEN")
            lanes = compare(summaries["correct"], summaries["vision-label"])
            need(not lanes["compatibleForPairedAccuracy"] and lanes["qualityWinner"] is None, "BASELINE_POOLED")
            unpaired = compare(summaries["correct"], summaries["labels"])
            need(not unpaired["compatibleForPairedAccuracy"] and len(unpaired["perCase"]) == 13, "FAILURES_DROPPED")
        check("paired candidate identities, incompatible sources/prompts/prices/config/lanes and retained cases", comparisons)

        def threshold():
            tuning = copy.deepcopy(config); tuning["passThreshold"] = 95
            run = load_run(raw / "labels", tuning)
            summary, grades = summarize(run, tuning, "8" * 64)
            need(summary["passThreshold"] == 95 and next(g for g in grades if g["caseId"] == "wrong-unit")["pass"] is False,
                 "THRESHOLD_NOT_APPLIED")
            unchanged(run)
        check("predeclared grading threshold override without run/truth mutation", threshold)

        def malformed():
            p = variant("traversal")
            edit(p, "run.json", lambda r: r["cases"][0].update(path="../escape"))
            rejected(p, "UNSAFE_PATH")
            p = variant("absolute")
            edit(p, "run.json", lambda r: r["cases"][0].update(path="C:/escape"))
            rejected(p, "UNSAFE_PATH")
            p = variant("duplicate")
            edit(p, "run.json", lambda r: r["cases"].append(copy.deepcopy(r["cases"][0])))
            rejected(p, "DUPLICATE_CASE")
            p = variant("hash")
            edit(p, "run.json", lambda r: r["cases"][0].update(expectedSha256="9" * 64))
            rejected(p, "EXPECTED_HASH_MISMATCH")
            p = variant("image-identity")
            edit(p, "run.json", lambda r: r["cases"][0].update(imageSha256="9" * 64))
            rejected(p, "INVALID_TRUTH_IDENTITY")
            p = variant("config-hash")
            edit(p, "run.json", lambda r: r.update(configSha256="9" * 64))
            rejected(p, "CONFIG_HASH_MISMATCH")
            p = variant("missing")
            (p / "correct/repeat-001/actual.json").unlink()
            rejected(p, "MISSING_OR_OVERSIZE_FILE")
            p = variant("interrupted")
            (p / "run.json").unlink()
            rejected(p, "INTERRUPTED_RUN_NO_MANIFEST")
            p = variant("duplicate-json")
            target = p / "correct/repeat-001/actual.json"
            target.write_text(target.read_text().replace('"artifactVersion": 1', '"artifactVersion": 1, "artifactVersion": 1'),
                              encoding="utf-8")
            rejected(p, "DUPLICATE_JSON_KEY")
            p = variant("nonfinite")
            target = p / "correct/repeat-001/trace.json"
            target.write_text(target.read_text().replace('"durationMilliseconds": 30', '"durationMilliseconds": NaN'),
                              encoding="utf-8")
            rejected(p, "NONFINITE_JSON")
            p = variant("contradictory-call-status")
            edit(p, "correct/repeat-001/trace.json", lambda t: t["calls"][1].update(status="FAILURE"))
            rejected(p, "CALL_STATUS_MISMATCH")
            p = variant("missing-success-requests")
            edit(p, "correct/repeat-001/trace.json", lambda t: t.update(requests=[]))
            rejected(p, "MISSING_SUCCESS_REQUEST")
            p = variant("success-bad-http")
            edit(p, "correct/repeat-001/trace.json", lambda t: t["requests"][0].update(httpStatus=500))
            rejected(p, "MISSING_SUCCESS_REQUEST")
            preflight = copy.deepcopy(loaded["correct"]["cases"][0]["trace"])
            preflight["calls"] = [preflight["calls"][0]]
            preflight["calls"][0]["status"] = "FAILURE"
            preflight["requests"] = []
            trace_valid(preflight, "C", True, False)
            p = variant("response-path")
            edit(p, "correct/repeat-001/trace.json",
                 lambda t: t["requests"][0].update(responseFile="../response.json"))
            rejected(p, "INVALID_RESPONSE_PATH")
            p = variant("bad-ocr-tokens", "noisy-ocr")
            edit(p, "noisy/repeat-001/trace.json",
                 lambda t: t["calls"][0].update(tokens={"input": 1, "output": 2, "total": 3}))
            rejected(p, "OCR_HAS_AI_METRICS")
            p = variant("missing-repeat", "noisy-ocr")
            edit(p, "run.json", lambda r: r["cases"].pop())
            rejected(p, "MISSING_REPEAT")
            p = variant("oversize")
            with (p / "oversize.bin").open("wb") as stream:
                stream.write(b"x" * (config["limits"]["fileBytes"] + 1))
            rejected(p, "MISSING_OR_OVERSIZE_FILE")
            tuning = copy.deepcopy(config); tuning["limits"]["totalBytes"] = 10
            rejected(raw / "correct", "OVERSIZE_TREE", tuning)
        check("malformed artifact boundaries/traversal/hashes/duplicates/missing/interrupted/oversize", malformed)

        def oversized_integer_cli():
            from cli import main
            p = variant("oversized-integer")
            edit(p, "run.json", lambda r: r.update(durationMilliseconds=10**400))
            with patch.object(sys, "argv", ["grade.py", str(p)]), redirect_stdout(io.StringIO()) as stdout:
                code = main("grade")
            assert_equal(code, 2, "oversized integer stable invalid-artifact exit")
            diagnostic = json.loads(stdout.getvalue().splitlines()[-1])
            need(diagnostic["code"] == 2 and diagnostic["reason"] == "INVALID_RUN_TIMING",
                 "OVERSIZED_INTEGER_STRUCTURED_DIAGNOSTIC_MISSING")
        check("oversized JSON integer reports stable invalid-artifact CLI exit and JSON", oversized_integer_cli)

        symlink_observation = {}
        def symlink_boundary():
            p = variant("symlink")
            link = p / "linked.json"
            try:
                os.symlink(p / "run.json", link)
            except OSError:
                # Windows may forbid creating links. Still exercise the detection branch;
                # record the lack of a real OS symlink instead of claiming that runtime evidence.
                original = Path.is_symlink
                with patch.object(Path, "is_symlink", lambda candidate: candidate == p / "run.json" or original(candidate)):
                    rejected(p, "SYMLINK_PATH")
                symlink_observation["realSymlink"] = False
                symlink_observation["limit"] = "OS refused symlink creation; detection branch exercised through Path adapter."
            else:
                rejected(p, "SYMLINK_PATH")
                symlink_observation["realSymlink"] = True
        check("symlink boundary with explicit OS evidence availability", symlink_boundary)

        def current_corpus():
            p = raw / "correct"
            truth_root = output / "current-corpus"
            destination = truth_root / "correct"
            destination.mkdir(parents=True)
            expected = bounded(p / "correct/repeat-001/expected.snapshot.json", config["limits"]["fileBytes"])
            (destination / "expected.json").write_bytes(expected)
            (destination / "image.jpg").write_bytes(b"SYNTHETIC image bytes")
            # The fixture deliberately uses an all-zero image identity: it must not pass actual-byte verification.
            try:
                load_run(p, config, truth_root)
            except Invalid as error:
                assert_equal(str(error), "CURRENT_CORPUS_HASH_MISMATCH", "image bytes validation")
            else:
                raise AssertionError("Image bytes were not verified")
        check("optional current corpus verifies actual image bytes", current_corpus)

        def entry_points():
            from cli import main
            for job, arguments, wanted in (
                ("grade", [str(raw / "correct")], 0),
                ("grade", [str(raw / "labels")], 1),
                ("compare", [str(raw / "correct"), str(raw / "correct")], 0),
                ("compare", [str(raw / "correct"), str(raw / "vision-label")], 1),
                ("grade", [str(raw / "correct"), "--unknown-flag"], 2)):
                with patch.object(sys, "argv", [job + ".py"] + arguments), redirect_stdout(io.StringIO()) as stdout:
                    code = main(job)
                assert_equal(code, wanted, "stable CLI exit " + job)
                need("PASS" in stdout.getvalue() or "FAIL" in stdout.getvalue(), "COMPACT_REPORT_MISSING")
            for item in loaded.values():
                unchanged(item)
        check("real grade/compare entry points under blocked networking and immutable inputs", entry_points)

        def no_network():
            assert_equal(network_calls, [], "network attempt during offline grade/compare")
        check("zero socket/create_connection/DNS calls", no_network)

    def immutable():
        assert_equal(tree(plain(fixtures), config["limits"]), fixture_before, "committed synthetic truth/raw archive hashes")
        for item in loaded.values():
            unchanged(item)
    check("raw outputs, immutable expected truth and committed fixtures retain original SHA256 bytes", immutable)
    return {"artifactVersion": 1, "job": "grading-self-test", "synthetic": True,
            "origin": archive["origin"], "pass": all(r["pass"] for r in results),
            "checks": results, "checkCount": len(results), "networkAttempts": len(network_calls),
            "networkBoundary": "socket.socket, socket.create_connection and socket.getaddrinfo blocked during grade/compare",
            "symlinkEvidence": symlink_observation, "fixtureSha256BeforeAndAfter": fixture_before,
            "liveAcceptance": "OPEN; no endpoint/provider/model selection or observed quality winner",
            "goldenArchiveSha256": sha(archive_bytes)}
