
import unittest

from fastapi.testclient import TestClient

from app import main


class TestConversationOwnership(unittest.TestCase):

    def setUp(self):
        self.client = TestClient(main.app)
        self.conversation_id = "ownership-test-conversation"

        # Remove leftover data from previous test runs
        main.conversations.pop(self.conversation_id, None)
        main.conversation_owners.pop(self.conversation_id, None)

        # Create a conversation belonging to User A
        main.conversations[self.conversation_id] = []
        main.conversation_owners[self.conversation_id] = "user-a"

    def tearDown(self):
        main.conversations.pop(self.conversation_id, None)
        main.conversation_owners.pop(self.conversation_id, None)

    def test_chat_rejects_access_from_another_user(self):
        response = self.client.post(
            "/chat",
            json={
                "message": "Hello Sarathi",
                "user_id": "user-b",
                "conversation_id": self.conversation_id
            }
        )

        self.assertEqual(response.status_code, 403)
        self.assertEqual(
            response.json()["detail"],
            "You are not authorized to access this conversation."
        )

    def test_screen_share_rejects_access_from_another_user(self):
        response = self.client.post(
            "/screen-share/analyze",
            data={
                "user_id": "user-b",
                "conversation_id": self.conversation_id
            },
            files={
                "image": (
                    "screen.png",
                    b"test-image-data",
                    "image/png"
                )
            }
        )

        self.assertEqual(response.status_code, 403)
        self.assertEqual(
            response.json()["detail"],
            "You are not authorized to access this conversation."
        )


if __name__ == "__main__":
    unittest.main()
