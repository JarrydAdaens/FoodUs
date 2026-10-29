"""Bounded immutable raw-format reader; no clients or networking imports."""
import hashlib
import json
import math
import os
import re
from pathlib import Path

LABEL_FIELDS = {"Energy", "Proteins", "Fats", "SaturatedFats", "TransFats", "MonounsaturatedFats", "PolyunsaturatedFats", "Omega3", "Omega6", "Carbohydrates", "Sugars", "AddedSugars", "DietaryFiber", "SolubleFiber", "InsolubleFiber", "Salt", "Cholesterol", "Caffeine", "VitaminA", "VitaminB1", "VitaminB2", "VitaminB3", "VitaminB5", "VitaminB6", "VitaminB7", "VitaminB9", "VitaminB12", "VitaminC", "VitaminD", "VitaminE", "VitaminK", "Manganese", "Magnesium", "Potassium", "Calcium", "Copper", "Zinc", "Sodium", "Iron", "Phosphorus", "Selenium", "Iodine", "Chromium"}

class Invalid(ValueError):
    pass

def need(ok, code):
    if not ok:
        raise Invalid(code)

def num(v, nullable=False):
    return v is None and nullable or type(v) in (int, float) and 0 <= v <= 1e15 and math.isfinite(v)

def integer(v):
    return type(v) is int and 0 <= v <= 10**15

def sha(data):
    return hashlib.sha256(data).hexdigest()

def digest(v):
    return isinstance(v, str) and re.fullmatch("[0-9a-f]{64}", v) is not None

def pairs(items):
    result = {}
    for key, value in items:
        need(key not in result, "DUPLICATE_JSON_KEY")
        result[key] = value
    return result

def parse(data):
    try:
        return json.loads(data.decode("utf-8"), object_pairs_hook=pairs,
                          parse_constant=lambda _: (_ for _ in ()).throw(Invalid("NONFINITE_JSON")))
    except (UnicodeError, json.JSONDecodeError, RecursionError):
        raise Invalid("INVALID_JSON") from None

def obj(v):
    need(isinstance(v, dict), "EXPECTED_OBJECT")
    return v

def arr(v, maximum=400):
    need(isinstance(v, list) and len(v) <= maximum, "INVALID_ARRAY")
    return v

def relative(v):
    need(isinstance(v, str) and 0 < len(v) <= 512 and "\\" not in v and ":" not in v, "UNSAFE_PATH")
    parts = v.split("/")
    need(all(re.fullmatch("[A-Za-z0-9][A-Za-z0-9._-]*", p) and p not in (".", "..") for p in parts),
         "UNSAFE_PATH")
    return parts

def plain(path):
    target = Path(os.path.abspath(path))
    for part in (target, *target.parents):
        need(not part.is_symlink() and not getattr(part, "is_junction", lambda: False)(), "SYMLINK_PATH")
        if part.exists():
            need(os.path.normcase(str(part.resolve())) == os.path.normcase(str(part)), "REDIRECTED_PATH")
    return target

def inside(root, name):
    target = plain(root.joinpath(*relative(name)))
    need(target.is_relative_to(root), "PATH_ESCAPE")
    return target

def bounded(path, maximum):
    plain(path)
    need(path.is_file() and path.stat().st_size <= maximum, "MISSING_OR_OVERSIZE_FILE")
    with path.open("rb") as stream:
        data = stream.read(maximum + 1)
    need(len(data) <= maximum, "OVERSIZE_FILE")
    return data

def tree(root, limits):
    need(root.is_dir(), "MISSING_DIRECTORY")
    found, total, entries = {}, 0, 0
    for directory, dirs, files in os.walk(root, followlinks=False):
        entries += len(dirs) + len(files)
        need(entries <= limits["files"], "OVERSIZE_TREE")
        for name in dirs + files:
            plain(Path(directory) / name)
        for name in files:
            target = Path(directory) / name
            data = bounded(target, limits["fileBytes"])
            total += len(data)
            need(total <= limits["totalBytes"] and len(found) < limits["files"], "OVERSIZE_TREE")
            found[target.relative_to(root).as_posix()] = sha(data)
    return dict(sorted(found.items()))

