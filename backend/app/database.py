

import sqlite3
from pathlib import Path

# Store the database inside the backend folder
DATABASE_PATH = Path(__file__).resolve().parent.parent / "sarathi.db"


def get_db_connection():
    connection = sqlite3.connect(DATABASE_PATH)
    connection.row_factory = sqlite3.Row
    return connection


def init_db():
    connection = get_db_connection()

    try:
        connection.execute("""
            CREATE TABLE IF NOT EXISTS user_preferences (
                user_id TEXT PRIMARY KEY,
                preferred_language TEXT,
                explanation_level TEXT DEFAULT 'simple',
                instruction_style TEXT DEFAULT 'step_by_step',
                speech_speed TEXT DEFAULT 'slow'
            )
        """)

        connection.execute("""
            CREATE TABLE IF NOT EXISTS reminders (
                reminder_id TEXT PRIMARY KEY,
                user_id TEXT NOT NULL,
                title TEXT NOT NULL,
                date TEXT NOT NULL,
                time TEXT NOT NULL,
                timezone TEXT NOT NULL DEFAULT 'Asia/Kolkata',
                status TEXT NOT NULL DEFAULT 'pending'
                    CHECK (status IN ('pending', 'completed')),
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL
            )
        """)

        connection.execute("""
            CREATE INDEX IF NOT EXISTS idx_reminders_user_date
            ON reminders (user_id, date, time)
        """)

        connection.commit()

    finally:
        connection.close()
