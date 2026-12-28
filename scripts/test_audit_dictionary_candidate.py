import hashlib
import tempfile
import unittest
from pathlib import Path

from audit_dictionary_candidate import audit, canonical
from extract_turkish_wiktionary_candidate import independent

class CandidateAuditTest(unittest.TestCase):
    def test_turkish_case_and_nfc(self):
        self.assertEqual("ışık", canonical("IŞIK"))
        self.assertEqual("çiçek", canonical("C\u0327İÇEK"))
        self.assertEqual("kar", canonical("KÂR"))
        self.assertEqual("il", canonical("ÎL"))

    def test_edition_glosses_filter_explicit_inflections_and_uncertain_name_senses(self):
        def entry(word, gloss):
            return {"word": word, "lang_code": "tr", "pos": "noun", "senses": [{"glosses": [gloss]}]}
        self.assertIsNone(independent(entry("evimde", "first-person singular single-possession possessive locative of ev"), "en")[0])
        self.assertIsNone(independent(entry("okullarımızın", "first-person plural multiple-possession possessive genitive of okul"), "en")[0])
        self.assertEqual("editorial-hold", independent(entry("zeynep", "precious gemstone"), "en")[1])
        self.assertEqual(("veli", "veli"), independent(entry("veli", "parent"), "en")[0])
        self.assertEqual(("murat", "murat"), independent(entry("murat", "İstek, dilek"), "tr")[0])
        self.assertFalse(independent({"word": "Zeynep", "lang_code": "tr", "pos": "name", "senses": [{"glosses": ["Bir kız adı."]}]})[0])

    def test_audit_never_activates_and_checks_hash(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "candidate.txt"
            path.write_text("KALEM\nkalem\nçiçek\nİstanbul 34\nhello!\n", encoding="utf-8")
            manifest = dict(source_url="https://example.org/source", source_revision="test",
                            license="CC-BY-SA-4.0", license_url="https://example.org/license",
                            attribution="Synthetic test", sha256=hashlib.sha256(path.read_bytes()).hexdigest())
            report = audit(path, manifest, ["kalem", "ışık"])
            self.assertEqual(2, report["accepted"])
            self.assertEqual(1, report["duplicates"])
            self.assertEqual(2, report["invalid"])
            self.assertEqual(["ışık"], report["missing_required"])
            self.assertFalse(report["activation_permitted"])
            manifest["sha256"] = "wrong"
            with self.assertRaisesRegex(ValueError, "digest"):
                audit(path, manifest)
            manifest["sha256"] = hashlib.sha256(path.read_bytes()).hexdigest()
            manifest["license"] = "unknown"
            with self.assertRaisesRegex(ValueError, "license"):
                audit(path, manifest)

if __name__ == "__main__":
    unittest.main()
