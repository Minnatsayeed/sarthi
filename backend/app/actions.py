
import logging
from collections.abc import Callable

from fastapi import APIRouter, HTTPException

from app.action_handler import (
    ActionUnderstandRequest,
    ActionUnderstandResponse,
    understand_action,
)


logger = logging.getLogger("sarthi.actions")


def create_actions_router(
    client,
    model_name: str,
    get_context: Callable[[str | None, str], str | None],
) -> APIRouter:
    """
    Create the call and messaging intent understanding router.

    Dependencies are injected by main.py to avoid circular imports.
    This router only prepares action drafts. It never executes calls
    or sends messages.
    """

    router = APIRouter(tags=["Actions"])

    @router.post(
        "/actions/understand",
        response_model=ActionUnderstandResponse,
    )
    def understand_action_endpoint(
        request: ActionUnderstandRequest,
    ):
        try:
            previous_context = get_context(
                request.conversation_id,
                request.user_id,
            )

            result = understand_action(
                client=client,
                model_name=model_name,
                message=request.message,
                preferred_language=request.preferred_language,
                previous_context=previous_context,
            )

            return result

        except HTTPException:
            raise

        except Exception:
            logger.exception(
                "Call and messaging intent understanding failed"
            )

            raise HTTPException(
                status_code=502,
                detail=(
                    "Unable to understand the call or messaging request. "
                    "Please try again."
                ),
            )

    return router
