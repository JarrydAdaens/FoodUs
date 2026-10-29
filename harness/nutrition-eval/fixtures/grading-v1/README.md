# Synthetic grading contracts

raw-runs.json is a hand-authored archive of six raw-format-v1 runs (27 case/repeat entries). Every latency, token, cost, image identity and response is deliberately invented. There are no real images, observed provider results, credentials, private diary data or measured quality claims.

goldens.json pins the original archive SHA-256 plus independent expected case scores/pass/critical counts and aggregate projections. The grade self-test materializes raw files only inside a fresh ignored self-test output, blocks socket/connection/DNS APIs during actual grade and compare entry points, checks boundary rejection and original-byte hashes, and compares outcomes with these pins. Changing a golden requires explaining an intended scoring-policy change; do not alter expected truth to make a candidate look better.

These contracts cover coherent and mixed references, wrong/missing basis, required/optional fields, compatible mass/kJ conversions and printed energy alternatives, wrong values/units, unknown null versus invented zero, food semantics/schema/broad tolerances, route/parser/OCR failures, noisy/repeated OCR and unavailable tokens/cost. They do not establish live accuracy, provider selection, billing or corpus representativeness.
