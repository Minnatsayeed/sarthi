
import json
from unittest.mock import MagicMock

from app.action_handler import understand_action


def test_bengali_call_confirmation_preserves_recipient_script():
    client = MagicMock()

    client.models.generate_content.return_value.text = json.dumps({
        "intent": "MAKE_CALL",
        "recipient": "রাহুল",
        "message_content": None,
        "status": "READY_FOR_CONFIRMATION",
        "needs_clarification": False,
        "clarification_question": None,
        "confirmation_message": "আপনি কি rahul-কে ফোন করতে চান?",
        "requires_confirmation": True,
    })

    result = understand_action(
        client=client,
        model_name="test-model",
        message="রাহুলকে ফোন করো",
        preferred_language="Bengali",
    )

    assert result.recipient == "রাহুল"
    assert result.confirmation_message == "আপনি কি রাহুলকে ফোন করতে চান?"
    assert result.action_id is not None


def test_bengali_message_confirmation_preserves_content():
    client = MagicMock()
    original_content = "আমি ১০ মিনিটের মধ্যে পৌঁছাব"

    client.models.generate_content.return_value.text = json.dumps({
        "intent": "SEND_MESSAGE",
        "recipient": "রাহুল",
        "message_content": original_content,
        "status": "READY_FOR_CONFIRMATION",
        "needs_clarification": False,
        "clarification_question": None,
        "confirmation_message": "Gemini generated confirmation",
        "requires_confirmation": True,
    })

    result = understand_action(
        client=client,
        model_name="test-model",
        message="রাহুলকে মেসেজ পাঠাও",
        preferred_language="Bengali",
    )

    assert result.recipient == "রাহুল"
    assert result.message_content == original_content
    assert result.confirmation_message == (
        f"আপনি কি রাহুলকে এই বার্তাটি পাঠাতে চান: “{original_content}”?"
    )
    assert result.action_id is not None
