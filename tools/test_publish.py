import unittest

import publish

ADDONS = """| Add-on | What it does | Author | Tested on | Permissions | Screenshot |
|---|---|---|---|---|---|
| [Weather](weather/) | The weather, from [Open-Meteo](https://x) (`no key`) | [@a](u) | TV | `INTERNET` | <img> |
"""
THEMES = """| Theme | What it does | Screenshot |
|---|---|---|
| `aurora/` | A dark aurora. See `aurora/CREDITS.md` | <img> |
"""


class ParseTest(unittest.TestCase):
    def test_addons(self):
        self.assertEqual(publish.parse_addons(ADDONS),
                         {"weather": ("Weather", "The weather, from Open-Meteo (no key)")})

    def test_themes(self):
        self.assertEqual(publish.parse_themes(THEMES), {"aurora": "A dark aurora. See aurora/CREDITS.md"})

    def test_needs_pc(self):
        self.assertTrue(publish.needs_pc("adb shell pm grant x y"))
        self.assertTrue(publish.needs_pc("settings put secure screensaver_components x"))
        self.assertFalse(publish.needs_pc("adb install -r app.apk"))


if __name__ == "__main__":
    unittest.main()
