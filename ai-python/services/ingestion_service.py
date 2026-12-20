"""Coordinates LangChain PDF loading, splitting, embeddings and Chroma indexing."""
import base64
from pathlib import Path

from documents.pdf_loader import load_pdf_pages
from processing.text_splitter import split_documents
from vectorstore.chroma_store import replace_document_content
from config import UPLOAD_DIR


def ingest_pdf(document_id: str, file_name: str, file_base64: str):
    try:
        pdf_bytes = base64.b64decode(file_base64, validate=True)
    except Exception as exc:
        raise ValueError("file_base64 is not valid Base64") from exc
    if not pdf_bytes.startswith(b"%PDF"):
        raise ValueError("Uploaded content is not a valid PDF file")

    safe_name = Path(file_name).name or "document.pdf"
    pdf_path = UPLOAD_DIR / f"{document_id}_{safe_name}"
    pdf_path.write_bytes(pdf_bytes)

    pages = load_pdf_pages(pdf_path)
    chunks = split_documents(pages)
    replace_document_content(document_id, pages, chunks)

    return {
        "documentId": document_id,
        "pageCount": len(pages),
        "chunkCount": len(chunks),
        "message": "PDF loaded, split, embedded and indexed successfully",
    }
