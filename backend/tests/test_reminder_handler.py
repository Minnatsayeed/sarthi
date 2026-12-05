
import unittest
from unittest.mock import MagicMock

from pydantic import ValidationError

from app.reminder_handler import (
    ReminderIntentResponse,
    build_reminder_instruction,
    understand_reminder,
)


class TestReminderHandler(unittest.TestCase):

    def test_invalid_date_is_rejected(self):
        with self.assertRaises(ValidationError):
            ReminderIntentResponse(
                intent="create",
                title="Take medicine",
                date="2026-13-45",
                time="09:00",
                timezone="Asia/Kolkata",
                reminder_id=None,
                target_reminder=None,
                needs_clarification=False,
                clarification_question=None,
                requires_confirmation=True,
            )

    def test_invalid_time_is_rejected(self):
        with self.assertRaises(ValidationError):
            ReminderIntentResponse(
                intent="create",
                title="Take medicine",
                date="2026-12-06",
                time="25:90",
                timezone="Asia/Kolkata",
                reminder_id=None,
                target_reminder=None,
                needs_clarification=False,
                clarification_question=None,
                requires_confirmation=True,
            )

    def test_missing_required_field_is_rejected(self):
        with self.assertRaises(ValidationError):
            ReminderIntentResponse(
                intent="create",
                title="Take medicine",
                date="2026-12-06",
                time="09:00",
                timezone="Asia/Kolkata",
                reminder_id=None,
                target_reminder=None,
                needs_clarification=False,
                requires_confirmation=True,
            )

    def test_confirmation_rejected_while_clarification_pending(self):
        with self.assertRaises(ValidationError):
            ReminderIntentResponse(
                intent="create",
                title="Take medicine",
                date=None,
                time=None,
                timezone="Asia/Kolkata",
                reminder_id=None,
                target_reminder=None,
                needs_clarification=True,
                clarification_question="What time?",
                requires_confirmation=True,
            )

    def test_create_reminder_response(self):
        result = ReminderIntentResponse(
            intent="create",
            title="Take medicine",
            date="2026-12-06",
            time="09:00",
            timezone="Asia/Kolkata",
            reminder_id=None,
            target_reminder=None,
            needs_clarification=False,
            clarification_question=None,
            requires_confirmation=True,
        )

        self.assertEqual(result.intent, "create")
        self.assertEqual(result.title, "Take medicine")
        self.assertTrue(result.requires_confirmation)

    def test_list_reminders_response(self):
        result = ReminderIntentResponse(
            intent="list",
            title=None,
            date=None,
            time=None,
            timezone="Asia/Kolkata",
            reminder_id=None,
            target_reminder=None,
            needs_clarification=False,
            clarification_question=None,
            requires_confirmation=False,
        )

        self.assertEqual(result.intent, "list")
        self.assertFalse(result.requires_confirmation)

    def test_update_reminder_response(self):
        result = ReminderIntentResponse(
            intent="update",
            title="Doctor appointment",
            date=None,
            time="18:00",
            timezone="Asia/Kolkata",
            reminder_id=None,
            target_reminder="Doctor appointment",
            needs_clarification=False,
            clarification_question=None,
            requires_confirmation=True,
        )

        self.assertEqual(result.intent, "update")
        self.assertEqual(result.time, "18:00")
        self.assertTrue(result.requires_confirmation)

    def test_delete_reminder_response(self):
        result = ReminderIntentResponse(
            intent="delete",
            title=None,
            date=None,
            time=None,
            timezone="Asia/Kolkata",
            reminder_id=None,
            target_reminder="Medicine reminder",
            needs_clarification=False,
            clarification_question=None,
            requires_confirmation=True,
        )

        self.assertEqual(result.intent, "delete")
        self.assertEqual(result.target_reminder, "Medicine reminder")
        self.assertTrue(result.requires_confirmation)

    def test_complete_reminder_response(self):
        result = ReminderIntentResponse(
            intent="complete",
            title=None,
            date=None,
            time=None,
            timezone="Asia/Kolkata",
            reminder_id=None,
            target_reminder="Pay electricity bill",
            needs_clarification=False,
            clarification_question=None,
            requires_confirmation=True,
        )

        self.assertEqual(result.intent, "complete")
        self.assertTrue(result.requires_confirmation)

    def test_missing_time_needs_clarification(self):
        result = ReminderIntentResponse(
            intent="create",
            title="Take medicine",
            date="2026-12-06",
            time=None,
            timezone="Asia/Kolkata",
            reminder_id=None,
            target_reminder=None,
            needs_clarification=True,
            clarification_question="What time should I remind you?",
            requires_confirmation=False,
        )

        self.assertTrue(result.needs_clarification)
        self.assertIsNone(result.time)
        self.assertFalse(result.requires_confirmation)

    def test_instruction_contains_supported_languages(self):
        instruction = build_reminder_instruction(
            preferred_language="Bengali"
        )

        self.assertIn("English", instruction)
        self.assertIn("Hindi", instruction)
        self.assertIn("Bengali", instruction)

    def test_unsupported_preferred_language_defaults_to_english(self):
        instruction = build_reminder_instruction(
            preferred_language="French"
        )

        self.assertIn("PREFERRED LANGUAGE:\nEnglish", instruction)

    def test_hindi_preferred_language_is_preserved(self):
        instruction = build_reminder_instruction(
            preferred_language="Hindi"
        )

        self.assertIn("PREFERRED LANGUAGE:\nHindi", instruction)

    def test_instruction_contains_confirmation_rules(self):
        instruction = build_reminder_instruction()

        self.assertIn("requires_confirmation", instruction)
        self.assertIn("Never invent", instruction)
        self.assertIn("Never claim", instruction)

    def test_create_without_date_is_rejected(self):
        with self.assertRaises(ValidationError):
            ReminderIntentResponse(
                intent="create",
                title="Take medicine",
                date=None,
                time="09:00",
                timezone="Asia/Kolkata",
                reminder_id=None,
                target_reminder=None,
                needs_clarification=False,
                clarification_question=None,
                requires_confirmation=True,
            )

    def test_create_without_title_is_rejected(self):
        with self.assertRaises(ValidationError):
            ReminderIntentResponse(
                intent="create",
                title=None,
                date="2026-12-06",
                time="09:00",
                timezone="Asia/Kolkata",
                reminder_id=None,
                target_reminder=None,
                needs_clarification=False,
                clarification_question=None,
                requires_confirmation=True,
            )

    def test_update_without_target_is_rejected(self):
        with self.assertRaises(ValidationError):
            ReminderIntentResponse(
                intent="update",
                title="New medicine time",
                date=None,
                time=None,
                timezone="Asia/Kolkata",
                reminder_id=None,
                target_reminder=None,
                needs_clarification=False,
                clarification_question=None,
                requires_confirmation=True,
            )

    def test_delete_without_target_is_rejected(self):
        with self.assertRaises(ValidationError):
            ReminderIntentResponse(
                intent="delete",
                title=None,
                date=None,
                time=None,
                timezone="Asia/Kolkata",
                reminder_id=None,
                target_reminder=None,
                needs_clarification=False,
                clarification_question=None,
                requires_confirmation=True,
            )

    def test_successful_gemini_response_is_parsed(self):
        client = MagicMock()

        client.models.generate_content.return_value.text = """
        {
            "intent": "create",
            "title": "Take medicine",
            "date": "2026-12-06",
            "time": "09:00",
            "timezone": "Asia/Kolkata",
            "reminder_id": null,
            "target_reminder": null,
            "needs_clarification": false,
            "clarification_question": null,
            "requires_confirmation": true
        }
        """

        result = understand_reminder(
            client=client,
            model_name="test-model",
            message="Remind me to take medicine tomorrow at 9 AM",
        )

        self.assertEqual(result.intent, "create")
        self.assertEqual(result.title, "Take medicine")
        self.assertEqual(result.time, "09:00")
        client.models.generate_content.assert_called_once()

    def test_invalid_gemini_response_is_rejected(self):
        client = MagicMock()

        client.models.generate_content.return_value.text = """
        {
            "intent": "create",
            "title": "Take medicine",
            "date": "not-a-date",
            "time": "09:00",
            "timezone": "Asia/Kolkata",
            "reminder_id": null,
            "target_reminder": null,
            "needs_clarification": false,
            "clarification_question": null,
            "requires_confirmation": true
        }
        """

        with self.assertRaises(ValueError):
            understand_reminder(
                client=client,
                model_name="test-model",
                message="Remind me to take medicine",
            )

        client.models.generate_content.assert_called_once()

    def test_empty_message_is_rejected(self):
        client = MagicMock()

        with self.assertRaises(ValueError):
            understand_reminder(
                client=client,
                model_name="test-model",
                message="   ",
            )

        client.models.generate_content.assert_not_called()
    def test_previous_context_string_is_included(self):
        instruction = build_reminder_instruction(
            previous_context="The user is planning to take medicine tomorrow."
        )

        self.assertIn(
            "The user is planning to take medicine tomorrow.",
            instruction,
        )

    def test_non_string_previous_context_is_ignored(self):
        instruction = build_reminder_instruction(
            previous_context={"reminder_id": "untrusted-id"}
        )

        self.assertIn("PREVIOUS CONVERSATION CONTEXT:\nNone", instruction)
        self.assertNotIn("untrusted-id", instruction)


if __name__ == "__main__":
    unittest.main()
