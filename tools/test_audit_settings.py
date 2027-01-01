"""Integration checks against the production Java source set (JDK 21)."""
import unittest

import audit_settings


class AuditSettingsTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.rows = {row["key"]: row for row in audit_settings.audit()}

    def test_registry_and_constructor_declarations(self):
        self.assertTrue(self.rows["nametags.mode"]["registered"])
        self.assertFalse(self.rows["misplace.mode"]["registered"])
        self.assertEqual(99, len({key.split(".")[0] for key, row in self.rows.items()
                                 if row["registered"]}))
        self.assertGreater(len(self.rows), 1000)
        self.assertIn("ScoreboardModule.java:", self.rows["scoreboard.anchor"]["declaration"])

    def test_same_named_accessors_do_not_cross_modules(self):
        self.assertTrue(self.rows["clock.color"]["consumers"])
        cape = self.rows["cape.scale"]
        self.assertTrue(cape["reads"])
        self.assertFalse(cape["consumers"])  # unit tests and other scale() calls do not count

    def test_direct_dynamic_choice_and_hooks(self):
        for key in ("radar.players", "radar.mobs"):
            self.assertTrue(any("OverlayRenderer.java:" in s for s in self.rows[key]["reads"]))
        self.assertTrue(self.rows["auto_clicker.cps"]["consumers"])
        self.assertTrue(self.rows["clock.date_format"]["consumers"])

    def test_visibility_and_orphans_are_not_runtime_reads(self):
        self.assertTrue(self.rows["clock.show_date"]["visibility"])
        self.assertFalse(self.rows["triggerbot.mode"]["reads"])
        self.assertFalse(self.rows["triggerbot.mode"]["consumers"])

    def test_overloads_cycles_and_helper_calls(self):
        facts = [
            ["module", "A", "a"], ["registered", "A"],
            ["setting", "A", "one", "A.java:1"], ["setting", "A", "two", "A.java:2"],
            ["read", "A", "one", "A#value()", "A.java:3"],
            ["read", "A", "two", "A#value(int)", "A.java:4"],
            ["call", "A#value()", "A#alias()", "A.java:5"],
            ["call", "A#alias()", "A#value()", "A.java:6"],
            ["call", "A#value(int)", "Helper#run()", "Helper.java:1"],
            ["call", "Helper#run()", "CbBridge#tick()", "CbBridge.java:7"],
        ]
        orphan, used = audit_settings.resolve(facts)
        self.assertEqual("unreached", audit_settings.status(orphan))
        self.assertEqual(["CbBridge.java:7"], used["consumers"])
        self.assertEqual("c:", audit_settings.scope(used))
        self.assertIn("a=-one c:two", audit_settings.manifest([orphan, used]))

    def test_registry_or_lookup_failure_is_not_a_green_audit(self):
        with self.assertRaises(ValueError):
            audit_settings.resolve([])
        with self.assertRaises(ValueError):
            audit_settings.resolve([
                ["module", "A", "a"], ["registered", "A"],
                ["setting", "A", "one", "A.java:1"],
                ["read", "A", "missing", "A#value()", "A.java:2"],
            ])

    def test_manifest_is_current(self):
        self.assertEqual(audit_settings.MANIFEST.read_text(encoding="ascii"),
                         audit_settings.manifest(self.rows.values()))


if __name__ == "__main__":
    unittest.main()
