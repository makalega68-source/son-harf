import unittest
from extract_turkish_wiktionary_candidate import independent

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

    def test_invalid_entries_are_rejected(self):
        for changes in [{"lang_code":"en"}, {"pos":"abbrev"}, {"word":"iki kelime"},
            {"tags":["obsolete"]}, {"senses":[{"tags":["form-of"],"glosses":["form"]}]},
            {"senses":[{"alt_of":[{"word":"x"}],"glosses":["alternative"]}]}, {"senses":[]}]:
            self.assertIsNone(independent(self.entry(**changes))[0], changes)

if __name__ == "__main__":
    unittest.main()