def read(root, name, limits):
    return obj(parse(bounded(inside(root, name), limits["fileBytes"])))

def load_config(path):
    data = bounded(plain(path), 65536)
    c = obj(parse(data))
    need(set(c) == {"schemaVersion", "graderVersion", "passThreshold", "penalties", "limits"}
         and c["schemaVersion"] == 1 and c["graderVersion"] == "nutrition-grade-1", "INVALID_GRADING_CONFIG")
    need(c["passThreshold"] is None or num(c["passThreshold"]) and c["passThreshold"] <= 100, "INVALID_THRESHOLD")
    names = {"wrong_route", "execution_failure", "wrong_basis", "missing_basis", "missing_required",
             "missing_optional", "wrong_value", "wrong_unit", "fabricated_unknown", "schema", "semantic"}
    need(set(obj(c["penalties"])) == names and all(num(v) and 0 < v <= 100 for v in c["penalties"].values()),
         "INVALID_PENALTIES")
    need(c["penalties"]["wrong_basis"] >= 10 * c["penalties"]["missing_optional"], "BASIS_PENALTY_TOO_SMALL")
    caps = {"fileBytes": 16777216, "totalBytes": 536870912, "files": 20000, "cases": 400}
    need(set(obj(c["limits"])) == set(caps)
         and all(integer(c["limits"][k]) and 0 < c["limits"][k] <= v for k, v in caps.items()), "INVALID_LIMITS")
    return c, sha(data)

def cost(v):
    if v is None:
        return
    need(set(obj(v)) == {"amount", "currency", "provenance"} and num(v["amount"])
         and isinstance(v["currency"], str) and re.fullmatch("[A-Z]{3}", v["currency"])
         and isinstance(v["provenance"], str) and 0 < len(v["provenance"]) <= 4096, "INVALID_COST")

def trace_valid(t, lane, synthetic, success):
    need(t.get("artifactVersion") == 1 and num(t.get("durationMilliseconds")), "INVALID_TRACE")
    steps = {"A": ["VISION"], "B": ["OCR"], "C": ["OCR", "LABEL_PARSE"], "D": ["VISION"]}[lane]
    calls = arr(t.get("calls"), len(steps))
    need([obj(c).get("step") for c in calls] == steps[:len(calls)]
         and (not success or len(calls) == len(steps)), "CALL_STAGE_MISMATCH")
    need(all(c.get("status") == "SUCCESS" for c in calls[:-1]) and (not success or all(c.get("status") == "SUCCESS" for c in calls)), "CALL_STATUS_MISMATCH")
    for c in calls:
        need(c.get("provider") in ("CONFIGURED_AI", "OCR_SPACE")
             and c.get("status") in ("SUCCESS", "FAILURE", "CANCELLED")
             and type(c.get("synthetic")) is bool and c["synthetic"] == synthetic, "INVALID_CALL")
        need(all(num(c.get(k)) for k in ("durationMilliseconds", "startedAtEpochMilliseconds")), "INVALID_TIMING")
        need(all(num(c.get(k), True) for k in ("imageBytes", "providerProcessingMilliseconds")), "INVALID_MEASUREMENT")
        tokens = c.get("tokens")
        if tokens is not None:
            need(set(obj(tokens)) == {"input", "output", "total"}
                 and all(v is None or integer(v) for v in tokens.values()), "INVALID_TOKENS")
            if all(tokens[k] is not None for k in ("input", "output", "total")):
                need(tokens["total"] == tokens["input"] + tokens["output"], "INCONSISTENT_TOKENS")
        if c["step"] == "OCR":
            need(c["provider"] == "OCR_SPACE" and tokens is None and c.get("model") is None
                 and c.get("aiCost") is None, "OCR_HAS_AI_METRICS")
        else:
            need(c["provider"] == "CONFIGURED_AI" and c.get("ocrCost") is None, "AI_HAS_OCR_COST")
        cost(c.get("aiCost")); cost(c.get("ocrCost"))
        need(c.get("pricingBasis") in ("provider-reported", "configured-estimate", "unavailable"), "INVALID_PRICING")
    requests = arr(t.get("requests"), len(steps))
    need(len(requests) <= len(calls), "REQUEST_CALL_MISMATCH")
    for i, request in enumerate(requests):
        obj(request)
        need(request.get("index") == i and digest(request.get("sha256")), "INVALID_REQUEST")
        status = request.get("httpStatus")
        need(status is None or type(status) is int and 100 <= status <= 599, "INVALID_HTTP_STATUS")
        need(request.get("responseFile") in (None, "response-" + str(i) + ".json"), "INVALID_RESPONSE_PATH")
    for i, call in enumerate(calls):
        if call["status"] == "SUCCESS":
            need(i < len(requests) and requests[i].get("httpStatus") is not None
                 and 200 <= requests[i]["httpStatus"] < 300, "MISSING_SUCCESS_REQUEST")
    return calls, requests

