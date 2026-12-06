
import re
from datetime import date as Date, datetime, timezone as dt_timezone
from uuid import uuid4
from zoneinfo import ZoneInfo

from fastapi import APIRouter, HTTPException, Query
from pydantic import BaseModel, Field, field_validator

from app.database import get_db_connection


router = APIRouter(tags=["Reminders"])


class CreateReminderRequest(BaseModel):
    title: str = Field(..., min_length=1, max_length=200)
    date: Date
    time: str
    timezone: str = "Asia/Kolkata"
    confirmed: bool

    @field_validator("title")
    @classmethod
    def validate_title(cls, value):
        value = value.strip()
        if not value:
            raise ValueError("Reminder title cannot be empty.")
        return value

    @field_validator("time")
    @classmethod
    def validate_time(cls, value):
        if not re.fullmatch(r"(?:[01]\d|2[0-3]):[0-5]\d", value):
            raise ValueError("Time must use HH:mm format.")
        return value

    @field_validator("timezone")
    @classmethod
    def validate_timezone(cls, value):
        try:
            ZoneInfo(value)
        except Exception:
            raise ValueError("Invalid timezone.")
        return value


@router.post("/users/{user_id}/reminders", status_code=201)
def create_reminder(user_id: str, request: CreateReminderRequest):

    if not request.confirmed:
        raise HTTPException(
            status_code=409,
            detail="User confirmation is required before creating a reminder."
        )

    reminder_id = str(uuid4())
    now = datetime.now(dt_timezone.utc).isoformat()

    connection = get_db_connection()

    try:
        connection.execute(
            """
            INSERT INTO reminders (
                reminder_id, user_id, title, date, time,
                timezone, status, created_at, updated_at
            )
            VALUES (?, ?, ?, ?, ?, ?, 'pending', ?, ?)
            """,
            (
                reminder_id,
                user_id,
                request.title,
                request.date.isoformat(),
                request.time,
                request.timezone,
                now,
                now
            )
        )

        connection.commit()

        return {
            "success": True,
            "message": "Reminder created successfully.",
            "reminder": {
                "reminder_id": reminder_id,
                "user_id": user_id,
                "title": request.title,
                "date": request.date.isoformat(),
                "time": request.time,
                "timezone": request.timezone,
                "status": "pending",
                "created_at": now,
                "updated_at": now
            }
        }

    finally:
        connection.close()

@router.get("/users/{user_id}/reminders")
def list_reminders(
    user_id: str,
    date: Date | None = Query(default=None)
):

    connection = get_db_connection()

    try:
        if date is not None:
            rows = connection.execute(
                """
                SELECT * FROM reminders
                WHERE user_id = ? AND date = ?
                ORDER BY date, time
                """,
                (user_id, date.isoformat())
            ).fetchall()
        else:
            rows = connection.execute(
                """
                SELECT * FROM reminders
                WHERE user_id = ?
                ORDER BY date, time
                """,
                (user_id,)
            ).fetchall()

        return {
            "success": True,
            "count": len(rows),
            "reminders": [dict(row) for row in rows]
        }

    finally:
        connection.close()

# Request model for updating a reminder
class UpdateReminderRequest(BaseModel):
    title: str | None = Field(default=None, min_length=1, max_length=200)
    date: Date | None = None
    time: str | None = None
    timezone: str | None = None
    confirmed: bool

    @field_validator("title")
    @classmethod
    def validate_title(cls, value):
        if value is not None:
            value = value.strip()
            if not value:
                raise ValueError("Reminder title cannot be empty.")
        return value

    @field_validator("time")
    @classmethod
    def validate_time(cls, value):
        if value is not None and not re.fullmatch(
            r"(?:[01]\d|2[0-3]):[0-5]\d", value
        ):
            raise ValueError("Time must use HH:mm format.")
        return value

    @field_validator("timezone")
    @classmethod
    def validate_timezone(cls, value):
        if value is not None:
            try:
                ZoneInfo(value)
            except Exception:
                raise ValueError("Invalid timezone.")
        return value


