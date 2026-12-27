import hashlib
import tempfile
import unittest
from pathlib import Path

from audit_dictionary_candidate import audit, canonical

class CandidateAuditTest(unittest.TestCase):
    def test_turkish_case_and_nfc(self):
        self.assertEqual("ışık", canonical("IŞIK"))
        self.assertEqual("çiçek", canonical("C\u0327İÇEK"))
        self.assertEqual("kar", canonical("KÂR"))
        self.assertEqual("il", canonical("ÎL"))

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
