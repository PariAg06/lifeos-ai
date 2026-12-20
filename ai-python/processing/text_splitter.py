"""Splits page documents into overlapping semantic-sized text windows."""
from langchain_text_splitters import RecursiveCharacterTextSplitter
from config import CHUNK_OVERLAP, CHUNK_SIZE


def split_documents(page_documents):
    splitter = RecursiveCharacterTextSplitter(
        chunk_size=CHUNK_SIZE,
        chunk_overlap=CHUNK_OVERLAP,
        separators=["\n\n", "\n", ". ", " ", ""],
        add_start_index=True,
    )
    chunks = splitter.split_documents(page_documents)
    if not chunks:
        raise ValueError("No text chunks could be created from this PDF")
    return chunks
