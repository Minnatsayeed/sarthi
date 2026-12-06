
import unittest
from unittest.mock import patch

from fastapi.testclient import TestClient

from app import main


class TestOlostepEndpoint(unittest.TestCase):

    def setUp(self):
        self.client = TestClient(main.app)

    @patch("app.main.answer_question")
    def test_successful_research(self, mock_answer):
        mock_answer.return_value = {
            "answer": "Here are the application instructions.",
            "sources": [
                "https://example.com/official-guide"
            ],
        }

        response = self.client.post(
            "/olostep/research",
            json={
                "user_id": "test-user",
                "task": "How do I apply for a government scheme?",
            },
        )

        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json(), {
            "answer": "Here are the application instructions.",
            "sources": [
                "https://example.com/official-guide"
            ],
        })

        mock_answer.assert_called_once_with(
            "How do I apply for a government scheme?"
        )

    @patch("app.main.answer_question")
    def test_olostep_failure_returns_502(self, mock_answer):
        from app.olostep_service import OlostepServiceError

        mock_answer.side_effect = OlostepServiceError(
            "Unable to retrieve web research at the moment."
        )

        response = self.client.post(
            "/olostep/research",
            json={
                "user_id": "test-user",
                "task": "Find official application instructions.",
            },
        )

        self.assertEqual(response.status_code, 502)
        self.assertIn(
            "Unable to retrieve web research",
            response.json()["detail"],
        )

    def test_empty_task_is_rejected(self):
        response = self.client.post(
            "/olostep/research",
            json={
                "user_id": "test-user",
                "task": "     ",
            },
        )

        self.assertEqual(response.status_code, 422)

    def test_missing_user_id_is_rejected(self):
        response = self.client.post(
            "/olostep/research",
            json={
                "task": "Find official application instructions.",
            },
        )

        self.assertEqual(response.status_code, 422)


if __name__ == "__main__":
    unittest.main()
