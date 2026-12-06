
import json
import logging
import os

import requests


logger = logging.getLogger("sarthi.olostep")

OLOSTEP_API_URL = "https://api.olostep.com/v1/answers"
REQUEST_TIMEOUT = 60


class OlostepServiceError(Exception):
    """Raised when the Olostep service cannot complete a request."""


def answer_question(task: str) -> dict:
    """Get a source-backed answer from Olostep."""

    api_key = os.getenv("OLOSTEP_API_KEY")

    if not api_key:
        raise OlostepServiceError(
            "Olostep API key is not configured."
        )

    try:
        response = requests.post(
            OLOSTEP_API_URL,
            headers={
                "Authorization": f"Bearer {api_key}",
                "Content-Type": "application/json",
            },
            json={"task": task},
            timeout=REQUEST_TIMEOUT,
        )

        response.raise_for_status()
        data = response.json()

    except requests.Timeout:
        logger.warning("Olostep request timed out.")
        raise OlostepServiceError(
            "Web research took too long. Please try again."
        ) from None

    except requests.exceptions.JSONDecodeError:
        logger.error("Olostep returned invalid JSON.")
        raise OlostepServiceError(
            "Olostep returned an invalid response."
        ) from None

    except requests.RequestException:
        logger.exception("Olostep API request failed.")
        raise OlostepServiceError(
            "Unable to retrieve web research at the moment."
        ) from None

    if not isinstance(data, dict):
        raise OlostepServiceError(
            "Olostep returned an unexpected response."
        )

    result = data.get("result")
    sources = data.get("sources", [])

    if isinstance(result, dict):
        raw_answer = (
            result.get("json_content")
            or result.get("answer")
            or result.get("text")
        )

        sources = result.get("sources", sources)

        if isinstance(raw_answer, str):
            try:
                parsed_answer = json.loads(raw_answer)
            except json.JSONDecodeError:
                parsed_answer = raw_answer
        else:
            parsed_answer = raw_answer

        if isinstance(parsed_answer, dict):
            if set(parsed_answer.keys()) == {"result"}:
                answer = parsed_answer["result"]
            else:
                answer = json.dumps(
                    parsed_answer,
                    ensure_ascii=False
                )

        elif isinstance(parsed_answer, list):
            answer = json.dumps(
                parsed_answer,
                ensure_ascii=False
            )

        else:
            answer = parsed_answer

    elif isinstance(result, str):
        answer = result

    else:
        # Support Olostep's documented top-level REST response.
        answer_fields = {
            key: value
            for key, value in data.items()
            if key != "sources"
        }

        answer = (
            json.dumps(answer_fields, ensure_ascii=False)
            if answer_fields
            else None
        )

    if not answer:
        raise OlostepServiceError(
            "No answer was returned by the web research service."
        )

    if not isinstance(answer, str):
        answer = str(answer)

    if not isinstance(sources, list):
        sources = []

    valid_sources = [
        source
        for source in sources
        if isinstance(source, str)
        and source.startswith(("https://", "http://"))
    ]

    return {
        "answer": answer,
        "sources": valid_sources,
    }
