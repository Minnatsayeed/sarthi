
import io
import json
import unittest
from types import SimpleNamespace
from unittest.mock import patch

from fastapi.testclient import TestClient
from PIL import Image

from app import main


class TestScreenShare(unittest.TestCase):

    def setUp(self):
        main.init_db()
        self.client = TestClient(main.app)

        # Keep tests isolated from previous test data
        main.conversations.pop("test-conversation", None)
        main.conversation_owners.pop("test-conversation", None)

    def test_intent_endpoint_returns_valid_action(self):
        mock_response = SimpleNamespace(
            text=json.dumps({
                "action": "START_LIVE_SCREEN_SHARE",
                "message": "Please allow screen sharing."
            })
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response
        ):
            response = self.client.post(
                "/screen-share/intent",
                json={
                    "user_id": "test-user",
                    "message": "Please share my screen"
                }
            )

        self.assertEqual(response.status_code, 200)
        self.assertEqual(
            response.json()["action"],
            "START_LIVE_SCREEN_SHARE"
        )

    def test_intent_endpoint_rejects_empty_message(self):
        response = self.client.post(
            "/screen-share/intent",
            json={
                "user_id": "test-user",
                "message": "   "
            }
        )

        self.assertEqual(response.status_code, 422)

    def test_analyze_rejects_unknown_conversation(self):
        image_data = self.create_test_image()

        response = self.client.post(
            "/screen-share/analyze",
            data={
                "user_id": "test-user",
                "conversation_id": "unknown-conversation"
            },
            files={
                "image": ("screen.png", image_data, "image/png")
            }
        )

        self.assertEqual(response.status_code, 404)

    def test_analyze_rejects_invalid_image(self):
        main.conversations["test-conversation"] = []
        main.conversation_owners["test-conversation"] = "test-user"

        response = self.client.post(
            "/screen-share/analyze",
            data={
                "user_id": "test-user",
                "conversation_id": "test-conversation"
            },
            files={
                "image": ("screen.png", b"not-an-image", "image/png")
            }
        )

        self.assertEqual(response.status_code, 400)

    def test_analyze_rejects_oversized_image(self):
        main.conversations["test-conversation"] = []
        main.conversation_owners["test-conversation"] = "test-user"

        response = self.client.post(
            "/screen-share/analyze",
            data={
                "user_id": "test-user",
                "conversation_id": "test-conversation"
            },
            files={
                "image": (
                    "screen.png",
                    b"x" * (10 * 1024 * 1024 + 1),
                    "image/png"
                )
            }
        )

        self.assertEqual(response.status_code, 413)

    def test_analyze_returns_ai_response(self):
        main.conversations["test-conversation"] = []
        main.conversation_owners["test-conversation"] = "test-user"

        mock_response = SimpleNamespace(
            text=json.dumps({
                "analysis": "The image shows the phone settings screen.",
                "reply": "I can help you with these settings."
            })
        )

        with patch.object(
            main.client.models,
            "generate_content",
            return_value=mock_response
        ):
            response = self.client.post(
                "/screen-share/analyze",
                data={
                    "user_id": "test-user",
                    "conversation_id": "test-conversation",
                    "message": "What is visible?"
                },
                files={
                    "image": (
                        "screen.png",
                        self.create_test_image(),
                        "image/png"
                    )
                }
            )

        self.assertEqual(response.status_code, 200)
        self.assertIn("analysis", response.json())
        self.assertIn("reply", response.json())
        self.assertEqual(
            len(main.conversations["test-conversation"]),
            1
        )

    def test_analyze_handles_gemini_failure(self):
        main.conversations["test-conversation"] = []
        main.conversation_owners["test-conversation"] = "test-user"

        with patch.object(
            main.client.models,
            "generate_content",
            side_effect=RuntimeError("Gemini unavailable")
        ):
            response = self.client.post(
                "/screen-share/analyze",
                data={
                    "user_id": "test-user",
                    "conversation_id": "test-conversation"
                },
                files={
                    "image": (
                        "screen.png",
                        self.create_test_image(),
                        "image/png"
                    )
                }
            )

        self.assertEqual(response.status_code, 502)
        self.assertEqual(
            response.json()["detail"],
            "Unable to analyse the screen image. Please try again."
        )

    @staticmethod
    def create_test_image():
        image = Image.new("RGB", (100, 100), "white")
        buffer = io.BytesIO()
        image.save(buffer, format="PNG")
        return buffer.getvalue()


if __name__ == "__main__":
    unittest.main()
