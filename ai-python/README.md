# LifeOS AI — Python + LangChain RAG service

This folder is the AI subsystem. Spring Boot remains the public backend and owns authentication, authorization, document metadata and file storage. Python owns PDF loading and every RAG step.

## Components

- Loader: LangChain `PyPDFLoader` (`documents/pdf_loader.py`)
- Splitter: `RecursiveCharacterTextSplitter` (`processing/text_splitter.py`)
- Embeddings: local Hugging Face `sentence-transformers/all-MiniLM-L6-v2` (`embeddings/embedding_model.py`)
- Vector store: persistent Chroma (`vectorstore/chroma_store.py`)
- Retriever: document-filtered similarity retriever, top 5 (`retrieval/retriever.py`)
- Augmentation: `ChatPromptTemplate` inserts retrieved chunks into the prompt (`chains/qa_chain.py`)
- Generation: Groq-hosted open-weight `openai/gpt-oss-20b` via `ChatGroq` (`llm/chat_model.py`)
- Summary: map-reduce summarization (`chains/summary_chain.py`)

## Run on Windows PowerShell

1. Install Python 3.11 or 3.12.
2. Open a terminal in this `ai-python` directory.
3. Create and activate a virtual environment:

```powershell
py -3.12 -m venv .venv
.\.venv\Scripts\Activate.ps1
python -m pip install --upgrade pip
pip install -r requirements.txt
```

4. Copy `.env.example` to `.env`, create a Groq API key at https://console.groq.com/keys, and set `GROQ_API_KEY` in `.env`.
5. Load `.env` before startup. The server loads it automatically when `python-dotenv` is installed; run:

```powershell
python -c "from dotenv import load_dotenv; load_dotenv()"
python main.py
```

For automatic `.env` loading, add `from dotenv import load_dotenv; load_dotenv()` at the top of `config.py` before reading environment variables (recommended). The first embedding-model run downloads model files from Hugging Face and can take time. Embedding runs locally after download; no embedding API key is needed.

The service listens on `http://127.0.0.1:8001`. Check `http://127.0.0.1:8001/health`.

## Connect Spring Boot

Set `ai.python.base-url=http://localhost:8001` in Spring `application.properties` (already configured). Start Python first, then start Spring Boot. Existing endpoints remain:

- `POST /api/v1/documents` — upload PDF
- `POST /api/v1/documents/{documentId}/extract` — Python LangChain loads, splits, embeds and indexes PDF
- `POST /api/v1/documents/{documentId}/ask` — RAG Q&A
- `POST /api/v1/documents/{documentId}/summarize` — map-reduce summary

The `/extract` endpoint sends the stored PDF bytes to Python as Base64 JSON. Spring Boot checks document ownership before sending it. The Python service should remain bound to localhost and must not be exposed publicly without authentication/network controls.

## Test the Python service directly

Use PowerShell/Postman to POST JSON to `/ingest`, `/pages`, `/ask`, or `/summarize`. `/ingest` expects `document_id`, `file_name`, and `file_base64`; `/pages` expects `document_id` and returns `{pageNumber, content}` records.

## Notes

- Groq's free/developer access has request/token limits and its available model IDs can change. If the selected model is unavailable for your account, set `GROQ_MODEL` to another model listed in your Groq console. A free tier is not an unlimited production SLA.
- Chroma persists under `ai-python/data/chroma`. Back up this directory. Re-ingesting a document replaces its existing page records and chunks for that document ID. Original page text and retrieval chunks both live in Chroma; PostgreSQL stores only application metadata and ownership.
- Scanned/image-only PDFs need OCR; PyPDFLoader extracts embedded text and will report an empty-text error for image-only documents.
- This starter uses dense semantic retrieval. For production, evaluate retrieval quality, add hybrid/BM25 retrieval or reranking, add OCR, document deletion lifecycle, API authentication between services, request timeouts, retries, and background ingestion for large files.
