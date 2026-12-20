"""Loads PDF pages with LangChain's PyPDFLoader (not Java/PDFBox)."""
from pathlib import Path
from langchain_community.document_loaders import PyPDFLoader


def load_pdf_pages(pdf_path: Path):
    loader = PyPDFLoader(str(pdf_path), mode="page")
    pages = loader.load()
    for page in pages:
        # PyPDFLoader uses zero-based page metadata. Present page numbers as 1-based.
        page.metadata["page"] = int(page.metadata.get("page", 0)) + 1
    if not pages or not any(page.page_content.strip() for page in pages):
        raise ValueError("The PDF contains no extractable text. It may be scanned or image-only.")
    return pages