def truth_valid(t, e):
    need(t.get("schemaVersion") == 1 and t.get("caseId") == e["caseId"]
         and t.get("imageSha256") == e["imageSha256"] and t.get("manualReview") is True
         and isinstance(t.get("fixtureVersion"), str), "INVALID_TRUTH_IDENTITY")
    need(t.get("route") in ("nutrition_label", "food_estimate"), "INVALID_TRUTH_ROUTE")
    if t["route"] == "nutrition_label":
        label = obj(t.get("label"))
        alternatives = arr(label.get("alternatives"), 20)
        need(bool(alternatives), "NO_LABEL_ALTERNATIVES")
        energy = label.get("energyAlternative")
        if energy is not None:
            need(len(alternatives) == 1 and obj(energy).get("samePrintedColumn") is True
                 and num(energy.get("value")) and energy.get("unit") in ("kcal", "kJ"),
                 "INVALID_ENERGY_ALTERNATIVE")
        for a in alternatives:
            b = obj(obj(a).get("basis"))
            need(b.get("kind") in ("metric", "serving", "whole_item")
                 and num(b.get("amount")) and b["amount"] > 0 and isinstance(b.get("unit"), str), "INVALID_TRUTH_BASIS")
            m = b.get("servingMetric")
            if m is not None:
                need(num(obj(m).get("value")) and m["value"] > 0 and m.get("unit") in ("g", "ml", "mL"),
                     "INVALID_TRUTH_METRIC")
            fields = set()
            for f in arr(a.get("facts"), 100):
                obj(f)
                need(isinstance(f.get("field"), str) and f["field"] in LABEL_FIELDS and f["field"] not in fields and num(f.get("value"))
                     and f.get("unit") in (("kcal", "kJ") if f["field"] == "Energy" else ("g", "mg", "ug", "mcg", "µg", "μg")) and num(f.get("toleranceAbsolute", 0))
                     and type(f.get("required", True)) is bool, "INVALID_TRUTH_FACT")
                fields.add(f["field"])
            energy = a.get("energyAlternative")
            if energy is not None:
                need(num(obj(energy).get("value")) and energy.get("unit") in ("kcal", "kJ"), "INVALID_ENERGY_ALTERNATIVE")
        need(all(isinstance(v, str) and v in LABEL_FIELDS for v in arr(label.get("unknownFields", []), 100)), "INVALID_UNKNOWN_FIELDS")
    else:
        f = obj(t.get("food"))
        need(f.get("exactNutrition") is False and integer(f.get("minimumFoods")) and integer(f.get("maximumFoods"))
             and 0 < f["minimumFoods"] <= f["maximumFoods"] <= 100, "INVALID_FOOD_TRUTH")
        need(all(isinstance(s, str) and s for s in arr(f.get("anyNameTerms"), 100)), "INVALID_FOOD_TERMS")
        if f.get("nutrientTolerances") is not None:
            for key, tolerance in obj(f["nutrientTolerances"]).items():
                need(isinstance(key, str) and set(obj(tolerance)) == {"minimum", "maximum"}
                     and num(tolerance["minimum"]) and num(tolerance["maximum"])
                     and tolerance["minimum"] <= tolerance["maximum"], "INVALID_FOOD_TOLERANCE")

