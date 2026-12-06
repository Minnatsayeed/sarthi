
import json
import unittest
from unittest.mock import MagicMock
from uuid import UUID

from pydantic import ValidationError

from app.action_handler import (
    ActionUnderstandRequest,
    ActionIntentExtraction,
    ActionUnderstandResponse,
    build_action_instruction,
    understand_action,
)


class TestActionUnderstandRequest(unittest.TestCase):

    def test_valid_request(self):
        request = ActionUnderstandRequest(
            user_id="user-123",
            conversation_id="conversation-123",
            message="Call Rahul",
            preferred_language="English",
        )

        self.assertEqual(request.user_id, "user-123")
        self.assertEqual(request.message, "Call Rahul")

    def test_whitespace_is_stripped(self):
        request = ActionUnderstandRequest(
            user_id=" user-123 ",
            message=" Call Rahul ",
        )

        self.assertEqual(request.user_id, "user-123")
        self.assertEqual(request.message, "Call Rahul")

    def test_empty_user_id_is_rejected(self):
        with self.assertRaises(ValidationError):
            ActionUnderstandRequest(
                user_id="   ",
                message="Call Rahul",
            )

    def test_empty_message_is_rejected(self):
        with self.assertRaises(ValidationError):
            ActionUnderstandRequest(
                user_id="user-123",
                message="   ",
            )

    def test_unsupported_language_is_rejected(self):
        with self.assertRaises(ValidationError):
            ActionUnderstandRequest(
                user_id="user-123",
                message="Call Rahul",
                preferred_language="French",
            )

    def test_empty_conversation_id_becomes_none(self):
        request = ActionUnderstandRequest(
            user_id="user-123",
            conversation_id="   ",
            message="Call Rahul",
        )

        self.assertIsNone(request.conversation_id)


