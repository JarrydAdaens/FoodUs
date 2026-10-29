"""Saved-evidence aggregates and paired comparisons; no ranking or provider selection."""
import statistics
from collections import Counter
from artifacts import sha
from scoring import grade_case

def stats(values):
    return {"count": len(values), "total": sum(values), "mean": statistics.mean(values) if values else None,
            "minimum": min(values) if values else None, "maximum": max(values) if values else None,
            "variance": statistics.pvariance(values) if values else None}

def identity(loaded):
    r, c = loaded["run"], loaded["effective"]
    fixture_set = sorted([{"caseId": x["entry"]["caseId"], "repeat": x["entry"]["repeat"],
                           "imageSha256": x["entry"]["imageSha256"], "expectedSha256": x["entry"]["expectedSha256"]}
                          for x in loaded["cases"]], key=lambda x: (x["caseId"], x["repeat"]))
    fields = ("schemaVersion", "runnerVersion", "productionSources", "runnerSources", "visionPromptVersion",
              "visionPromptSha256", "labelPromptVersion", "labelPromptSha256", "baselinePromptVersion",
              "baselinePromptSha256", "lane", "mode", "synthetic", "classifierIncluded", "timingBoundary")
    result = {key: r.get(key) for key in fields}
    result["fixtures"] = fixture_set
    result["gradingThreshold"] = loaded["threshold"]
    result["effectiveConfig"] = c
    result["grounding"] = sorted({x["actual"].get("grounding") or "none" for x in loaded["cases"]})
    result["fixtureVersions"] = sorted({x["truth"]["fixtureVersion"] for x in loaded["cases"]})
    return result

def token_summary(calls, applicable):
    if not applicable:
        return None
    ai = [c for c in calls if c["step"] != "OCR"]
    fields = {}
    for key in ("input", "output", "total"):
        values = [(c.get("tokens") or {}).get(key) for c in ai]
        available = [v for v in values if v is not None]
        fields[key] = {"availableTotal": sum(available) if available else None,
                       "availableCalls": len(available), "attemptedCalls": len(ai),
                       "complete": bool(ai) and len(available) == len(ai)}
    return fields

def component_cost(calls, component, applicable):
    if not applicable:
        return None
    selected = [c for c in calls if (c["step"] == "OCR") == (component == "ocr")]
    known = [c[component + "Cost"] for c in selected if c.get(component + "Cost") is not None]
    groups = {}
    for value in known:
        key = (value["currency"], value["provenance"])
        groups[key] = groups.get(key, 0) + value["amount"]
    currencies = {v["currency"] for v in known}
    complete = bool(selected) and len(known) == len(selected) and len(currencies) == 1
    return {"attemptedCalls": len(selected), "availableCalls": len(known), "unavailableCalls": len(selected) - len(known),
            "complete": complete, "currency": next(iter(currencies)) if len(currencies) == 1 else None,
            "total": sum(v["amount"] for v in known) if complete else None,
            "availableComponents": [{"currency": k[0], "provenance": k[1], "amount": v}
                                    for k, v in sorted(groups.items())],
            "pricingBasis": dict(Counter(c.get("pricingBasis", "unavailable") for c in selected)),
            "scope": "attempted external calls only; failed route/stage remains visible"}

def cost_summary(calls, lane):
    ai = component_cost(calls, "ai", lane != "B")
    ocr = component_cost(calls, "ocr", lane in ("B", "C"))
    active = [v for v in (ai, ocr) if v is not None]
    currencies = {v["currency"] for v in active}
    complete = all(v["complete"] for v in active) and len(currencies) == 1
    return {"ai": ai, "ocr": ocr,
            "combined": {"complete": complete, "amount": sum(v["total"] for v in active) if complete else None,
                         "currency": next(iter(currencies)) if complete else None,
                         "reason": None if complete else "Unavailable component, absent call evidence, or mixed currencies",
                         "scope": "selected lane only; C excludes classifier; no cross-run splice"}}

def repeats(cases, grades):
    result = []
    ids = sorted({c["entry"]["caseId"] for c in cases})
    for case_id in ids:
        selected = [c for c in cases if c["entry"]["caseId"] == case_id]
        selected_grades = [g for g in grades if g["caseId"] == case_id]
        ocr = [c["ocr"] for c in selected]
        available = [text for text in ocr if text is not None]
        result.append({"caseId": case_id, "requestedRepeats": len(selected), "availableTexts": len(available),
                       "unavailableTexts": len(ocr) - len(available),
                       "rawTextIdentical": len(set(available)) == 1 if len(available) == len(ocr) and available else None,
                       "textSha256EachRepeat": [{"repeat": c["entry"]["repeat"],
                                                "sha256": sha(c["ocr"].encode("utf-8")) if c["ocr"] is not None else None}
                                               for c in selected],
                       "factRecoveryEachRepeat": [{"repeat": g["repeat"], "score": g["score"], "pass": g["pass"],
                                                   "criticalErrors": g["criticalErrors"],
                                                   "factRecovery": g["ocrFactRecovery"]} for g in selected_grades],
                       "score": stats([g["score"] for g in selected_grades]),
                       "latencyMilliseconds": stats([g["latencyMilliseconds"] for g in selected_grades])})
    return result

