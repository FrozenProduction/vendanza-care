"""Convert an authorised INFOMED table to the Android dictionary."""
import argparse
import csv
import json
from pathlib import Path
import re
import unicodedata

ASSET = Path(__file__).resolve().parents[1] / "app/app/src/main/assets/medicamentos_pt.json"


def normalise(value):
    return "".join(c for c in unicodedata.normalize("NFKD", str(value).casefold()) if c.isalnum())


def rows(path):
    if path.suffix.lower() == ".xlsx":
        from openpyxl import load_workbook
        book = load_workbook(path, read_only=True, data_only=True)
        try:
            values = book.active.values
            headers = next(values)
            yield from (dict(zip(headers, row)) for row in values)
        finally:
            book.close()
    elif path.suffix.lower() == ".csv":
        with path.open(encoding="utf-8-sig", newline="") as stream:
            sample = stream.read(8192)
            stream.seek(0)
            yield from csv.DictReader(stream, dialect=csv.Sniffer().sniff(sample, delimiters=",;\t"))
    else:
        raise ValueError("Use CSV ou XLSX.")


def build(records, brand_column="Nome do medicamento", substance_column="Substância ativa"):
    products, names, ambiguous = {}, {}, set()
    for row in records:
        fields = {normalise(k): v for k, v in row.items()}
        brand = str(fields[normalise(brand_column)] or "").strip()
        substance = str(fields[normalise(substance_column)] or "").strip()
        if not brand or not substance:
            continue
        key = normalise(brand)
        active = sorted({s.strip().lower() for s in re.split(r"[+;]", substance) if s.strip()})
        if not key or not active:
            continue
        if key in products and products[key] != active:
            ambiguous.add(key)
        products[key], names[key] = active, min(brand, names.get(key, brand))
    result = {names[k]: v for k, v in products.items() if k not in ambiguous}
    if not result:
        raise ValueError("A tabela não contém medicamentos sem ambiguidade.")
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("--brand-column", default="Nome do medicamento")
    parser.add_argument("--substance-column", default="Substância ativa")
    parser.add_argument("--output", type=Path, default=ASSET)
    args = parser.parse_args()
    result = build(rows(args.source), args.brand_column, args.substance_column)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, ensure_ascii=False, sort_keys=True, separators=(",", ":")) + "\n", encoding="utf-8")
    print(f"{len(result)} marcas → {args.output}")


if __name__ == "__main__":
    main()
