import importlib.util
from pathlib import Path
import tempfile
import unittest

from build_infomed_dict import build, rows
from eval_ocr import evaluate, FIELDS


class EvaluationTests(unittest.TestCase):
    def setUp(self):
        self.truth = dict(zip(FIELDS, ("", "ibuprofeno", "400 mg", "")))
        self.cases = [{"id": "a", "esperado": self.truth}]

    def test_denominators(self):
        actual = dict(self.truth, principio="", forma="pomada")
        report = evaluate(self.cases, {"a": actual})
        self.assertEqual(report["dose_accuracy"], 1)
        self.assertEqual(report["active_substance_accuracy"], 0)
        self.assertEqual(report["false_positive_rate"], .5)
        self.assertEqual(report["wrong_value_rate"], .25)
        self.assertEqual(report["empty_field_rate"], .5)
        self.assertEqual(report["exact_match"], 0)

    def test_all_fields_and_case_ids_are_required(self):
        for predictions in ({}, {"a": {}}, {"a": self.truth, "b": self.truth}):
            with self.assertRaises(ValueError):
                evaluate(self.cases, predictions)

    def test_exact_match_includes_correct_abstention(self):
        self.assertEqual(evaluate(self.cases, {"a": self.truth})["exact_match"], 1)


class DictionaryTests(unittest.TestCase):
    def test_ambiguous_names_excluded(self):
        records = [dict(marca=m, dci=s) for m, s in (("AA", "a"), ("A-A", "b"), ("BB", "a + b"))]
        self.assertEqual(build(records, "marca", "dci"), {"BB": ["a", "b"]})

    def test_csv_export_with_bom(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp, "seed.csv")
            path.write_text("Nome do medicamento;Substância ativa\nExemplo;Exemplo A\n", encoding="utf-8-sig")
            self.assertEqual(build(rows(path)), {"Exemplo": ["exemplo a"]})

    @unittest.skipUnless(importlib.util.find_spec("openpyxl"), "Instale openpyxl para o ensaio XLSX.")
    def test_xlsx_with_configurable_headers(self):
        from openpyxl import Workbook
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp, "exemplo.xlsx")
            book = Workbook()
            book.active.append(["Marca", "DCI"])
            book.active.append(["Exemplo", "Exemplo A"])
            book.save(path)
            book.close()
            self.assertEqual(build(rows(path), "Marca", "DCI"), {"Exemplo": ["exemplo a"]})

    def test_invalid_export_preserves_original(self):
        with self.assertRaises(ValueError):
            build([], "marca", "dci")


if __name__ == "__main__":
    unittest.main()
