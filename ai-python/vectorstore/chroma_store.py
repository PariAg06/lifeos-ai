"""Persistent Chroma store for page text and retrieval chunks."""
from functools import lru_cache

from langchain_chroma import Chroma
from embeddings.embedding_model import get_embeddings
from config import CHROMA_DIR

COLLECTION_NAME = "lifeos_document_content"


@lru_cache(maxsize=1)
def get_vector_store():
    return Chroma(
        collection_name=COLLECTION_NAME,
        embedding_function=get_embeddings(),
        persist_directory=str(CHROMA_DIR),
        collection_metadata={"hnsw:space": "cosine"},
    )


def replace_document_content(document_id: str, pages, chunks):
    """Replace all Chroma records for a document, keeping pages and chunks distinct."""
    store = get_vector_store()
    store.delete(where={"document_id": document_id})

    page_ids = []
    for page in pages:
        page_number = int(page.metadata.get("page", 1))
        page.metadata["document_id"] = document_id
        page.metadata["record_type"] = "page"
        page_ids.append(f"{document_id}:page:{page_number}")

    if pages:
        store.add_documents(pages, ids=page_ids)

    chunk_ids = []
    for index, chunk in enumerate(chunks):
        page_number = int(chunk.metadata.get("page", 1))
        start_index = int(chunk.metadata.get("start_index", index))
        chunk.metadata["document_id"] = document_id
        chunk.metadata["record_type"] = "chunk"
        chunk_ids.append(f"{document_id}:chunk:{page_number}:{start_index}:{index}")

    if chunks:
        store.add_documents(chunks, ids=chunk_ids)


def get_document_pages(document_id: str):
    """Return full original page text in page order for the text viewer."""
    records = get_vector_store().get(
        where={
            "$and": [
                {"document_id": document_id},
                {"record_type": "page"},
            ]
        },
        include=["documents", "metadatas"],
    )

    documents = records.get("documents") or []
    metadatas = records.get("metadatas") or []
    pages = [
        {
            "pageNumber": int(metadata.get("page", 0)),
            "content": content or "",
        }
        for content, metadata in zip(documents, metadatas)
    ]
    return sorted(pages, key=lambda page: page["pageNumber"])


def delete_document(document_id: str):
    get_vector_store().delete(where={"document_id": document_id})