def summarize(loaded, config, config_hash):
    grades = [grade_case(c, config, loaded["threshold"]) for c in loaded["cases"]]
    calls = [call for case in loaded["cases"] for call in case["trace"]["calls"]]
    ocr = [c for c in calls if c["step"] == "OCR"]
    passed = sum(g["pass"] for g in grades)
    failures = Counter(stage for g in grades for stage in set(g["failuresByStage"]))
    call_failures = Counter(c["step"] for c in calls if c["status"] != "SUCCESS")
    summary = {"artifactVersion": 1, "graderVersion": config["graderVersion"], "gradingConfigSha256": config_hash,
               "rawDirectory": str(loaded["root"]), "synthetic": loaded["run"]["synthetic"],
               "providerEvidence": not loaded["run"]["synthetic"],
               "selectionRationale": None, "liveAcceptance": "OPEN: controlled representative live comparisons and owner selection required",
               "identity": identity(loaded), "passThreshold": loaded["threshold"], "caseCount": len(grades),
               "uniqueCaseCount": len({g["caseId"] for g in grades}), "passCount": passed,
               "failureCount": len(grades) - passed, "passRate": passed / len(grades),
               "score": stats([g["score"] for g in grades]), "criticalErrors": sum(g["criticalErrors"] for g in grades),
               "criticalCaseCount": sum(g["criticalErrors"] > 0 for g in grades),
               "executionFailures": sum(g["executionStatus"] != "SUCCESS" for g in grades),
               "routeFailures": sum(not g["routeCorrect"] for g in grades), "failuresByStage": dict(failures),
               "callFailuresByStage": dict(call_failures),
               "latencyMilliseconds": stats([g["latencyMilliseconds"] for g in grades]),
               "runWallDurationMilliseconds": loaded["run"]["durationMilliseconds"],
               "stageLatencyMilliseconds": {stage: stats([c["durationMilliseconds"] for c in calls if c["step"] == stage])
                                            for stage in ("VISION", "OCR", "LABEL_PARSE")},
               "aiTokens": token_summary(calls, loaded["run"]["lane"] != "B"),
               "costs": cost_summary(calls, loaded["run"]["lane"]),
               "ocr": {"callCount": len(ocr), "latencyMilliseconds": stats([c["durationMilliseconds"] for c in ocr]),
                       "providerProcessingMilliseconds": stats([c["providerProcessingMilliseconds"] for c in ocr
                                                                if c.get("providerProcessingMilliseconds") is not None]),
                       "unavailableProcessingTimeCalls": sum(c.get("providerProcessingMilliseconds") is None for c in ocr),
                       "tokens": None},
               "repeatStability": repeats(loaded["cases"], grades),
               "inputIntegrity": {"rawSha256": loaded["before"], "truthSha256": loaded["truthBefore"],
                                  "imageVerification": "current corpus verified" if loaded["truthBefore"]
                                  else "recorded image identity only; use --truth-root to verify source bytes"},
               "caseGrades": grades}
    summary["pass"] = passed == len(grades) and summary["criticalErrors"] == 0
    return summary, grades

def differences(left, right, prefix=""):
    found = []
    if isinstance(left, dict) and isinstance(right, dict):
        for key in sorted(set(left) | set(right)):
            name = prefix + "." + key if prefix else key
            if key not in left or key not in right:
                found.append({"field": name, "left": left.get(key), "right": right.get(key)})
            else:
                found.extend(differences(left[key], right[key], name))
    elif left != right:
        found.append({"field": prefix, "left": left, "right": right})
    return found

def compare(left, right):
    delta = differences(left["identity"], right["identity"])
    # The intended candidate axes still appear explicitly; all other changes block a paired claim.
    candidate_axes = ("effectiveConfig.ai.endpoint", "effectiveConfig.ai.model",
                      "effectiveConfig.ocr.endpoint", "effectiveConfig.ocr.provider")
    price_fields = [d for d in delta if d["field"].startswith("effectiveConfig.costs")]
    blocking = [d for d in delta if d["field"] not in candidate_axes and d not in price_fields]
    price_delta = differences(left["costs"], right["costs"])
    # Different cost amounts are expected. Price/plan provenance and currencies are identity, not a score.
    provenance = lambda s: {component: None if s["costs"][component] is None else
                           [{"currency": x["currency"], "provenance": x["provenance"]}
                            for x in s["costs"][component]["availableComponents"]] for component in ("ai", "ocr")}
    prices = differences(provenance(left), provenance(right))
    config_compatible = left["gradingConfigSha256"] == right["gradingConfigSha256"]
    compatible = not blocking and config_compatible
    lg = {(g["caseId"], g["repeat"]): g for g in left["caseGrades"]}
    rg = {(g["caseId"], g["repeat"]): g for g in right["caseGrades"]}
    details = []
    for key in sorted(set(lg) | set(rg)):
        a, b = lg.get(key), rg.get(key)
        details.append({"caseId": key[0], "repeat": key[1], "left": a, "right": b,
                        "scoreDeltaRightMinusLeft": b["score"] - a["score"] if a and b else None,
                        "latencyDeltaMilliseconds": b["latencyMilliseconds"] - a["latencyMilliseconds"] if a and b else None,
                        "paired": a is not None and b is not None})
    return {"artifactVersion": 1, "job": "compare", "compatibleForPairedAccuracy": compatible,
            "compatibleForCostComparison": compatible and not prices and not price_fields
            and left["costs"]["combined"]["complete"] and right["costs"]["combined"]["complete"],
            "gradingConfigCompatible": config_compatible, "identityDifferences": delta,
            "blockingIdentityDifferences": blocking, "priceConfigDifferences": price_fields,
            "priceCurrencyProvenanceDifferences": prices, "allCostMeasurementDifferences": price_delta,
            "leftSummary": left, "rightSummary": right, "perCase": details,
            "qualityWinner": None, "selectionRationale": None,
            "interpretation": "Descriptive paired details only. C excludes classification; D is evaluation-only image claims. "
                              "A classification and C extraction are never pooled as a complete production pipeline. "
                              "Synthetic data establishes tool behavior only. Live selection acceptance remains OPEN.",
            "pass": compatible}
