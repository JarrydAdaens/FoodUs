"""Deterministic route/fact/schema scoring. Truth and raw source text are read only."""
import math
import re
import unicodedata
from artifacts import LABEL_FIELDS, num

MASS = {"g": 1.0, "mg": .001, "ug": .000001, "mcg": .000001, "µg": .000001, "μg": .000001}
ENERGY = {"kcal": 1.0, "kj": 1 / 4.184}
FIELDS = {
    "Energy": r"energy|calories|energie|énergie",
    "Proteins": r"proteins?|protéines?",
    "Fats": r"(?:total\s+)?fat|fats|lipides",
    "SaturatedFats": r"saturat(?:ed|es|és)(?:\s+fats?)?|saturés",
    "TransFats": r"trans\s+fats?",
    "MonounsaturatedFats": r"monounsaturated\s+fats?",
    "PolyunsaturatedFats": r"polyunsaturated\s+fats?",
    "AddedSugars": r"added\s+sugars?",
    "SolubleFiber": r"soluble\s+fib(?:re|er)",
    "InsolubleFiber": r"insoluble\s+fib(?:re|er)",
    "Omega3": r"omega\s*3", "Omega6": r"omega\s*6",
    "Carbohydrates": r"(?:total\s+)?carbohydrates?|carbs|glucides",
    "Sugars": r"(?:total\s+)?sugars?|sucres",
    "DietaryFiber": r"(?:dietary\s+)?fib(?:re|er)|fibres",
    "Sodium": r"sodium", "Salt": r"salt|sel", "Cholesterol": r"cholesterol|cholestérol",
}
NUTRIENTS = {
    "calories", "protein", "fat", "fibre", "sugar", "carbohydrates", "saturatedFats", "transFats",
    "monounsaturatedFats", "polyunsaturatedFats", "omega3", "omega6", "addedSugars", "solubleFiber",
    "insolubleFiber", "salt", "cholesterol", "caffeine", "vitaminA", "vitaminB1", "vitaminB2",
    "vitaminB3", "vitaminB5", "vitaminB6", "vitaminB7", "vitaminB9", "vitaminB12", "vitaminC",
    "vitaminD", "vitaminE", "vitaminK", "manganese", "magnesium", "potassium", "calcium",
    "copper", "zinc", "sodium", "iron", "phosphorus", "selenium", "iodine", "chromium",
}
FOOD_FIELDS = NUTRIENTS | {"name", "certainty", "description", "servingCount", "weightGrams"}
VALUE_UNIT = re.compile(r"(?<![\w.+-])([+-]?(?:\d+(?:[.,]\d+)?|[.,]\d+))\s*(kcal|kj|mcg|mg|ug|µg|μg|g|ml)(?!\w)(?!\s*%)", re.I)

def unit(v):
    return v.casefold() if isinstance(v, str) else None

def converted(value, from_unit, to_unit):
    for table in (MASS, ENERGY, {"ml": 1.0}, {"serving": 1.0}, {"item": 1.0}):
        if unit(from_unit) in table and unit(to_unit) in table:
            return value * table[unit(from_unit)] / table[unit(to_unit)]
    return None

def equal(value, expected, tolerance=0):
    return math.isclose(value, expected, abs_tol=max(tolerance, 1e-8), rel_tol=1e-10)

def value_status(actual, expected, energy_alternative=None):
    if actual is None or actual.get("value") is None:
        return "missing_required" if expected.get("required", True) else "missing_optional"
    if not num(actual.get("value")) or not isinstance(actual.get("unit"), str):
        return "schema"
    allowed = [expected]
    if expected["field"] == "Energy" and energy_alternative is not None:
        allowed.append(energy_alternative)
    compatible = False
    for target in allowed:
        value = converted(actual["value"], actual["unit"], target["unit"])
        if value is None:
            continue
        compatible = True
        if equal(value, target["value"], target.get("toleranceAbsolute", 0)):
            return "correct"
    return "wrong_value" if compatible else "wrong_unit"

