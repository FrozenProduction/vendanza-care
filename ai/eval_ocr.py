"""Score independently labelled fields against actual extractor output keyed by case ID."""
import argparse
import json
from pathlib import Path
import sys
import unicodedata

ROOT = Path(__file__).resolve().parent
FIELDS = ("marca", "principio", "dosagem", "forma")


def normalise(text):
    if not isinstance(text, str):
        raise ValueError("Cada campo tem de ser uma string, mesmo quando vazio.")
    return " ".join(unicodedata.normalize("NFC", text).casefold().split())


def evaluate(cases, predictions):
    ids = {case["id"] for case in cases}
    if not cases or len(ids) != len(cases) or ids != predictions.keys():
        raise ValueError("Os identificadores devem ser únicos e coincidir nos dois ficheiros.")
    correct = dict.fromkeys(FIELDS, 0)
    labelled = dict.fromkeys(FIELDS, 0)
    empty = wrong = exact = absent = false_fill = 0
    for case in cases:
        pred, truth = predictions[case["id"]], case["esperado"]
        if set(pred) != set(FIELDS) or set(truth) != set(FIELDS):
            raise ValueError("Faltam campos ou existem campos desconhecidos.")
        matches = []
        for field in FIELDS:
            value, wanted = normalise(pred[field]), normalise(truth[field])
            absent += not wanted
            false_fill += bool(value and not wanted)
            matches.append(value == wanted)
            empty += not value
            wrong += bool(value and value != wanted)
            labelled[field] += bool(wanted)
            correct[field] += bool(wanted and value == wanted)
        exact += all(matches)
    total = len(cases) * len(FIELDS)
    accuracy = {k: correct[k] / labelled[k] if labelled[k] else None for k in FIELDS}
    return {"cases": len(cases), "exact_match": exact / len(cases), "field_accuracy": accuracy,
            "active_substance_accuracy": accuracy["principio"], "dose_accuracy": accuracy["dosagem"],
            "empty_field_rate": empty / total, "false_positive_rate": false_fill / absent if absent else None,
            "wrong_value_rate": wrong / total, "expected_empty": absent, "false_fills": false_fill,
            "wrong_nonempty": wrong, "fields": total, "labelled": labelled}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--truth", type=Path, default=ROOT / "data/sample_eval.json")
    parser.add_argument("--predictions", type=Path, default=ROOT.parent / "app/app/build/reports/ocr/predictions.json")
    parser.add_argument("--check-targets", action="store_true")
    args = parser.parse_args()
    cases, predictions = [json.loads(p.read_text(encoding="utf-8")) for p in (args.truth, args.predictions)]
    reports = {"total": evaluate(cases, predictions)}
    for kind in sorted({c["tipo"] for c in cases}):
        subset = [c for c in cases if c["tipo"] == kind]
        reports[kind] = evaluate(subset, {c["id"]: predictions[c["id"]] for c in subset})
    print(json.dumps(reports, indent=2, ensure_ascii=False))
    if args.check_targets and any(
        (r["active_substance_accuracy"] or 0) < .90 or (r["dose_accuracy"] or 0) < .85 or
        r["false_positive_rate"] is None or r["false_positive_rate"] > .03 or r["wrong_value_rate"] > .03 for r in reports.values()
    ):
        sys.exit(1)


if __name__ == "__main__":
    main()
