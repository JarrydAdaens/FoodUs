"""Offline-only entry points. Outputs always use fresh module-local directories."""
import argparse
import json
from pathlib import Path
from artifacts import Invalid, load_config, load_run, need, plain, unchanged, unique_output, write_json
from reports import compare, summarize

class Parser(argparse.ArgumentParser):
    def error(self, message):
        raise Invalid("INVALID_ARGUMENTS")

def main(job):
    module = Path(__file__).resolve().parent.parent
    parser = Parser(description="Offline immutable nutrition " + job)
    parser.add_argument("--grading-config", type=Path, default=module / "grading-config.json")
    parser.add_argument("--truth-root", type=Path, default=None,
                        help="Optional current corpus root; verify original image/truth bytes too")
    if job == "grade":
        parser.add_argument("raw_run", nargs="?", type=Path)
        parser.add_argument("--self-test", action="store_true")
    else:
        parser.add_argument("left", type=Path)
        parser.add_argument("right", type=Path)
    output = None
    loaded = []
    try:
        args = parser.parse_args()
        config, config_hash = load_config(args.grading_config)
        if job == "grade" and args.self_test:
            need(args.raw_run is None and args.truth_root is None, "CONFLICTING_ARGUMENTS")
            from selftest import run_selftest
            output = unique_output(module, "grading-self-test")
            report = run_selftest(module, output)
            write_json(output / "report.json", report)
            code = 0 if report["pass"] else 1
        else:
            inputs = [args.raw_run] if job == "grade" else [args.left, args.right]
            need(all(v is not None for v in inputs), "MISSING_RAW_RUN")
            # Output may never be inside an input, even when malformed input selects an ancestor.
            for raw in inputs:
                need(not plain(module / "runs").is_relative_to(plain(raw)), "OUTPUT_INSIDE_RAW")
                loaded.append(load_run(raw, config, args.truth_root))
            if args.truth_root is not None:
                need(not plain(module / "runs").is_relative_to(plain(args.truth_root)), "OUTPUT_INSIDE_TRUTH")
            summaries = [summarize(item, config, config_hash) for item in loaded]
            report = summaries[0][0] if job == "grade" else compare(summaries[0][0], summaries[1][0])
            for item in loaded:
                unchanged(item)
            output = unique_output(module, job)
            # Persist grades separately; never place grade.json beside raw actual.json.
            for index, (summary, grades) in enumerate(summaries):
                base = output if job == "grade" else output / ("left" if index == 0 else "right")
                for grade in grades:
                    destination = base / grade["caseId"] / ("repeat-" + str(grade["repeat"]).zfill(3)) / "grade.json"
                    write_json(destination, grade)
                write_json(base / "summary.json", summary)
            report["inputsUnchanged"] = True
            if job == "compare":
                write_json(output / "comparison.json", report)
            for item in loaded:
                unchanged(item)
            code = 0 if report["pass"] else 1
            write_json(output / "report.json", {"artifactVersion": 1, "job": job, "pass": code == 0,
                                              "code": code, "inputsUnchanged": True,
                                              "result": "summary.json" if job == "grade" else "comparison.json"})
        print(("PASS" if code == 0 else "FAIL") + " nutrition-" + job + " code=" + str(code)
              + " report=" + str(output / "report.json"))
        return code
    except (Invalid, OSError, ValueError, TypeError, KeyError, RecursionError) as error:
        # Never echo input/provider content or credential-bearing user arguments in reports.
        code = 2 if isinstance(error, Invalid) else 4
        reason = str(error) if isinstance(error, Invalid) else "FILESYSTEM_OR_INTERNAL_REPORT_FAILURE"
        failure = {"artifactVersion": 1, "job": job, "pass": False, "code": code, "reason": reason}
        for item in loaded:
            try:
                unchanged(item)
            except Invalid:
                failure["reason"] = "RAW_OR_TRUTH_MUTATED"
                failure["code"] = code = 4
        if output is not None:
            try:
                write_json(output / "failure.json", failure)
            except OSError:
                pass
        print("FAIL nutrition-" + job + " code=" + str(code) + " reason=" + failure["reason"])
        print(json.dumps(failure, sort_keys=True))
        return code
