
import os
import unittest
from unittest.mock import Mock, patch

import requests

from app.olostep_service import (
    answer_question,
    OlostepServiceError,
)


class TestOlostepService(unittest.TestCase):

    @patch.dict(os.environ, {"OLOSTEP_API_KEY": "test-api-key"})
    @patch("app.olostep_service.requests.post")
    def test_successful_response_parsing(self, mock_post):
        mock_response = Mock()
        mock_response.json.return_value = {
            "result": {
                "json_content": '{"result": "Application instructions found."}',
                "sources": [
                    "https://example.com/guide",
                    "invalid-source",
                ],
            }
        }
        mock_post.return_value = mock_response

        result = answer_question("Find application instructions")

        self.assertEqual(
            result["answer"],
            "Application instructions found."
        )
        self.assertEqual(
            result["sources"],
            ["https://example.com/guide"]
        )

        mock_post.assert_called_once()
        self.assertEqual(
            mock_post.call_args.kwargs["headers"]["Authorization"],
            "Bearer test-api-key"
        )

    @patch.dict(os.environ, {}, clear=True)
    @patch("app.olostep_service.requests.post")
    def test_missing_api_key(self, mock_post):
        with self.assertRaises(OlostepServiceError):
            answer_question("Find information")

        mock_post.assert_not_called()

    @patch.dict(os.environ, {"OLOSTEP_API_KEY": "test-api-key"})
    @patch("app.olostep_service.requests.post")
    def test_timeout_handling(self, mock_post):
        mock_post.side_effect = requests.Timeout()

        with self.assertRaises(OlostepServiceError) as context:
            answer_question("Find information")

        self.assertIn(
            "took too long",
            str(context.exception)
        )

    @patch.dict(os.environ, {"OLOSTEP_API_KEY": "test-api-key"})
    @patch("app.olostep_service.requests.post")
    def test_http_error_handling(self, mock_post):
        mock_response = Mock()
        mock_response.raise_for_status.side_effect = (
            requests.HTTPError("API failure")
        )
        mock_post.return_value = mock_response

        with self.assertRaises(OlostepServiceError) as context:
            answer_question("Find information")

        self.assertIn(
            "Unable to retrieve web research",
            str(context.exception)
        )

    @patch.dict(os.environ, {"OLOSTEP_API_KEY": "test-api-key"})
    @patch("app.olostep_service.requests.post")
    def test_top_level_response_parsing(self, mock_post):
        mock_response = Mock()
        mock_response.json.return_value = {
            "answer": "Official application instructions found.",
            "sources": [
                "https://example.com/official-guide"
            ],
        }
        mock_post.return_value = mock_response

        result = answer_question("Find official application instructions")

        self.assertIn(
            "Official application instructions found.",
            result["answer"]
        )
        self.assertEqual(
            result["sources"],
            ["https://example.com/official-guide"]
        )

if __name__ == "__main__":
    unittest.main()
