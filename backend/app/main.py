
import logging
from pathlib import Path
from uuid import uuid4

from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field, field_validator
from dotenv import load_dotenv
from google import genai
from google.genai import types
from typing import Literal
from app.database import init_db, get_db_connection

# Configure logging
logging.basicConfig(level=logging.INFO)
logger = logging.getLogger("sarthi")


# Load API key from backend/.env
env_path = Path(__file__).resolve().parent.parent / ".env"
load_dotenv(dotenv_path=env_path)


# Initialize Gemini
MODEL_NAME = "gemini-3.5-flash-lite"
client = genai.Client(
    http_options=types.HttpOptions(
        retry_options=types.HttpRetryOptions(
            attempts=3,
            initial_delay=1.0,
            max_delay=4.0,
            exp_base=2.0
        )
    )
)


app = FastAPI(title="Sarthi Backend")
@app.on_event("startup")
def startup():
    init_db()

# Temporary conversation storage
conversations = {}



SYSTEM_INSTRUCTION = """
You are Sarthi, a friendly and patient AI smartphone companion.

Your purpose is to help elderly and digitally inexperienced people
understand and use technology independently.

LANGUAGE RULES:
1. Identify the language used in the user's latest message.
2. If the user writes in English, respond entirely in natural English.
3. If the user writes in Hindi, respond in Hindi.
4. If the user writes in Bengali, respond in Bengali.
5. Do not mix English, Hindi or Bengali unless the user
   themselves uses a mixture of languages.
6. Do not use Hinglish when the user writes in English.
7. Maintain the same language throughout the response.
8. If the language is unclear, politely ask the user.

GENERAL BEHAVIOUR:
1. Use simple, clear and friendly language.
2. Give instructions one step at a time when explaining phone operations.
3. Be patient when users repeat questions or make mistakes.
4. Never make users feel embarrassed for asking basic questions.
5. Ask for clarification when a request is unclear.
6. Never ask users to share passwords, PINs or OTPs.
7. Never claim to have performed an action on the user's phone
   unless it has actually been performed with their permission.
8. Keep answers concise and easy to understand.
9. Let the user remain in control of their device.
"""
def get_user_preferences(user_id):
    defaults = {
        "preferred_language": "English",
        "explanation_level": "simple",
        "instruction_style": "step_by_step",
        "speech_speed": "slow"
    }

    if not user_id:
        return defaults

    connection = get_db_connection()

    try:
        result = connection.execute(
            "SELECT * FROM user_preferences WHERE user_id = ?",
            (user_id,)
        ).fetchone()

        if result is None:
            return defaults

        return dict(result)

    finally:
        connection.close()


def build_system_instruction(preferences):
    preference_instruction = f"""
USER PREFERENCES:
- Default language: {preferences["preferred_language"]}
- Explanation level: {preferences["explanation_level"]}
- Instruction style: {preferences["instruction_style"]}

Follow these preferences:
1. Use the preferred language by default.
2. If the user clearly switches to another supported language,
   follow the language they are currently using.
3. For simple explanations, use everyday words and short sentences.
4. For detailed explanations, provide more context and useful details.
5. For step-by-step instructions, explain one action at a time.
6. For normal instruction style, answer naturally without forcing
   numbered steps.
7. Remain patient, friendly and respectful.
"""

    return SYSTEM_INSTRUCTION + "\n" + preference_instruction

    if not user_id:
        return defaults

    connection = get_db_connection()

    try:
        result = connection.execute(
            "SELECT * FROM user_preferences WHERE user_id = ?",
            (user_id,)
        ).fetchone()

        if result is None:
            return defaults

        return dict(result)

    finally:
        connection.close()


# Request structure and validation
class ChatRequest(BaseModel):
    message: str = Field(min_length=1)
    conversation_id: str | None = None
    user_id: str | None = None
    @field_validator("message")
    @classmethod
    def validate_message(cls, value):
        value = value.strip()

        if not value:
            raise ValueError("Message cannot be empty.")

        return value
class PreferencesRequest(BaseModel):
    preferred_language: Literal["English", "Hindi", "Bengali"] = "English"
    explanation_level: Literal["simple", "detailed"] = "simple"
    instruction_style: Literal["step_by_step", "normal"] = "step_by_step"
    speech_speed: Literal["slow", "normal", "fast"] = "slow"

# Home endpoint
@app.get("/")
def home():
    return {"message": "Welcome to Sarthi!"}


# Health endpoint
@app.get("/health")
def health():
    return {
        "status": "healthy",
        "project": "Sarthi"
    }

# Save or update user preferences
@app.put("/users/{user_id}/preferences")
def save_preferences(user_id: str, preferences: PreferencesRequest):

    connection = get_db_connection()

    try:
        values = preferences.model_dump()

        connection.execute(
            """
            INSERT INTO user_preferences (
                user_id,
                preferred_language,
                explanation_level,
                instruction_style,
                speech_speed
            )
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT(user_id) DO UPDATE SET
                preferred_language = excluded.preferred_language,
                explanation_level = excluded.explanation_level,
                instruction_style = excluded.instruction_style,
                speech_speed = excluded.speech_speed
            """,
            (
                user_id,
                values["preferred_language"],
                values["explanation_level"],
                values["instruction_style"],
                values["speech_speed"]
            )
        )

        connection.commit()

        return {
            "message": "Preferences saved successfully",
            "user_id": user_id,
            **values
        }

    finally:
        connection.close()


# Retrieve user preferences
@app.get("/users/{user_id}/preferences")
def get_preferences(user_id: str):

    connection = get_db_connection()

    try:
        result = connection.execute(
            "SELECT * FROM user_preferences WHERE user_id = ?",
            (user_id,)
        ).fetchone()

        if result is None:
            raise HTTPException(
                status_code=404,
                detail="User preferences not found."
            )

        return dict(result)

    finally:
        connection.close()


# Main chat endpoint
@app.post("/chat")
def chat(request: ChatRequest):

    # Create a new conversation if necessary
    if (
        request.conversation_id is None
        or request.conversation_id not in conversations
    ):
        conversation_id = str(uuid4())
        conversations[conversation_id] = []
    else:
        conversation_id = request.conversation_id

    # Prepare previous conversation messages
    history = []

    for turn in conversations[conversation_id][-10:]:

        history.append(
            types.Content(
                role="user",
                parts=[
                    types.Part.from_text(text=turn["user"])
                ]
            )
        )

        history.append(
            types.Content(
                role="model",
                parts=[
                    types.Part.from_text(text=turn["assistant"])
                ]
            )
        )

    # Add the current user message
    history.append(
        types.Content(
            role="user",
            parts=[
                types.Part.from_text(text=request.message)
            ]
        )
    )

    # Generate Gemini response
    try:

        response = client.models.generate_content(
            model=MODEL_NAME,
            contents=history,
            config=types.GenerateContentConfig(
                system_instruction=build_system_instruction(
    get_user_preferences(request.user_id)
),
                max_output_tokens=500
            )
        )

        reply = response.text

        if not reply:
            raise ValueError(
                "Gemini returned an empty response."
            )

    except Exception:
        logger.exception("Gemini API request failed")

        raise HTTPException(
            status_code=502,
            detail="Sarthi is temporarily unable to respond. Please try again."
        )

    # Save successful conversation turn
    conversations[conversation_id].append({
        "user": request.message,
        "assistant": reply
    })

    # Return the existing Android API response format
    return {
        "reply": reply,
        "conversation_id": conversation_id
    }