class TestActionIntentExtraction(unittest.TestCase):

    def test_valid_call_ready_for_confirmation(self):
        result = ActionIntentExtraction(
            intent="MAKE_CALL",
            recipient="Rahul",
            message_content=None,
            status="READY_FOR_CONFIRMATION",
            needs_clarification=False,
            clarification_question=None,
            confirmation_message="Do you want to call Rahul?",
            requires_confirmation=True,
        )

        self.assertEqual(result.intent, "MAKE_CALL")
        self.assertEqual(result.recipient, "Rahul")

    def test_valid_message_ready_for_confirmation(self):
        result = ActionIntentExtraction(
            intent="SEND_MESSAGE",
            recipient="Rahul",
            message_content="I will be late.",
            status="READY_FOR_CONFIRMATION",
            needs_clarification=False,
            clarification_question=None,
            confirmation_message=(
                "Send to Rahul: I will be late. Do you confirm?"
            ),
            requires_confirmation=True,
        )

        self.assertEqual(result.intent, "SEND_MESSAGE")
        self.assertEqual(result.message_content, "I will be late.")

    def test_missing_call_recipient_requires_clarification(self):
        result = ActionIntentExtraction(
            intent="MAKE_CALL",
            recipient=None,
            message_content=None,
            status="NEEDS_CLARIFICATION",
            needs_clarification=True,
            clarification_question="Who would you like to call?",
            confirmation_message=None,
            requires_confirmation=True,
        )

        self.assertEqual(result.status, "NEEDS_CLARIFICATION")

    def test_missing_message_content_requires_clarification(self):
        result = ActionIntentExtraction(
            intent="SEND_MESSAGE",
            recipient="Rahul",
            message_content=None,
            status="NEEDS_CLARIFICATION",
            needs_clarification=True,
            clarification_question="What message should I send?",
            confirmation_message=None,
            requires_confirmation=True,
        )

        self.assertIsNone(result.message_content)

    def test_ambiguous_recipient_can_require_clarification(self):
        result = ActionIntentExtraction(
            intent="MAKE_CALL",
            recipient=None,
            message_content=None,
            status="NEEDS_CLARIFICATION",
            needs_clarification=True,
            clarification_question="Which Rahul do you mean?",
            confirmation_message=None,
            requires_confirmation=True,
        )

        self.assertTrue(result.needs_clarification)

    def test_none_intent_is_valid(self):
        result = ActionIntentExtraction(
            intent="NONE",
            recipient=None,
            message_content=None,
            status="NOT_ACTIONABLE",
            needs_clarification=False,
            clarification_question=None,
            confirmation_message=None,
            requires_confirmation=False,
        )

        self.assertEqual(result.intent, "NONE")
        self.assertEqual(result.status, "NOT_ACTIONABLE")

    def test_call_cannot_contain_message_content(self):
        with self.assertRaises(ValidationError):
            ActionIntentExtraction(
                intent="MAKE_CALL",
                recipient="Rahul",
                message_content="Hello",
                status="READY_FOR_CONFIRMATION",
                needs_clarification=False,
                clarification_question=None,
                confirmation_message="Call Rahul?",
                requires_confirmation=True,
            )

    def test_ready_message_requires_content(self):
        with self.assertRaises(ValidationError):
            ActionIntentExtraction(
                intent="SEND_MESSAGE",
                recipient="Rahul",
                message_content=None,
                status="READY_FOR_CONFIRMATION",
                needs_clarification=False,
                clarification_question=None,
                confirmation_message="Send a message to Rahul?",
                requires_confirmation=True,
            )

    def test_ready_action_requires_recipient(self):
        with self.assertRaises(ValidationError):
            ActionIntentExtraction(
                intent="MAKE_CALL",
                recipient=None,
                message_content=None,
                status="READY_FOR_CONFIRMATION",
                needs_clarification=False,
                clarification_question=None,
                confirmation_message="Do you confirm?",
                requires_confirmation=True,
            )

    def test_action_requires_confirmation(self):
        with self.assertRaises(ValidationError):
            ActionIntentExtraction(
                intent="MAKE_CALL",
                recipient="Rahul",
                message_content=None,
                status="READY_FOR_CONFIRMATION",
                needs_clarification=False,
                clarification_question=None,
                confirmation_message="Call Rahul?",
                requires_confirmation=False,
            )

    def test_clarification_requires_question(self):
        with self.assertRaises(ValidationError):
            ActionIntentExtraction(
                intent="MAKE_CALL",
                recipient=None,
                message_content=None,
                status="NEEDS_CLARIFICATION",
                needs_clarification=True,
                clarification_question=None,
                confirmation_message=None,
                requires_confirmation=True,
            )

    def test_clarification_cannot_have_confirmation_message(self):
        with self.assertRaises(ValidationError):
            ActionIntentExtraction(
                intent="MAKE_CALL",
                recipient=None,
                message_content=None,
                status="NEEDS_CLARIFICATION",
                needs_clarification=True,
                clarification_question="Who should I call?",
                confirmation_message="Do you confirm?",
                requires_confirmation=True,
            )

    def test_none_cannot_require_confirmation(self):
        with self.assertRaises(ValidationError):
            ActionIntentExtraction(
                intent="NONE",
                recipient=None,
                message_content=None,
                status="NOT_ACTIONABLE",
                needs_clarification=False,
                clarification_question=None,
                confirmation_message=None,
                requires_confirmation=True,
            )

    def test_none_cannot_contain_action_details(self):
        with self.assertRaises(ValidationError):
            ActionIntentExtraction(
                intent="NONE",
                recipient="Rahul",
                message_content=None,
                status="NOT_ACTIONABLE",
                needs_clarification=False,
                clarification_question=None,
                confirmation_message=None,
                requires_confirmation=False,
            )

    def test_not_actionable_cannot_be_used_for_call(self):
        with self.assertRaises(ValidationError):
            ActionIntentExtraction(
                intent="MAKE_CALL",
                recipient="Rahul",
                message_content=None,
                status="NOT_ACTIONABLE",
                needs_clarification=False,
                clarification_question=None,
                confirmation_message=None,
                requires_confirmation=True,
            )


