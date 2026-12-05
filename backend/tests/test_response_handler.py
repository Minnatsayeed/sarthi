
import unittest
from app.response_handler import build_system_instruction


class TestResponseHandler(unittest.TestCase):

    def test_speech_understanding_included(self):
        prompt = build_system_instruction({})

        self.assertIn("SPEECH UNDERSTANDING:", prompt)
        self.assertIn("speech-to-text", prompt)
        self.assertIn("self-corrections", prompt)
        self.assertIn("politely ask", prompt)

    def test_supported_languages(self):
        for language in ("English", "Hindi", "Bengali"):
            with self.subTest(language=language):
                prompt = build_system_instruction({
                    "preferred_language": language
                })
                self.assertIn(
                    f"Preferred language: {language}",
                    prompt
                )

    def test_invalid_language_falls_back_to_english(self):
        prompt = build_system_instruction({
            "preferred_language": "French"
        })
        self.assertIn("Preferred language: English", prompt)

    def test_invalid_explanation_falls_back_to_simple(self):
        prompt = build_system_instruction({
            "explanation_level": "complex"
        })
        self.assertIn("Explanation level: simple", prompt)

    def test_invalid_instruction_style_falls_back_to_step_by_step(self):
        prompt = build_system_instruction({
            "instruction_style": "random"
        })
        self.assertIn("Instruction style: step_by_step", prompt)

    def test_non_dict_preferences_are_handled(self):
        prompt = build_system_instruction(None)
        self.assertIn("Preferred language: English", prompt)


if __name__ == "__main__":
    unittest.main()
