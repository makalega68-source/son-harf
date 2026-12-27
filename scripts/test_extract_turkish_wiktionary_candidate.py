import unittest
import gzip
import json
import tempfile
from pathlib import Path
from unittest.mock import patch
from extract_turkish_wiktionary_candidate import independent, main

class ExtractCandidateTest(unittest.TestCase):
    def entry(self, **changes):
        item = {"lang_code": "tr", "pos": "noun", "word": "ÇİÇEK",
                "senses": [{"glosses": ["Synthetic lexical sense for a test"]}]}
        item.update(changes)
        return item

    def test_valid_headword_and_homonym(self):
        self.assertEqual(("çiçek", "ÇİÇEK"), independent(self.entry())[0])
        self.assertIsNone(independent(self.entry(pos="name"))[0])
        self.assertIsNotNone(independent(self.entry(senses=[{"form_of": [{"word":"other"}]},
            {"glosses": ["Independent noun sense"]}]))[0])

    def test_mislabeled_proper_name_does_not_remove_lexical_homonym(self):
        self.assertIsNone(independent(self.entry(word="Veli", senses=[{"glosses":["Bir erkek adı."]}]))[0])
        self.assertIsNone(independent(self.entry(word="Murat", senses=[{"glosses":["Ağrı ili Merkez ilçesine bağlı bir köy."]}]))[0])
        self.assertEqual(("veli", "veli"), independent(self.entry(word="veli",
            senses=[{"glosses":["öğrencinin yasal sorumluluğunu üstlenen kişi"]}]))[0])
        self.assertIsNotNone(independent(self.entry(word="isim", senses=[{"glosses":["bir kişinin adı"]}]))[0])

    def test_english_source_filters_forms_and_explicit_names(self):
        for gloss in ["a masculine given name", "plural of kitap", "alternative spelling of example"]:
            self.assertIsNone(independent(self.entry(word="Kitap",senses=[{"glosses":[gloss]}]),"en")[0])
        self.assertEqual(("kitap","kitap"),independent(self.entry(word="kitap",senses=[{"glosses":["book"]}]),"en")[0])

    def test_unstructured_form_gloss_is_not_a_headword(self):
        inflection = {"glosses": ["örnek sözünün açıklaması", "bakmak sözcüğünün ikinci çoğul şahıs şimdiki zaman çekimi."]}
        self.assertIsNone(independent(self.entry(word="bakıyorsunuz", pos="verb", senses=[inflection]))[0])
        self.assertIsNotNone(independent(self.entry(senses=[inflection,
            {"glosses": ["Bağımsız örnek anlam"]}]))[0])
        self.assertIsNotNone(independent(self.entry(senses=[
            {"glosses": ["Yer çekimi ile ilgili bilimsel bir terim"]}]))[0])

    def test_local_baseline_report_is_aggregate_and_non_activating(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            source = root / "candidate.jsonl.gz"
            with gzip.open(source, "wt", encoding="utf-8") as stream:
                stream.write(json.dumps(self.entry(word="çiçek"), ensure_ascii=False) + "\n")
                stream.write(json.dumps(self.entry(word="elma"), ensure_ascii=False) + "\n")
            baseline = root / "existing.txt"
            baseline.write_text("çiçek\nmasa\n", encoding="utf-8")
            output = root / "report"
            with patch("sys.argv", ["extract", str(source), str(output), "--baseline", str(baseline)]):
                main()
            report = json.loads((output / "report.json").read_text(encoding="utf-8"))
            self.assertFalse(report["activation_permitted"])
            self.assertEqual(1, report["baseline_comparison"]["shared"])
            self.assertEqual(50.0, report["baseline_comparison"]["previous_retained_percent"])
            self.assertEqual({"4": 1, "5": 1}, report["candidate_length_distribution"])
            self.assertNotIn("masa", json.dumps(report["baseline_comparison"]))

    def test_invalid_entries_are_rejected(self):
        for changes in [{"lang_code":"en"}, {"pos":"abbrev"}, {"word":"iki kelime"},
            {"tags":["obsolete"]}, {"senses":[{"tags":["form-of"],"glosses":["form"]}]},
            {"senses":[{"alt_of":[{"word":"x"}],"glosses":["alternative"]}]}, {"senses":[]}]:
            self.assertIsNone(independent(self.entry(**changes))[0], changes)

if __name__ == "__main__":
    unittest.main()