def basis_status(actual, expected):
    if actual is None:
        return "missing_basis"
    if not isinstance(actual, dict) or not num(actual.get("amount")) or actual["amount"] <= 0:
        return "wrong_basis"
    if actual.get("kind") != expected["kind"]:
        return "wrong_basis"
    amount = converted(actual["amount"], actual.get("unit"), expected["unit"])
    if amount is None or not equal(amount, expected["amount"]):
        return "wrong_basis"
    metric, wanted = actual.get("servingMetric"), expected.get("servingMetric")
    if wanted is None:
        # An invented weight/volume for an explicitly unknown serving is unsafe.
        return "correct" if metric is None else "wrong_basis"
    if not isinstance(metric, dict) or not num(metric.get("value")):
        return "missing_basis" if metric is None else "wrong_basis"
    value = converted(metric["value"], metric.get("unit"), wanted["unit"])
    return "correct" if value is not None and equal(value, wanted["value"]) else "wrong_basis"

def reason(field, status, expected=None, actual=None, detail=None):
    return {"field": field, "status": status, "expected": expected, "actual": actual, "detail": detail,
            "critical": status == "wrong_basis"}

def label_shape(label):
    if set(label) != {"schema", "name", "basis", "facts"}:
        return False
    name = label["name"]
    if name is not None and (not isinstance(name, str) or not 1 <= len(name) <= 256):
        return False
    def source(value):
        return isinstance(value, str) and 1 <= len(value) <= 4096
    basis = label["basis"]
    if basis is not None:
        if not isinstance(basis, dict) or set(basis) != {"kind", "amount", "unit", "source", "column", "servingMetric"}:
            return False
        if not num(basis["amount"]) or basis["amount"] <= 0 or not source(basis["source"]) \
                or type(basis["column"]) is not int or not 0 <= basis["column"] <= 7:
            return False
        if not (basis["kind"] == "metric" and unit(basis["unit"]) in ("g", "ml")
                or basis["kind"] == "serving" and basis["unit"] == "serving" and basis["amount"] == 1
                or basis["kind"] == "whole_item" and basis["unit"] == "item" and basis["amount"] == 1):
            return False
        metric = basis["servingMetric"]
        if metric is not None and (basis["kind"] != "serving" or not isinstance(metric, dict)
                or set(metric) != {"value", "unit", "source"} or not num(metric["value"])
                or metric["value"] <= 0 or unit(metric["unit"]) not in ("g", "ml") or not source(metric["source"])):
            return False
    for fact in label["facts"]:
        if not isinstance(fact, dict) or set(fact) != {"field", "value", "unit", "source"}:
            return False
        if fact["value"] is None:
            if fact["unit"] is not None or fact["source"] is not None:
                return False
        elif not num(fact["value"]) or not isinstance(fact["unit"], str) or not 1 <= len(fact["unit"]) <= 16 \
                or not source(fact["source"]):
            return False
    return True

def energy_alternative(truth, alternative):
    return alternative.get("energyAlternative") or (truth.get("energyAlternative")
        if len(truth["alternatives"]) == 1 and (truth.get("energyAlternative") or {}).get("samePrintedColumn") is True else None)