# Update an existing reminder
@router.put("/users/{user_id}/reminders/{reminder_id}")
def update_reminder(
    user_id: str,
    reminder_id: str,
    request: UpdateReminderRequest
):
    if not request.confirmed:
        raise HTTPException(
            status_code=409,
            detail="User confirmation is required before updating a reminder."
        )

    if all(
        value is None
        for value in (request.title, request.date, request.time, request.timezone)
    ):
        raise HTTPException(
            status_code=400,
            detail="Provide at least one field to update."
        )

    connection = get_db_connection()

    try:
        reminder = connection.execute(
            """
            SELECT * FROM reminders
            WHERE reminder_id = ? AND user_id = ?
            """,
            (reminder_id, user_id)
        ).fetchone()

        if reminder is None:
            raise HTTPException(
                status_code=404,
                detail="Reminder not found."
            )

        title = request.title if request.title is not None else reminder["title"]
        date = request.date.isoformat() if request.date is not None else reminder["date"]
        time = request.time if request.time is not None else reminder["time"]
        timezone = request.timezone if request.timezone is not None else reminder["timezone"]

        now = datetime.now(dt_timezone.utc).isoformat()

        connection.execute(
            """
            UPDATE reminders
            SET title = ?, date = ?, time = ?, timezone = ?, updated_at = ?
            WHERE reminder_id = ? AND user_id = ?
            """,
            (
                title,
                date,
                time,
                timezone,
                now,
                reminder_id,
                user_id
            )
        )

        connection.commit()

        updated = connection.execute(
            """
            SELECT * FROM reminders
            WHERE reminder_id = ? AND user_id = ?
            """,
            (reminder_id, user_id)
        ).fetchone()

        return {
            "success": True,
            "message": "Reminder updated successfully.",
            "reminder": dict(updated)
        }

    finally:
        connection.close()

class DeleteReminderRequest(BaseModel):
    confirmed: bool


@router.delete("/users/{user_id}/reminders/{reminder_id}")
def delete_reminder(
    user_id: str,
    reminder_id: str,
    request: DeleteReminderRequest
):
    if not request.confirmed:
        raise HTTPException(
            status_code=409,
            detail="User confirmation is required before deleting a reminder."
        )

    connection = get_db_connection()

    try:
        reminder = connection.execute(
            """
            SELECT * FROM reminders
            WHERE reminder_id = ? AND user_id = ?
            """,
            (reminder_id, user_id)
        ).fetchone()

        if reminder is None:
            raise HTTPException(
                status_code=404,
                detail="Reminder not found."
            )

        connection.execute(
            """
            DELETE FROM reminders
            WHERE reminder_id = ? AND user_id = ?
            """,
            (reminder_id, user_id)
        )

        connection.commit()

        return {
            "success": True,
            "message": "Reminder deleted successfully.",
            "reminder_id": reminder_id
        }

    finally:
        connection.close()

@router.patch("/users/{user_id}/reminders/{reminder_id}/complete")
def complete_reminder(
    user_id: str,
    reminder_id: str,
    request: DeleteReminderRequest
):
    if not request.confirmed:
        raise HTTPException(
            status_code=409,
            detail="User confirmation is required before completing a reminder."
        )

    connection = get_db_connection()

    try:
        reminder = connection.execute(
            """
            SELECT * FROM reminders
            WHERE reminder_id = ? AND user_id = ?
            """,
            (reminder_id, user_id)
        ).fetchone()

        if reminder is None:
            raise HTTPException(
                status_code=404,
                detail="Reminder not found."
            )

        updated_at = datetime.now(dt_timezone.utc).isoformat()

        connection.execute(
            """
            UPDATE reminders
            SET status = 'completed', updated_at = ?
            WHERE reminder_id = ? AND user_id = ?
            """,
            (updated_at, reminder_id, user_id)
        )

        connection.commit()

        updated_reminder = connection.execute(
            """
            SELECT * FROM reminders
            WHERE reminder_id = ? AND user_id = ?
            """,
            (reminder_id, user_id)
        ).fetchone()

        return {
            "success": True,
            "message": "Reminder marked as completed.",
            "reminder": dict(updated_reminder)
        }

    finally:
        connection.close()