class TestActionUnderstandResponse(unittest.TestCase):

    def test_ready_response_requires_action_id(self):
        response = ActionUnderstandResponse(
            action_id="action-123",
            intent="MAKE_CALL",
            recipient="Rahul",
            message_content=None,
            status="READY_FOR_CONFIRMATION",
            needs_clarification=False,
            clarification_question=None,
            confirmation_message="Call Rahul?",
            requires_confirmation=True,
        )

        self.assertEqual(response.action_id, "action-123")

    def test_clarification_response_must_not_have_action_id(self):
        response = ActionUnderstandResponse(
            action_id=None,
            intent="MAKE_CALL",
            recipient=None,
            message_content=None,
            status="NEEDS_CLARIFICATION",
            needs_clarification=True,
            clarification_question="Who should I call?",
            confirmation_message=None,
            requires_confirmation=True,
        )

        self.assertIsNone(response.action_id)

    def test_not_actionable_response_must_not_have_action_id(self):
        response = ActionUnderstandResponse(
            action_id=None,
            intent="NONE",
            recipient=None,
            message_content=None,
            status="NOT_ACTIONABLE",
            needs_clarification=False,
            clarification_question=None,
            confirmation_message=None,
            requires_confirmation=False,
        )

        self.assertIsNone(response.action_id)

    def test_ready_response_without_action_id_is_rejected(self):
        with self.assertRaises(ValidationError):
            ActionUnderstandResponse(
                action_id=None,
                intent="MAKE_CALL",
                recipient="Rahul",
                message_content=None,
                status="READY_FOR_CONFIRMATION",
                needs_clarification=False,
                clarification_question=None,
                confirmation_message="Call Rahul?",
                requires_confirmation=True,
            )

    def test_clarification_response_with_action_id_is_rejected(self):
        with self.assertRaises(ValidationError):
            ActionUnderstandResponse(
                action_id="action-123",
                intent="MAKE_CALL",
                recipient=None,
                message_content=None,
                status="NEEDS_CLARIFICATION",
                needs_clarification=True,
                clarification_question="Who should I call?",
                confirmation_message=None,
                requires_confirmation=True,
            )
    def test_none_intent_cannot_require_confirmation(self):
        with self.assertRaises(ValidationError):
            ActionUnderstandResponse(
                action_id=None,
                intent="NONE",
                recipient=None,
                message_content=None,
                status="NOT_ACTIONABLE",
                needs_clarification=False,
                clarification_question=None,
                confirmation_message=None,
                requires_confirmation=True,
            )

    def test_make_call_cannot_contain_message_content(self):
        with self.assertRaises(ValidationError):
            ActionUnderstandResponse(
                action_id="action-123",
                intent="MAKE_CALL",
                recipient="Rahul",
                message_content="I will be late.",
                status="READY_FOR_CONFIRMATION",
                needs_clarification=False,
                clarification_question=None,
                confirmation_message="Call Rahul?",
                requires_confirmation=True,
            )

    def test_clarification_requires_a_question(self):
        with self.assertRaises(ValidationError):
            ActionUnderstandResponse(
                action_id=None,
                intent="MAKE_CALL",
                recipient=None,
                message_content=None,
                status="NEEDS_CLARIFICATION",
                needs_clarification=True,
                clarification_question=None,
                confirmation_message=None,
                requires_confirmation=True,
            )

    def test_ready_response_requires_recipient(self):
        with self.assertRaises(ValidationError):
            ActionUnderstandResponse(
                action_id="action-123",
                intent="MAKE_CALL",
                recipient=None,
                message_content=None,
                status="READY_FOR_CONFIRMATION",
                needs_clarification=False,
                clarification_question=None,
                confirmation_message="Do you want to make the call?",
                requires_confirmation=True,
            )

    def test_ready_message_requires_message_content(self):
        with self.assertRaises(ValidationError):
            ActionUnderstandResponse(
                action_id="action-123",
                intent="SEND_MESSAGE",
                recipient="Rahul",
                message_content=None,
                status="READY_FOR_CONFIRMATION",
                needs_clarification=False,
                clarification_question=None,
                confirmation_message="Send a message to Rahul?",
                requires_confirmation=True,
            )

    def test_actionable_response_must_require_confirmation(self):
        with self.assertRaises(ValidationError):
            ActionUnderstandResponse(
                action_id="action-123",
                intent="MAKE_CALL",
                recipient="Rahul",
                message_content=None,
                status="READY_FOR_CONFIRMATION",
                needs_clarification=False,
                clarification_question=None,
                confirmation_message="Call Rahul?",
                requires_confirmation=False,
            )
    def test_response_has_exactly_nine_fields(self):
        response = ActionUnderstandResponse(
            action_id="action-123",
            intent="MAKE_CALL",
            recipient="Rahul",
            message_content=None,
            status="READY_FOR_CONFIRMATION",
            needs_clarification=False,
            clarification_question=None,
            confirmation_message="Call Rahul?",
            requires_confirmation=True,
        )

        self.assertEqual(
            set(response.model_dump().keys()),
            {
                "action_id",
                "intent",
                "recipient",
                "message_content",
                "status",
                "needs_clarification",
                "clarification_question",
                "confirmation_message",
                "requires_confirmation",
            },
        )


