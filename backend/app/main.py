

from fastapi import FastAPI
from pydantic import BaseModel, Field, field_validator
from uuid import uuid4

app = FastAPI(title="Sarthi Backend")


# Temporary storage for conversations
conversations = {}


# Structure and validation of incoming chat requests
class ChatRequest(BaseModel):
    message: str = Field(min_length=1)
    conversation_id: str | None = None

    @field_validator("message")
    @classmethod
    def validate_message(cls, value):
        value = value.strip()

        if not value:
            raise ValueError("Message cannot be empty.")

        return value


@app.get("/")
def home():
    return {"message": "Welcome to Sarthi!"}


@app.get("/health")
def health():
    return {"status": "healthy", "project": "Sarthi"}


@app.post("/chat")
def chat(request: ChatRequest):

    # Create a new conversation if the ID is missing or unknown
    if (
        request.conversation_id is None
        or request.conversation_id not in conversations
    ):
        conversation_id = str(uuid4())
        conversations[conversation_id] = []
    else:
        conversation_id = request.conversation_id

    # Temporary placeholder reply
    reply = "Hello! I'm Sarthi. How can I help you?"

    # Save the conversation
    conversations[conversation_id].append({
        "user": request.message,
        "assistant": reply
    })

    # Return the response
    return {
        "reply": reply,
        "conversation_id": conversation_id
    }
