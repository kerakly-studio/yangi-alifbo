import os
import unittest

import build_emoji
import build_search as s


class BuildSearchTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.rows = s.build()
        cls.by_cps = dict(cls.rows)

    def test_exactly_the_emoji_of_emoji_txt_in_order(self):
        self.assertEqual(s.emoji_list(), [cps for cps, _ in self.rows])

    def test_every_language_covers_every_emoji(self):
        for cps, fields in self.rows:
            self.assertTrue(all(fields), build_emoji.fmt(cps))

    def test_known_words(self):
        en, uz, ru = self.by_cps[(0x1F602,)]
        self.assertEqual("face with tears of joy", en[0])
        self.assertIn("kulgi", uz)
        self.assertIn("лол", ru)

    def test_emoji_with_vs16_is_found(self):
        en, _, _ = self.by_cps[(0x2764, 0xFE0F)]
        self.assertEqual("red heart", en[0])

    def test_phrases_are_clean(self):
        for _, fields in self.rows:
            for field in fields:
                self.assertEqual(len(field), len(set(field)))
                for p in field:
                    self.assertEqual(p, p.lower().strip())
                    self.assertNotIn(";", p)
                    self.assertNotIn("|", p)

    def test_committed_file_is_current(self):
        with open(s.OUT, encoding="utf-8") as f:
            self.assertEqual(s.render(self.rows), f.read())


if __name__ == "__main__":
    unittest.main()
