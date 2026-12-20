"""Creates the hosted chat model used for answer generation."""
from functools import lru_cache
from langchain_groq import ChatGroq
from config import GROQ_API_KEY, GROQ_MODEL


@lru_cache(maxsize=1)
def get_chat_model():
    if not GROQ_API_KEY:
        raise RuntimeError(
            "GROQ_API_KEY is missing. Create a Groq API key and set it in ai-python/.env."
        )
    return ChatGroq(
        model=GROQ_MODEL,
        temperature=0.1,
        max_tokens=1800,
        api_key=GROQ_API_KEY,
    )