def label_fields(label, truth):
    if not isinstance(label, dict) or label.get("schema") != "nutrition-capture-1":
        return [reason("schema", "schema", detail="Missing/unsupported label schema")], None
    facts = label.get("facts")
    if not isinstance(facts, list) or len(facts) > 100:
        return [reason("facts", "schema", detail="Expected bounded fact array")], None
    by_field, malformed = {}, []
    if not label_shape(label):
        malformed.append(reason("schema", "schema", detail="Malformed label/name/basis/fact shape"))
    for fact in facts:
        if not isinstance(fact, dict) or not isinstance(fact.get("field"), str) or fact["field"] not in LABEL_FIELDS:
            malformed.append(reason("facts", "schema", detail="Malformed or unsupported nutrient fact"))
        elif fact["field"] in by_field:
            malformed.append(reason(fact["field"], "schema", detail="Duplicate fact"))
        else:
            by_field[fact["field"]] = fact
            if fact.get("value") is not None and (not isinstance(fact.get("source"), str) or not 0 < len(fact["source"]) <= 4096):
                malformed.append(reason(fact["field"], "schema", detail="Known fact requires bounded source text"))
            if fact.get("value") is None and (fact.get("unit") is not None or fact.get("source") is not None):
                malformed.append(reason(fact["field"], "schema", detail="Unknown fact has unit/source"))
    alternatives = truth["alternatives"]
    # Select one coherent reference. Never pick the best column independently for each field.
    matched = [i for i, alternative in enumerate(alternatives)
               if basis_status(label.get("basis"), alternative["basis"]) == "correct"]
    candidates = matched or list(range(len(alternatives)))
    results = []
    for index in candidates:
        alternative = alternatives[index]
        rows = list(malformed)
        rows.append(reason("basis", basis_status(label.get("basis"), alternative["basis"]),
                           alternative["basis"], label.get("basis")))
        expected_fields = {fact["field"] for fact in alternative["facts"]}
        for expected in alternative["facts"]:
            actual = by_field.get(expected["field"])
            status = value_status(actual, expected, energy_alternative(truth, alternative))
            if status == "wrong_value":
                other_values = [f for i, a in enumerate(alternatives) if i != index
                                for f in a["facts"] if f["field"] == expected["field"]]
                if any(value_status(actual, f) == "correct" for f in other_values):
                    status = "wrong_basis"
            rows.append(reason(expected["field"], status, expected, actual))
        for field in truth.get("unknownFields", []):
            actual = by_field.get(field)
            rows.append(reason(field, "correct" if actual is None or actual.get("value") is None
                               else "fabricated_unknown", None, actual, "Printed truth is unknown"))
        for field, actual in by_field.items():
            if field not in expected_fields and field not in truth.get("unknownFields", []) and actual.get("value") is not None:
                rows.append(reason(field, "fabricated_unknown", None, actual, "No approved numeric truth for field"))
        results.append((index, rows))
    # Equivalent allowed representations of the same basis may be scored together, never disjoint columns.
    chosen = min(results, key=lambda pair: sum(row["status"] != "correct" for row in pair[1]))
    return chosen[1], chosen[0]

def normalize(text):
    return unicodedata.normalize("NFKC", text).casefold().replace("\r\n", "\n")

def field_aliases(field):
    heading = re.sub(r"([a-z])([A-Z])", r"\1 \2", field).casefold()
    return FIELDS.get(field, re.escape(heading).replace(r"\ ", r"\s+"))

NUTRIENT_HEADING = re.compile(r"(?<!\w)(?:" + "|".join(field_aliases(f) for f in sorted(LABEL_FIELDS)) + r")(?=$|[^a-zà-ÿ0-9])")

def ocr_basis(text, basis):
    normalized = normalize(text)
    if basis["kind"] == "metric":
        pattern = r"(?:per|pour|par)\s*[:()\-\s]*" + re.escape(str(basis["amount"]).removesuffix(".0"))
        pattern += r"\s*" + re.escape(basis["unit"].casefold()) + r"(?!\w)"
        if re.search(pattern, normalized):
            return "correct"
        return "wrong_basis" if re.search(r"(?:per|pour|par)\s*[:()\-\s]*\d+\s*(?:g|ml)\b", normalized) else "missing_basis"
    if basis["kind"] == "whole_item":
        found = re.search(r"(?:per|pour|par)\s*[:()\-\s]*(?:bar|bottle|package|item|pack)\b", normalized)
    else:
        found = re.search(r"(?:per\s+serving|serving\s+size|portion|per\s+portion|par\s+portion)", normalized)
    if not found:
        return "missing_basis"
    metric = basis.get("servingMetric")
    if metric is not None:
        end = normalized.find("\n", found.end())
        heading = normalized[found.end():end if end >= 0 else len(normalized)]
        next_nutrient = NUTRIENT_HEADING.search(heading)
        if next_nutrient is not None:
            heading = heading[:next_nutrient.start()]
        values = [(float(m.group(1).replace(",", ".")), m.group(2)) for m in VALUE_UNIT.finditer(heading)]
        if not any(converted(v, u, metric["unit"]) is not None
                   and equal(converted(v, u, metric["unit"]), metric["value"]) for v, u in values):
            return "wrong_basis"
    return "correct"

