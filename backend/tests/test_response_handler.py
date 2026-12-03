
import unittest

from backend.app.response_handler import build_system_instruction


class TestLanguageBehaviour(unittest.TestCase):

    def setUp(self):
        self.instruction = build_system_instruction({
            "preferred_language": "Bengali",
            "explanation_level": "simple",
            "instruction_style": "step_by_step",
        }).lower()

    def test_explicit_language_switch_has_priority(self):
        self.assertIn("explicit language switch", self.instruction)
        self.assertIn("immediately", self.instruction)

    def test_current_message_language_has_priority(self):
        self.assertIn("current message", self.instruction)
        self.assertIn("reasonably identifiable", self.instruction)

    def test_saved_preference_is_used_as_fallback(self):
        self.assertIn("saved preferred_language", self.instruction)
        self.assertIn("too short, ambiguous or language-neutral", self.instruction)

    def test_mixed_language_support(self):
        self.assertIn("english, hindi and bengali", self.instruction)
        self.assertIn("code-mixing", self.instruction)
        self.assertIn("dominant language", self.instruction)

    def test_other_language_words_are_preserved(self):
        self.assertIn("commonly used", self.instruction)
        self.assertIn("mixed-language expressions", self.instruction)

    def test_user_preferences_are_preserved(self):
        self.assertIn("preferred language: bengali", self.instruction)
        self.assertIn("explanation level: simple", self.instruction)
        self.assertIn("instruction style: step_by_step", self.instruction)


if __name__ == "__main__":
    unittest.main()