def load_run(directory, config, truth_root=None):
    root, limits = plain(directory), config["limits"]
    before = tree(root, limits)
    need("run.json" in before, "INTERRUPTED_RUN_NO_MANIFEST")
    r = read(root, "run.json", limits)
    cb = bounded(inside(root, "effective-config.json"), limits["fileBytes"])
    effective = obj(parse(cb))
    need(r.get("artifactVersion") == 1 and r.get("schemaVersion") == "nutrition-capture-1"
         and r.get("lane") in ("A", "B", "C", "D") and r.get("mode") in ("offline", "live")
         and type(r.get("synthetic")) is bool and r["synthetic"] == (r["mode"] == "offline")
         and r.get("gradingPerformed") is False and r.get("status") in ("SUCCESS", "FAILURE"), "INVALID_RUN")
    need(effective.get("schemaVersion") == 1 and effective.get("lane") == r["lane"]
         and effective.get("mode") == r["mode"], "CONFIG_IDENTITY_MISMATCH")
    need(integer(effective.get("repeats")) and 1 <= effective["repeats"] <= 20
         and num(effective.get("passThreshold")) and effective["passThreshold"] <= 100, "INVALID_EFFECTIVE_CONFIG")
    # Story36 hashes configured serializer bytes, pretty=true; writer appends one LF.
    recorded = r.get("configSha256")
    need(recorded is None and r["synthetic"] or digest(recorded)
         and recorded in (sha(cb), sha(cb[:-1]) if cb.endswith(b"\n") else sha(cb)), "CONFIG_HASH_MISMATCH")
    if not r["synthetic"]:
        for key in ("visionPromptSha256", "labelPromptSha256", "baselinePromptSha256"):
            need(digest(r.get(key)), "MISSING_PROMPT_HASH")
    for key in ("productionSources", "runnerSources"):
        sources = obj(r.get(key, {}))
        need(r["synthetic"] or bool(sources), "MISSING_SOURCE_IDENTITIES")
        for source, value in sources.items():
            relative(source); need(digest(value), "INVALID_SOURCE_HASH")
    need(num(r.get("durationMilliseconds")) and integer(r.get("maximumCallCount")), "INVALID_RUN_TIMING")
    need(type(r.get("classifierIncluded")) is bool and r["classifierIncluded"] == (r["lane"] == "A"),
         "INVALID_CLASSIFIER_BOUNDARY")
    selected = effective.get("cases", [])
    need(isinstance(selected, list) and all(isinstance(v, str) for v in selected)
         and len(selected) == len(set(selected)), "INVALID_SELECTED_CASES")
    entries = arr(r.get("cases"), limits["cases"])
    need(bool(entries), "EMPTY_RUN")
    seen, paths, cases, total_calls, truth_before = set(), set(), [], 0, {}
    fixture_identities = {}
    physical_paths = set()
    for e in entries:
        obj(e)
        case_id, repeat = e.get("caseId"), e.get("repeat")
        need(isinstance(case_id, str) and re.fullmatch("[a-z0-9][a-z0-9-]{0,79}", case_id)
             and type(repeat) is int and 1 <= repeat <= effective["repeats"], "INVALID_CASE_ID")
        relative(e.get("path"))
        key = (case_id, repeat)
        need(key not in seen and e["path"] not in paths, "DUPLICATE_CASE")
        seen.add(key); paths.add(e["path"])
        need(digest(e.get("expectedSha256")) and digest(e.get("imageSha256")), "INVALID_CASE_HASH")
        need(e.get("status") in ("SUCCESS", "FAILURE"), "INVALID_CASE_STATUS")
        identity = (e["imageSha256"], e["expectedSha256"])
        need(case_id not in fixture_identities or fixture_identities[case_id] == identity, "REPEAT_FIXTURE_MISMATCH")
        fixture_identities[case_id] = identity
        case_root = inside(root, e["path"])
        physical = os.path.normcase(str(case_root.resolve()))
        need(physical not in physical_paths, "DUPLICATE_CASE_PATH")
        physical_paths.add(physical)
        eb = bounded(inside(case_root, "expected.snapshot.json"), limits["fileBytes"])
        need(sha(eb) == e["expectedSha256"], "EXPECTED_HASH_MISMATCH")
        truth = obj(parse(eb)); truth_valid(truth, e)
        a = read(case_root, "actual.json", limits); t = read(case_root, "trace.json", limits)
        need(a.get("artifactVersion") == 1 and a.get("caseId") == case_id and a.get("lane") == r["lane"]
             and a.get("mode") == r["mode"] and a.get("status") == e["status"], "ACTUAL_IDENTITY_MISMATCH")
        success = a["status"] == "SUCCESS"
        need(success and isinstance(a.get("result"), dict) and a.get("failure") is None or not success
             and a.get("result") is None and isinstance(a.get("failure"), dict), "INVALID_ACTUAL_STATUS")
        if not success:
            need(a["failure"].get("stage") in ("VISION", "OCR", "LABEL_PARSE", "ROUTING", "PREFLIGHT")
                 and isinstance(a["failure"].get("category"), str), "INVALID_FAILURE")
        grounding = {"C": "production-ocr-source-validated", "D": "evaluation-only-image-claims-not-ocr-grounded"}
        if success and r["lane"] in grounding:
            need(a.get("grounding") == grounding[r["lane"]], "GROUNDING_MISMATCH")
        calls, requests = trace_valid(t, r["lane"], r["synthetic"], success)
        total_calls += len(calls)
        for request in requests:
            if request.get("responseFile") is not None:
                read(case_root, request["responseFile"], limits)
        ocr_path = inside(case_root, "ocr.txt")
        try:
            ocr = bounded(ocr_path, limits["fileBytes"]).decode("utf-8") if ocr_path.exists() else None
        except UnicodeError:
            raise Invalid("INVALID_OCR_UTF8") from None
        if r["lane"] == "B" and success:
            need(a["result"].get("ocrTextFile") == "ocr.txt" and ocr is not None, "MISSING_OCR")
        if r["lane"] == "C" and any(c["step"] == "OCR" and c["status"] == "SUCCESS" for c in calls):
            need(ocr is not None, "MISSING_OCR")
        if truth_root is not None:
            corpus_case = inside(plain(truth_root), case_id)
            for name, wanted in (("image.jpg", e["imageSha256"]), ("expected.json", e["expectedSha256"])):
                target = inside(corpus_case, name)
                need(sha(bounded(target, limits["fileBytes"])) == wanted, "CURRENT_CORPUS_HASH_MISMATCH")
                truth_before[str(target)] = wanted
        cases.append({"entry": e, "truth": truth, "actual": a, "trace": t, "ocr": ocr})
    ids = {e["caseId"] for e in entries}
    need(not selected or ids == set(selected), "SELECTED_CASES_MISMATCH")
    need(all((case_id, repeat) in seen for case_id in ids for repeat in range(1, effective["repeats"] + 1)),
         "MISSING_REPEAT")
    need(total_calls <= r["maximumCallCount"] <= limits["cases"] * 2, "CALL_BUDGET_MISMATCH")
    need((r["status"] == "SUCCESS") == all(c["actual"]["status"] == "SUCCESS" for c in cases), "RUN_STATUS_MISMATCH")
    threshold = config["passThreshold"] if config["passThreshold"] is not None else effective["passThreshold"]
    return {"root": root, "run": r, "effective": effective, "cases": cases, "before": before,
            "truthBefore": truth_before, "threshold": threshold, "limits": limits}

def unchanged(loaded):
    need(tree(loaded["root"], loaded["limits"]) == loaded["before"], "RAW_INPUT_MUTATED")
    for filename, wanted in loaded["truthBefore"].items():
        need(sha(bounded(Path(filename), loaded["limits"]["fileBytes"])) == wanted, "TRUTH_INPUT_MUTATED")

def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("x", encoding="utf-8", newline="\n") as stream:
        json.dump(value, stream, ensure_ascii=False, allow_nan=False, indent=2, sort_keys=True)
        stream.write("\n")

def unique_output(module, job):
    from datetime import datetime, timezone
    import uuid
    parent = plain(Path(module) / "runs" / job)
    parent.mkdir(parents=True, exist_ok=True)
    target = parent / (datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%S") + "-" + uuid.uuid4().hex)
    target.mkdir()
    return target