class TestActionInstruction(unittest.TestCase):

    def test_english_instruction(self):
        instruction = build_action_instruction(
            preferred_language="English"
        )

        self.assertIn("English", instruction)

    def test_hindi_instruction(self):
        instruction = build_action_instruction(
            preferred_language="Hindi"
        )

        self.assertIn("Hindi", instruction)

    def test_bengali_instruction(self):
        instruction = build_action_instruction(
            preferred_language="Bengali"
        )

        self.assertIn("Bengali", instruction)

    def test_previous_context_is_included(self):
        instruction = build_action_instruction(
            previous_context="The user mentioned Rahul earlier."
        )

        self.assertIn(
            "The user mentioned Rahul earlier.",
            instruction,
        )

    def test_action_id_is_backend_generated(self):
        instruction = build_action_instruction()

        self.assertIn(
            "The backend generates them after validation.",
            instruction,
        )

    def test_instruction_prevents_action_execution(self):
        instruction = build_action_instruction()

        self.assertIn("You never execute actions.", instruction)
        self.assertIn(
            "Never execute calls or send messages.",
            instruction,
        )


class TestUnderstandAction(unittest.TestCase):

    def setUp(self):
        self.client = MagicMock()

    def set_gemini_response(self, payload):
        self.client.models.generate_content.return_value.text = json.dumps(
            payload
        )

    def test_successful_call_generates_action_id(self):
        self.set_gemini_response({
            "intent": "MAKE_CALL",
            "recipient": "Rahul",
            "message_content": None,
            "status": "READY_FOR_CONFIRMATION",
            "needs_clarification": False,
            "clarification_question": None,
            "confirmation_message": "Do you want to call Rahul?",
            "requires_confirmation": True,
        })

        result = understand_action(
            client=self.client,
            model_name="test-model",
            message="Call Rahul",
        )

        self.assertEqual(result.intent, "MAKE_CALL")
        self.assertEqual(result.recipient, "Rahul")
        self.assertIsNotNone(result.action_id)

        UUID(result.action_id)

        self.client.models.generate_content.assert_called_once()

    def test_successful_message_generates_action_id(self):
        self.set_gemini_response({
            "intent": "SEND_MESSAGE",
            "recipient": "Rahul",
            "message_content": "I will be late.",
            "status": "READY_FOR_CONFIRMATION",
            "needs_clarification": False,
            "clarification_question": None,
            "confirmation_message": (
                "Send to Rahul: I will be late. Do you confirm?"
            ),
            "requires_confirmation": True,
        })

        result = understand_action(
            client=self.client,
            model_name="test-model",
            message="Message Rahul that I will be late.",
        )

        self.assertEqual(result.intent, "SEND_MESSAGE")
        self.assertEqual(result.message_content, "I will be late.")
        self.assertIsNotNone(result.action_id)

        UUID(result.action_id)

    def test_clarification_does_not_generate_action_id(self):
        self.set_gemini_response({
            "intent": "MAKE_CALL",
            "recipient": None,
            "message_content": None,
            "status": "NEEDS_CLARIFICATION",
            "needs_clarification": True,
            "clarification_question": "Who would you like to call?",
            "confirmation_message": None,
            "requires_confirmation": True,
        })

        result = understand_action(
            client=self.client,
            model_name="test-model",
            message="Call someone",
        )

        self.assertEqual(result.status, "NEEDS_CLARIFICATION")
        self.assertIsNone(result.action_id)

    def test_none_intent_does_not_generate_action_id(self):
        self.set_gemini_response({
            "intent": "NONE",
            "recipient": None,
            "message_content": None,
            "status": "NOT_ACTIONABLE",
            "needs_clarification": False,
            "clarification_question": None,
            "confirmation_message": None,
            "requires_confirmation": False,
        })

        result = understand_action(
            client=self.client,
            model_name="test-model",
            message="What is a phone call?",
        )

        self.assertEqual(result.intent, "NONE")
        self.assertIsNone(result.action_id)

    def test_each_ready_draft_gets_a_new_action_id(self):
        payload = {
            "intent": "MAKE_CALL",
            "recipient": "Rahul",
            "message_content": None,
            "status": "READY_FOR_CONFIRMATION",
            "needs_clarification": False,
            "clarification_question": None,
            "confirmation_message": "Call Rahul?",
            "requires_confirmation": True,
        }

        self.set_gemini_response(payload)

        first = understand_action(
            self.client,
            "test-model",
            "Call Rahul",
        )

        second = understand_action(
            self.client,
            "test-model",
            "Call Rahul",
        )

        self.assertNotEqual(first.action_id, second.action_id)

    def test_empty_message_is_rejected_without_gemini_call(self):
        with self.assertRaises(ValueError):
            understand_action(
                client=self.client,
                model_name="test-model",
                message="   ",
            )

        self.client.models.generate_content.assert_not_called()

    def test_non_string_message_is_rejected_without_gemini_call(self):
        with self.assertRaises(ValueError):
            understand_action(
                client=self.client,
                model_name="test-model",
                message=None,
            )

        self.client.models.generate_content.assert_not_called()

    def test_empty_gemini_response_is_rejected(self):
        self.client.models.generate_content.return_value.text = ""

        with self.assertRaises(ValueError):
            understand_action(
                client=self.client,
                model_name="test-model",
                message="Call Rahul",
            )

    def test_invalid_gemini_json_is_rejected(self):
        self.client.models.generate_content.return_value.text = (
            '{"intent": "INVALID"}'
        )

        with self.assertRaises(ValueError):
            understand_action(
                client=self.client,
                model_name="test-model",
                message="Call Rahul",
            )

    def test_invalid_confirmation_rules_are_rejected(self):
        self.set_gemini_response({
            "intent": "MAKE_CALL",
            "recipient": "Rahul",
            "message_content": None,
            "status": "READY_FOR_CONFIRMATION",
            "needs_clarification": False,
            "clarification_question": None,
            "confirmation_message": "Call Rahul?",
            "requires_confirmation": False,
        })

        with self.assertRaises(ValueError):
            understand_action(
                client=self.client,
                model_name="test-model",
                message="Call Rahul",
            )

    def test_gemini_does_not_receive_action_id_field(self):
        self.set_gemini_response({
            "intent": "MAKE_CALL",
            "recipient": "Rahul",
            "message_content": None,
            "status": "READY_FOR_CONFIRMATION",
            "needs_clarification": False,
            "clarification_question": None,
            "confirmation_message": "Call Rahul?",
            "requires_confirmation": True,
        })

        understand_action(
            client=self.client,
            model_name="test-model",
            message="Call Rahul",
        )

        call_kwargs = (
            self.client.models.generate_content.call_args.kwargs
        )

        response_schema = call_kwargs["config"].response_schema

        self.assertIs(
            response_schema,
            ActionIntentExtraction,
        )

        self.assertNotIn(
            "action_id",
            response_schema.model_fields,
        )


if __name__ == "__main__":
    unittest.main()
