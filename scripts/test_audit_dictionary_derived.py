import unittest
from audit_dictionary_derived import potential_forms

class DerivedDictionaryReviewTest(unittest.TestCase):
    def test_conservative_ability_forms(self):
        cases={"yazmak":("yazabilmek","yazabilme"),"çizmek":("çizebilmek","çizebilme"),
            "okumak":("okuyabilmek","okuyabilme"),"yürümek":("yürüyebilmek","yürüyebilme"),
            "demek":("diyebilmek","diyebilme"),"yemek":("yiyebilmek","yiyebilme"),
            "gitmek":("gidebilmek","gidebilme"),"affetmek":("affedebilmek","affedebilme"),"iletmek":("iletebilmek","iletebilme"),
            "atmak":("atabilmek","atabilme"),"mümkün":(),"yapabilmek":(),"yapıvermek":(),
            "tatmak":(),"açmak":("açabilmek","açabilme")}
        for lemma,expected in cases.items():
            with self.subTest(lemma=lemma):self.assertEqual(expected,potential_forms(lemma))
