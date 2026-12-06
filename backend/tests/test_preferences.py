import unittest
from unittest.mock import patch

from fastapi.testclient import TestClient

from app import main


class TestPreferencesEndpoint(unittest.TestCase):

    def setUp(self):
        self.client = TestClient(main.app)

    @patch("app.main.get_db_connection")
    def test_new_user_receives_default_preferences(self, mock_db):
        connection = mock_db.return_value
        connection.execute.return_value.fetchone.return_value = None

        response = self.client.get(
            "/users/new-test-user/preferences"
        )

        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json(), {
            "preferred_language": "English",
            "explanation_level": "simple",
            "instruction_style": "step_by_step",
            "speech_speed": "slow",
        })

        connection.close.assert_called_once()


if __name__ == "__main__":
    unittest.main()