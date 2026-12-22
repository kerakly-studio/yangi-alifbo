import os
import unittest

import build_emoji as b

HERE = os.path.dirname(os.path.abspath(__file__))


class BuildEmojiTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.data = b.build(b.parse(b.SOURCE))

    def test_all_categories_present_and_nonempty(self):
        self.assertEqual([n for n, _ in b.CATEGORIES], list(self.data))
        for name, rows in self.data.items():
            self.assertGreater(len(rows), 50, name)

    def test_no_modifiers_or_components_among_bases(self):
        for rows in self.data.values():
            for cps, _, _ in rows:
                self.assertFalse(any(c in b.TONES for c in cps))

    def test_wave_has_five_tones_in_order(self):
        wave = next(r for r in self.data["people"] if r[0] == (0x1F44B,))
        self.assertEqual([(0x1F44B, t) for t in b.TONES], wave[2])

    def test_flag_and_face_have_no_tones(self):
        self.assertEqual([], next(r for r in self.data["faces"] if r[0] == (0x1F600,))[2])
        for _, _, skin in self.data["flags"]:
            self.assertEqual([], skin)

    def test_variation_selector_base_matches_toned_variant(self):
        # person bouncing ball: base 26F9 FE0F, toned 26F9 1F3FB
        row = next(r for r in self.data["people"] if r[0] == (0x26F9, 0xFE0F))
        self.assertEqual((0x26F9, 0x1F3FB), row[2][0])

    def test_handshake_uses_one_tone(self):
        row = next(r for r in self.data["people"] if r[0] == (0x1F91D,))
        self.assertEqual(5, len(row[2]))

    def test_mixed_tone_sequences_not_offered(self):
        for rows in self.data.values():
            for _, _, skin in rows:
                for s in skin:
                    self.assertEqual(1, len({c for c in s if c in b.TONES}))

    def test_versions_are_parsed(self):
        self.assertEqual("1.0", next(r for r in self.data["faces"] if r[0] == (0x1F600,))[1])

    def test_checked_in_output_is_up_to_date(self):
        with open(b.OUT, encoding="utf-8") as f:
            self.assertEqual(b.render(self.data, b.source_version(b.SOURCE)), f.read())


if __name__ == "__main__":
    unittest.main()
