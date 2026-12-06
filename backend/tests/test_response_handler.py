
import unittest

try:
    from app.response_handler import build_system_instruction
except ModuleNotFoundError:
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
        self.assertIn(
            "too short, ambiguous or language-neutral",
            self.instruction
        )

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


class TestSpeechUnderstanding(unittest.TestCase):

    def setUp(self):
        self.instruction = build_system_instruction({
            "preferred_language": "English",
            "explanation_level": "simple",
            "instruction_style": "step_by_step",
        }).lower()

    def test_similar_sounding_words_are_understood(self):
        self.assertIn("words that sound similar", self.instruction)
        self.assertIn("speech recognition mistakes", self.instruction)

    def test_screen_sharing_alternative_phrases(self):
        self.assertIn("share my screen", self.instruction)
        self.assertIn("show you my phone screen", self.instruction)
        self.assertIn("help me with what's on my phone", self.instruction)

    def test_screenshot_is_distinguished_from_screen_sharing(self):
        self.assertIn(
            "screenshot and live screen sharing are different",
            self.instruction
        )

    def test_uncertain_intent_requires_confirmation(self):
        self.assertIn("ask for confirmation", self.instruction)
        self.assertIn(
            "instead of guessing or initiating an action",
            self.instruction
        )

    def test_screen_sharing_requires_android_permission(self):
        self.assertIn("android-side implementation", self.instruction)
        self.assertIn("user permission", self.instruction)
        self.assertIn("screen capture has begun", self.instruction)

    def test_assistant_does_not_claim_screen_visibility(self):
        self.assertIn(
            "never imply that you can already see the user's screen",
            self.instruction
        )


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



try:
    from app.response_handler import (
        build_screen_guidance_instruction,
    )
except ModuleNotFoundError:
    from backend.app.response_handler import (
        build_screen_guidance_instruction,
    )


class TestScreenGuidanceInstruction(unittest.TestCase):

    def setUp(self):
        self.instruction = build_screen_guidance_instruction().lower()

    def test_identifies_visible_ui_elements(self):
        for element in (
            "buttons",
            "icons",
            "menus",
            "text fields",
            "labels",
        ):
            with self.subTest(element=element):
                self.assertIn(element, self.instruction)

    def test_guidance_must_be_grounded_in_visible_elements(self):
        self.assertIn("visible on the screen", self.instruction)
        self.assertIn("never invent", self.instruction)

    def test_gives_one_action_at_a_time(self):
        self.assertIn("one action at a time", self.instruction)

    def test_handles_uncertain_screen_elements(self):
        self.assertIn("uncertain", self.instruction)
        self.assertIn("ask the user", self.instruction)

    def test_handles_unexpected_screen_changes(self):
        self.assertIn("screen changes", self.instruction)
        self.assertIn("reassess", self.instruction)

    def test_supports_multiple_languages(self):
        for language in ("english", "hindi", "bengali"):
            with self.subTest(language=language):
                self.assertIn(language, self.instruction)

    def test_protects_sensitive_information(self):
        self.assertIn("passwords", self.instruction)
        self.assertIn("otp", self.instruction)
        self.assertIn("pin", self.instruction)

    def test_does_not_claim_to_perform_device_actions(self):
        self.assertIn("never claim", self.instruction)

if __name__ == "__main__":
    unittest.main()