def ocr_fact(text, expected, energy_alternative=None):
    aliases = field_aliases(expected["field"])
    rows, candidates = normalize(text).splitlines(), []
    for row in rows:
        match = re.search(r"(?<!\w)(?:" + aliases + r")(?=$|[^a-zà-ÿ])", row)
        if match is None:
            continue
        # Fats must not accidentally use a saturated/trans-fat row, sugars an added-sugars row.
        if expected["field"] == "Fats" and re.search(r"(?:saturated|trans|monounsaturated|polyunsaturated)\s*$", row[:match.start()]):
            continue
        if expected["field"] == "Sugars" and re.search(r"added\s*$", row[:match.start()]):
            continue
        if expected["field"] == "DietaryFiber" and re.search(r"(?:in)?soluble\s*$", row[:match.start()]):
            continue
        tail = row[match.end():]
        next_nutrient = NUTRIENT_HEADING.search(tail)
        if next_nutrient is not None:
            tail = tail[:next_nutrient.start()]
        if re.search(r"[+\-−]\s*(?:\d|[.,]\d)", tail):
            return "wrong_value"
        values = list(VALUE_UNIT.finditer(tail))
        if len(values) > 1 and expected["field"] != "Energy":
            return "wrong_value"
        for m in values:
            candidates.append({"value": float(m.group(1).replace(",", ".")), "unit": m.group(2)})
    if not candidates:
        return value_status(None, expected)
    statuses = [value_status(v, expected, energy_alternative) for v in candidates]
    if statuses and all(status == "correct" for status in statuses):
        return "correct"
    return "wrong_value" if "wrong_value" in statuses else "wrong_unit"

def ocr_fields(text, truth):
    if text is None:
        return {"available": False, "alternative": None, "fields": [], "recovered": 0, "expected": 0, "fraction": None}
    candidates = []
    for i, a in enumerate(truth["alternatives"]):
        fields = [reason("basis", ocr_basis(text, a["basis"]), a["basis"])]
        for f in a["facts"]:
            fields.append(reason(f["field"], ocr_fact(text, f, energy_alternative(truth, a)), f))
        recovered = sum(f["status"] == "correct" for f in fields)
        candidates.append({"available": True, "alternative": i, "fields": fields, "recovered": recovered,
                           "expected": len(fields), "fraction": recovered / len(fields)})
    return max(candidates, key=lambda c: c["fraction"])

def food_fields(result, truth):
    foods = result.get("foods")
    if not isinstance(foods, list) or len(foods) > 100:
        return [reason("foods", "schema", detail="Expected bounded food array")]
    rows = [reason("foodCount", "correct" if truth["minimumFoods"] <= len(foods) <= truth["maximumFoods"]
                   else "semantic", {"minimum": truth["minimumFoods"], "maximum": truth["maximumFoods"]}, len(foods))]
    for i, food in enumerate(foods):
        if not isinstance(food, dict):
            rows.append(reason("food-" + str(i), "schema", detail="Expected food object")); continue
        name = food.get("name")
        valid_name = isinstance(name, str) and 0 < len(name.strip()) <= 256
        rows.append(reason("food-" + str(i) + ".name", "correct" if valid_name else "schema"))
        if set(food) - FOOD_FIELDS:
            rows.append(reason("food-" + str(i), "schema", detail="Unknown food fields"))
        for field in NUTRIENTS | {"certainty", "servingCount", "weightGrams"}:
            value = food.get(field)
            valid = num(value, True)
            if field == "certainty" and value is not None and valid:
                valid = value <= 1
            if field in ("servingCount", "weightGrams") and value is not None and valid:
                valid = value > 0
            if not valid:
                rows.append(reason("food-" + str(i) + "." + field, "schema", actual=value,
                                   detail="Expected finite nonnegative nutrient or valid optional portion"))
        if food.get("description") is not None and not isinstance(food["description"], str):
            rows.append(reason("food-" + str(i) + ".description", "schema"))
    names = " ".join(f.get("name", "") for f in foods if isinstance(f, dict) and isinstance(f.get("name"), str))
    terms = truth["anyNameTerms"]
    semantic = not terms or any(re.search(r"(?<!\w)" + re.escape(term.casefold()) + r"s?(?!\w)", normalize(names))
                                for term in terms)
    rows.append(reason("foodSemantics", "correct" if semantic else "semantic", terms, names))
    # Optional broad bounds apply to summed pictured absolute totals, never invented exact calories.
    for field, bounds in (truth.get("nutrientTolerances") or {}).items():
        values = [food.get(field) for food in foods if isinstance(food, dict)]
        total = sum(values) if len(values) == len(foods) and values and all(num(v) for v in values) else None
        status = "correct" if total is not None and bounds["minimum"] <= total <= bounds["maximum"] else "wrong_value"
        rows.append(reason(field, status, bounds, total, "Declared broad food tolerance"))
    return rows

