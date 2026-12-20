"""Creates a retriever scoped to chunks from one document."""
from config import RETRIEVER_K
from vectorstore.chroma_store import get_vector_store


def get_document_retriever(document_id: str):
    return get_vector_store().as_retriever(
        search_type="similarity",
        search_kwargs={
            "k": RETRIEVER_K,
            "filter": {
                "$and": [
                    {"document_id": document_id},
                    {"record_type": "chunk"},
                ]
            },
        },
    )
