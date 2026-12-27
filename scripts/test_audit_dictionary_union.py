import hashlib
import json
import tempfile
import unittest
from pathlib import Path
from audit_dictionary_union import compare

class DictionaryUnionTest(unittest.TestCase):
    def test_union_is_additive_verified_and_not_activated(self):
        with tempfile.TemporaryDirectory() as d:
            root=Path(d)
            for edition,words in (("tr","çiçek\nmasa\n"),("en","çiçek\nkitap\n")):
                folder=root/edition;folder.mkdir()
                raw=words.encode("utf-8")
                (folder/"candidate.txt").write_bytes(raw)
                (folder/"manifest.json").write_text(json.dumps(dict(source_url="https://example.org/"+edition,
                    source_revision="synthetic",license="CC-BY-SA-4.0",license_url="https://creativecommons.org/licenses/by-sa/4.0/",
                    attribution="Synthetic test",sha256=hashlib.sha256(raw).hexdigest(),source_archive_sha256="synthetic")))
            baseline=root/"old.txt";baseline.write_text("çiçek\nmasa\nkitap\nköprü\n",encoding="utf-8")
            report=compare(root/"tr",root/"en",baseline)
            self.assertEqual(3,report["candidate_count"])
            self.assertEqual(1,report["additional_from_en"])
            self.assertEqual(75.0,report["baseline_retained_percent"])
            self.assertFalse(report["activation_permitted"])
            (root/"en"/"candidate.txt").write_text("wrong\n")
            with self.assertRaisesRegex(ValueError,"digest"):
                compare(root/"tr",root/"en",baseline)
