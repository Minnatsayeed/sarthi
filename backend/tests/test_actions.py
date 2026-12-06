
import json
import unittest
from types import SimpleNamespace
from unittest.mock import patch

from fastapi.testclient import TestClient

from app import main


class TestActionsEndpoint(unittest.TestCase):

    def setUp(self):
        self.client = TestClient(main.app)
        self.conversation_id = "test-action-conversation"

        # Keep this endpoint's tests isolated from other tests.
        main.conversations.pop(self.conversation_id, None)

    def tearDown(self):
        main.conversations.pop(self.conversation_id, None)

    @staticmethod
    def make_gemini_response(
        intent,
        recipient=None,
        message_content=None,
        status="NOT_ACTIONABLE",
        needs_clarification=False,
        clarification_question=None,
        confirmation_message=None,
        requires_confirmation=False,
    ):
        """Build a mock Gemini response using the extraction schema."""

        return SimpleNamespace(
            text=json.dumps({
                "intent": intent,
                "recipient": recipient,
                "message_content": message_content,
                "status": status,
                "needs_clarification": needs_clarification,
                "clarification_question": clarification_question,
                "confirmation_message": confirmation_message,
                "requires_confirmation": requires_confirmation,
            })
        )

    def post_action(self, message, **extra_fields):
        payload = {
            "user_id": "test-user",
            "message": message,
        }
        payload.update(extra_fields)

        return self.client.post(
            "/actions/understand",
            json=payload,
        )

    def test_send_message_returns_ready_draft(self):
        mock_response = self.make_gemini_response(
            intent="SEND_MESSAGE",
            recipient="Rahul",
            message_content="I will reach home by 6 PM.",
            status="READY_FOR_CONFIRMATION",
            confirmation_message=(
                "Send this message to Rahul: "
                "I will reach home by 6 PM. Do you confirm?"
            ),
            requires_confirmation=True,
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response,
        ):
            response = self.post_action(
                "Send Rahul a message saying I will reach home by 6 PM."
            )

        self.assertEqual(response.status_code, 200)

        data = response.json()

        self.assertIsNotNone(data["action_id"])
        self.assertEqual(data["intent"], "SEND_MESSAGE")
        self.assertEqual(data["recipient"], "Rahul")
        self.assertEqual(
            data["message_content"],
            "I will reach home by 6 PM.",
        )
        self.assertEqual(data["status"], "READY_FOR_CONFIRMATION")
        self.assertFalse(data["needs_clarification"])
        self.assertIsNone(data["clarification_question"])
        self.assertIsNotNone(data["confirmation_message"])
        self.assertTrue(data["requires_confirmation"])

    def test_make_call_returns_ready_draft(self):
        mock_response = self.make_gemini_response(
            intent="MAKE_CALL",
            recipient="Mother",
            status="READY_FOR_CONFIRMATION",
            confirmation_message="Do you want to call Mother?",
            requires_confirmation=True,
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response,
        ):
            response = self.post_action("Call my mother.")

        self.assertEqual(response.status_code, 200)

        data = response.json()

        self.assertIsNotNone(data["action_id"])
        self.assertEqual(data["intent"], "MAKE_CALL")
        self.assertEqual(data["recipient"], "Mother")
        self.assertIsNone(data["message_content"])
        self.assertEqual(data["status"], "READY_FOR_CONFIRMATION")
        self.assertTrue(data["requires_confirmation"])

    def test_missing_recipient_requires_clarification(self):
        mock_response = self.make_gemini_response(
            intent="SEND_MESSAGE",
            message_content="I will be late.",
            status="NEEDS_CLARIFICATION",
            needs_clarification=True,
            clarification_question="Who should I send this message to?",
            requires_confirmation=True,
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response,
        ):
            response = self.post_action(
                "Send a message saying I will be late."
            )

        self.assertEqual(response.status_code, 200)

        data = response.json()

        self.assertIsNone(data["action_id"])
        self.assertEqual(data["status"], "NEEDS_CLARIFICATION")
        self.assertTrue(data["needs_clarification"])
        self.assertIsNone(data["recipient"])
        self.assertIsNotNone(data["clarification_question"])
        self.assertIsNone(data["confirmation_message"])
        self.assertTrue(data["requires_confirmation"])

    def test_missing_message_content_requires_clarification(self):
        mock_response = self.make_gemini_response(
            intent="SEND_MESSAGE",
            recipient="Rahul",
            status="NEEDS_CLARIFICATION",
            needs_clarification=True,
            clarification_question="What should the message say?",
            requires_confirmation=True,
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response,
        ):
            response = self.post_action("Send Rahul a message.")

        self.assertEqual(response.status_code, 200)

        data = response.json()

        self.assertIsNone(data["action_id"])
        self.assertEqual(data["intent"], "SEND_MESSAGE")
        self.assertEqual(data["recipient"], "Rahul")
        self.assertIsNone(data["message_content"])
        self.assertEqual(data["status"], "NEEDS_CLARIFICATION")
        self.assertTrue(data["needs_clarification"])
        self.assertTrue(data["requires_confirmation"])

    def test_unclear_call_recipient_requires_clarification(self):
        mock_response = self.make_gemini_response(
            intent="MAKE_CALL",
            status="NEEDS_CLARIFICATION",
            needs_clarification=True,
            clarification_question="Which person would you like to call?",
            requires_confirmation=True,
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response,
        ):
            response = self.post_action("Call him.")

        self.assertEqual(response.status_code, 200)

        data = response.json()

        self.assertIsNone(data["action_id"])
        self.assertEqual(data["intent"], "MAKE_CALL")
        self.assertEqual(data["status"], "NEEDS_CLARIFICATION")
        self.assertTrue(data["needs_clarification"])
        self.assertTrue(data["requires_confirmation"])

    def test_unrelated_request_returns_not_actionable(self):
        mock_response = self.make_gemini_response(
            intent="NONE",
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response,
        ):
            response = self.post_action("What is the weather today?")

        self.assertEqual(response.status_code, 200)

        data = response.json()

        self.assertIsNone(data["action_id"])
        self.assertEqual(data["intent"], "NONE")
        self.assertEqual(data["status"], "NOT_ACTIONABLE")
        self.assertFalse(data["needs_clarification"])
        self.assertFalse(data["requires_confirmation"])

        self.assertIsNone(data["recipient"])
        self.assertIsNone(data["message_content"])
        self.assertIsNone(data["clarification_question"])
        self.assertIsNone(data["confirmation_message"])

    def test_response_contains_exactly_nine_fields(self):
        mock_response = self.make_gemini_response(
            intent="MAKE_CALL",
            recipient="Rahul",
            status="READY_FOR_CONFIRMATION",
            confirmation_message="Do you want to call Rahul?",
            requires_confirmation=True,
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response,
        ):
            response = self.post_action("Call Rahul.")

        self.assertEqual(response.status_code, 200)

        expected_fields = {
            "action_id",
            "intent",
            "recipient",
            "message_content",
            "status",
            "needs_clarification",
            "clarification_question",
            "confirmation_message",
            "requires_confirmation",
        }

        self.assertEqual(set(response.json().keys()), expected_fields)
        self.assertEqual(len(response.json()), 9)

    def test_action_id_is_generated_only_for_ready_drafts(self):
        ready_response = self.make_gemini_response(
            intent="MAKE_CALL",
            recipient="Rahul",
            status="READY_FOR_CONFIRMATION",
            confirmation_message="Do you want to call Rahul?",
            requires_confirmation=True,
        )

        clarification_response = self.make_gemini_response(
            intent="MAKE_CALL",
            status="NEEDS_CLARIFICATION",
            needs_clarification=True,
            clarification_question="Who would you like to call?",
            requires_confirmation=True,
        )

        with patch.object(
            main.client.models,
            "generate_content",
            side_effect=[ready_response, clarification_response],
        ):
            ready_result = self.post_action("Call Rahul.")
            clarification_result = self.post_action("Call someone.")

        self.assertEqual(ready_result.status_code, 200)
        self.assertEqual(clarification_result.status_code, 200)

        self.assertIsNotNone(ready_result.json()["action_id"])
        self.assertIsNone(clarification_result.json()["action_id"])

    def test_action_ids_are_unique_for_separate_ready_drafts(self):
        mock_response = self.make_gemini_response(
            intent="MAKE_CALL",
            recipient="Rahul",
            status="READY_FOR_CONFIRMATION",
            confirmation_message="Do you want to call Rahul?",
            requires_confirmation=True,
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response,
        ):
            first = self.post_action("Call Rahul.")
            second = self.post_action("Please call Rahul.")

        self.assertEqual(first.status_code, 200)
        self.assertEqual(second.status_code, 200)

        self.assertNotEqual(
            first.json()["action_id"],
            second.json()["action_id"],
        )

    def test_preferred_language_is_passed_to_gemini_instruction(self):
        mock_response = self.make_gemini_response(
            intent="MAKE_CALL",
            status="NEEDS_CLARIFICATION",
            needs_clarification=True,
            clarification_question="किसे कॉल करना चाहते हैं?",
            requires_confirmation=True,
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response,
        ) as mock_generate:
            response = self.post_action(
                "कॉल करना है",
                preferred_language="Hindi",
            )

        self.assertEqual(response.status_code, 200)

        config = mock_generate.call_args.kwargs["config"]

        self.assertIn(
            "Hindi",
            config.system_instruction,
        )

    def test_bengali_language_is_supported(self):
        mock_response = self.make_gemini_response(
            intent="MAKE_CALL",
            status="NEEDS_CLARIFICATION",
            needs_clarification=True,
            clarification_question="আপনি কাকে ফোন করতে চান?",
            requires_confirmation=True,
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response,
        ) as mock_generate:
            response = self.post_action(
                "আমি ফোন করতে চাই",
                preferred_language="Bengali",
            )

        self.assertEqual(response.status_code, 200)

        config = mock_generate.call_args.kwargs["config"]

        self.assertIn(
            "Bengali",
            config.system_instruction,
        )

    def test_conversation_context_is_passed_to_gemini(self):
        main.conversations[self.conversation_id] = [
            {
                "user": "I want to contact Rahul.",
                "assistant": "What would you like to tell Rahul?",
            }
        ]

        mock_response = self.make_gemini_response(
            intent="SEND_MESSAGE",
            recipient="Rahul",
            message_content="I will arrive soon.",
            status="READY_FOR_CONFIRMATION",
            confirmation_message=(
                "Send this message to Rahul: "
                "I will arrive soon. Do you confirm?"
            ),
            requires_confirmation=True,
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response,
        ) as mock_generate:
            response = self.post_action(
                "Tell him I will arrive soon.",
                conversation_id=self.conversation_id,
            )

        self.assertEqual(response.status_code, 200)

        config = mock_generate.call_args.kwargs["config"]

        self.assertIn(
            "I want to contact Rahul.",
            config.system_instruction,
        )
        self.assertIn(
            "What would you like to tell Rahul?",
            config.system_instruction,
        )

    def test_action_endpoint_does_not_modify_conversation_history(self):
        original_history = [
            {
                "user": "Hello",
                "assistant": "How can I help?",
            }
        ]

        main.conversations[self.conversation_id] = list(original_history)

        mock_response = self.make_gemini_response(
            intent="MAKE_CALL",
            recipient="Rahul",
            status="READY_FOR_CONFIRMATION",
            confirmation_message="Do you want to call Rahul?",
            requires_confirmation=True,
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response,
        ):
            response = self.post_action(
                "Call Rahul.",
                conversation_id=self.conversation_id,
            )

        self.assertEqual(response.status_code, 200)
        self.assertEqual(
            main.conversations[self.conversation_id],
            original_history,
        )

    def test_unknown_conversation_does_not_crash(self):
        mock_response = self.make_gemini_response(
            intent="MAKE_CALL",
            recipient="Rahul",
            status="READY_FOR_CONFIRMATION",
            confirmation_message="Do you want to call Rahul?",
            requires_confirmation=True,
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response,
        ):
            response = self.post_action(
                "Call Rahul.",
                conversation_id="unknown-action-conversation",
            )

        self.assertEqual(response.status_code, 200)

    def test_empty_message_is_rejected(self):
        response = self.post_action("   ")

        self.assertEqual(response.status_code, 422)

    def test_missing_user_id_is_rejected(self):
        response = self.client.post(
            "/actions/understand",
            json={"message": "Call Rahul."},
        )

        self.assertEqual(response.status_code, 422)

    def test_unsupported_language_is_rejected(self):
        response = self.post_action(
            "Call Rahul.",
            preferred_language="French",
        )

        self.assertEqual(response.status_code, 422)

    def test_invalid_gemini_response_returns_502(self):
        mock_response = SimpleNamespace(
            text='{"intent": "INVALID_INTENT"}'
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response,
        ):
            response = self.post_action("Call Rahul.")

        self.assertEqual(response.status_code, 502)
        self.assertEqual(
            response.json()["detail"],
            "Unable to understand the call or messaging request. "
            "Please try again.",
        )

    def test_empty_gemini_response_returns_502(self):
        mock_response = SimpleNamespace(text=None)

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response,
        ):
            response = self.post_action("Call Rahul.")

        self.assertEqual(response.status_code, 502)

    def test_gemini_failure_returns_502(self):
        with patch.object(
            main.client.models,
            "generate_content",
            side_effect=RuntimeError("Gemini unavailable"),
        ):
            response = self.post_action("Call Rahul.")

        self.assertEqual(response.status_code, 502)
        self.assertEqual(
            response.json()["detail"],
            "Unable to understand the call or messaging request. "
            "Please try again.",
        )


if __name__ == "__main__":
    unittest.main()
