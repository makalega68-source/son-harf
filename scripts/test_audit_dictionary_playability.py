import hashlib
import json
import tempfile
import unittest
from pathlib import Path
from audit_dictionary_playability import build, rack_count, read_attributions

class PlayabilityPackTest(unittest.TestCase):
    def test_licensed_pack_has_exact_attribution_and_no_activation(self):
        with tempfile.TemporaryDirectory() as d:
            root=Path(d)
            for edition,words in (("tr","çiçek\nmasa\n"),("en","çiçek\nkitap\n")):
                folder=root/edition;folder.mkdir()
                raw=words.encode("utf-8")
                (folder/"candidate.txt").write_bytes(raw)
                (folder/"manifest.json").write_text(json.dumps(dict(source_url="https://example.org/"+edition,
                    source_revision="synthetic",license="CC-BY-SA-4.0",license_url="https://creativecommons.org/licenses/by-sa/4.0/",
                    attribution="Synthetic test",sha256=hashlib.sha256(raw).hexdigest(),source_archive_sha256="synthetic")))
                (folder/"attribution.tsv").write_text("".join(w+"\thttps://"+edition+".wiktionary.org/wiki/"+w+"\n" for w in words.splitlines()))
            baseline=root/"old.txt";baseline.write_text("çiçek\nmasa\nkitap\nköprü\n",encoding="utf-8")
            out=root/"pack"
            report=build(root/"tr",root/"en",baseline,out)
            self.assertEqual(3,report["candidate_count"])
            self.assertEqual(4,report["attribution_records"])
            self.assertFalse(report["activation_permitted"])
            self.assertEqual(report["sha256"],hashlib.sha256((out/"tr-candidate.txt").read_bytes()).hexdigest())
            self.assertEqual(2,rack_count({"kalem","ela","masa","kellik"},"kalemir"))
            (root/"en"/"attribution.tsv").write_text("kitap\thttps://wrong.invalid/wiki/kitap\n")
            with self.assertRaisesRegex(ValueError,"attribution"):
                build(root/"tr",root/"en",baseline,out)