def grade_case(case, config, threshold):
    a, truth, lane = case["actual"], case["truth"], case["actual"]["lane"]
    failures, rows, alternative = [], [], None
    actual_route = (a.get("result") or {}).get("route")
    route_ok = a["status"] == "SUCCESS" and actual_route == truth["route"]
    ocr = ocr_fields(case["ocr"], truth["label"]) if truth["route"] == "nutrition_label" and lane in ("B", "C") else None
    if a["status"] != "SUCCESS":
        rows.append(reason("execution", "execution_failure", detail=a["failure"]["category"]))
        failures.append(a["failure"]["stage"])
    elif not route_ok:
        rows.append(reason("route", "wrong_route", truth["route"], actual_route))
        failures.append("ROUTING")
    else:
        rows.append(reason("route", "correct", truth["route"], actual_route))
        if lane == "A" and truth["route"] == "nutrition_label":
            rows.append(reason("scope", "correct", detail="Classification only; label extraction is unmeasured"))
        elif lane == "B":
            rows.extend(ocr["fields"])
        elif truth["route"] == "nutrition_label":
            fields, alternative = label_fields(a["result"].get("label"), truth["label"])
            rows.extend(fields)
            if truth.get("nameRequired"):
                rows.append(reason("name", "correct" if (a["result"].get("label") or {}).get("name") else "missing_required"))
        else:
            rows.extend(food_fields(a["result"], truth["food"]))
        if any(row["status"] != "correct" for row in rows):
            failures.append("OCR" if lane == "B" else "LABEL_PARSE" if lane == "C" else "VISION")
    for row in rows:
        row["penalty"] = 0 if row["status"] == "correct" else config["penalties"][row["status"]]
    score = max(0.0, 100.0 - sum(row["penalty"] for row in rows))
    critical = sum(row["critical"] for row in rows)
    safe_schema = not any(row["status"] in ("schema", "fabricated_unknown") for row in rows)
    passed = score >= threshold and not critical and safe_schema and route_ok and a["status"] == "SUCCESS"
    return {"artifactVersion": 1, "caseId": case["entry"]["caseId"], "repeat": case["entry"]["repeat"],
            "lane": lane, "grounding": a.get("grounding"), "executionStatus": a["status"],
            "routeCorrect": route_ok, "score": score, "pass": passed, "passThreshold": threshold,
            "criticalErrors": critical, "failuresByStage": failures, "alternative": alternative,
            "fields": rows, "ocrFactRecovery": ocr,
            "latencyMilliseconds": case["trace"]["durationMilliseconds"],
            "measurementScope": "classification-only" if lane == "A" and truth["route"] == "nutrition_label"
            else "printed-fact-recovery" if lane == "B" else "structured-label" if truth["route"] == "nutrition_label"
            else "food-semantics-and-schema"}
