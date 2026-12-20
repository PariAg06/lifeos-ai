# LifeOS AI — RAG implementation and interview notes

## Target architecture

```text
Client
  | JWT
  v
Spring Boot (Java)
  |-- Authentication / authorization
  |-- Document metadata + original PDF file storage
  |-- Calls Python only after checking document ownership
  v HTTP JSON (localhost:8001)
Python standard-library HTTP server
  |-- PyPDFLoader (LangChain document loader)
  |-- RecursiveCharacterTextSplitter
  |-- HuggingFaceEmbeddings (local model)
  |-- Chroma persistent vector store
  |-- document-scoped similarity retriever (top-k=5)
  |-- prompt augmentation + LangChain retrieval chain
  |-- Groq ChatGroq LLM for answer generation
  v
Answer + source page numbers
```

FastAPI is not required. The Python service uses `http.server` from the standard library. LangChain is responsible for document loading and all RAG operations. This keeps the Java backend focused on application concerns.

## What to change in the existing project

1. Keep the existing Spring Boot authentication, JWT, users, PostgreSQL document metadata and `StorageService`.
2. Add the `ai-python/` folder from this project. It is a separate Python application inside the same repository.
3. Configure `ai.python.base-url=http://localhost:8001` in Spring `application.properties` (already done).
4. Replace the old Ollama AI provider and prompt-building logic. `AIQuestionService` and `AISummaryService` now call `PythonRagClient`.
5. `DocumentService.extractText` now reads the stored PDF bytes and sends them to Python. It no longer calls PDFBox. The Python `PyPDFLoader` is the only PDF document loader in the new flow.
6. Start Python (`python main.py`) before calling the existing `/extract`, `/ask`, or `/summarize` endpoints.
7. The legacy `DocumentContent` JPA entity, repository and PDFBox extraction service have been removed. The existing `/text` endpoint now returns original page text from Chroma through the Python `/pages` route, preserving the frontend pageNumber/content response shape.
8. Do not commit `.env`, API keys, or the Chroma `data/` directory.

## Why these choices?

| RAG part | Selected component | Reason | Interview answer |
|---|---|---|---|
| Loader | LangChain `PyPDFLoader` | Reads PDF text and keeps page metadata on each Document | “I use a LangChain loader so the ingestion pipeline returns standard LangChain Documents with page metadata, which can flow into splitters and vector stores.” |
| Splitter | `RecursiveCharacterTextSplitter`, 1000 chars / 150 overlap | Tries paragraph/newline/sentence boundaries and keeps small overlap to reduce boundary loss | “The LLM should receive focused passages, not an entire PDF. Overlap preserves context when a fact spans a chunk boundary. I would tune size using retrieval evaluation.” |
| Embeddings | `sentence-transformers/all-MiniLM-L6-v2` via `HuggingFaceEmbeddings` | Open model downloaded and run locally; no per-request embedding API charge | “An embedding maps each chunk and query into a dense vector space. Similar meanings become close even when exact words differ. This model is lightweight and practical for a local prototype.” |
| Vector store | Chroma persistent local store | Easy local persistence, metadata filters, LangChain integration | “Chroma stores vectors with original page text and chunk text, each tagged with document and record-type metadata. Persistence means I do not recompute embeddings every restart.” |
| Retriever | Similarity search, k=5, `document_id` + `record_type=chunk` filter | Finds the five most similar chunks only from the requested user's document | “The retriever performs semantic search and filters by document ID. The Java layer also checks ownership before every AI call; vector filtering is not a substitute for authorization.” |
| Augmentation | `ChatPromptTemplate` + retrieved context | Adds relevant evidence to the question prompt | “RAG augments the user's question with retrieved passages. The system prompt requires the model to answer only from that evidence and admit when evidence is missing.” |
| Generation | Groq `ChatGroq`, default `openai/gpt-oss-20b` | Hosted inference avoids local Ollama hardware/runtime issues; model ID is configurable | “The LLM performs synthesis, not retrieval. Groq hosts an open-weight model and provides a limited free/developer tier; it is rate-limited, so I do not claim unlimited free production usage.” |
| Summary | Map-reduce | Each chunk is summarized first, then partial summaries are combined | “Stuffing every page into one prompt can exceed context limits. Map-reduce processes sections and combines their summaries.” |

## Model and cost explanation

- **Generation model:** `openai/gpt-oss-20b` served by Groq, selected as the default configurable model because Groq currently lists it in its model catalog and documents free-plan rate limits. Verify the model is enabled in your own Groq account before demo day; quotas/model availability can change. Create a key at https://console.groq.com/keys.
- **Embeddings:** `sentence-transformers/all-MiniLM-L6-v2` is open and runs locally through Sentence Transformers. First run downloads weights; later embedding calls do not require a hosted embedding API. CPU inference can be slower on large PDFs.
- “Free” means no charge within provider free limits and no paid embedding API, not unlimited usage or guaranteed availability.

## Explain the full RAG flow in an interview

1. **Ingestion:** User uploads PDF. Spring Boot authenticates the user, checks ownership and stores the original file. When `/extract` is called, Java sends the stored bytes and document ID to Python.
2. **Loading:** `PyPDFLoader` converts PDF pages into LangChain `Document` objects. Page metadata is retained.
3. **Splitting:** The recursive splitter creates overlapping chunks and copies metadata such as page number into each chunk.
4. **Embedding:** Hugging Face Sentence Transformers converts each chunk into a numeric vector. The same embedding model is used for query vectors.
5. **Indexing:** Chroma stores vector + text + metadata, including `document_id` and `page`.
6. **Retrieval:** At question time, the retriever embeds the question and performs cosine similarity search for the top five chunks, filtered to the requested document.
7. **Augmentation:** LangChain places retrieved chunk text into `{context}` in the prompt along with the user's question.
8. **Generation:** The hosted LLM generates an answer constrained to retrieved context. The API returns the answer and source page numbers.

## Important engineering caveats

- This implementation is a clean learning/prototype baseline, not production-hardened. The Python bridge is intentionally localhost-only and has no independent authentication. Do not expose port 8001 to the internet. For production, use service authentication, network isolation, request limits, timeouts, retries and background jobs.
- Current `DocumentContent` rows are legacy. New indexing lives in Chroma. The old `/text` endpoint only returns legacy rows and will not show newly indexed chunks. A follow-up change can add a Python `/chunks` endpoint if the UI needs chunk inspection.
- Chroma metadata filter isolates each document; Spring's ownership check remains the real authorization boundary.
- Text PDFs only. OCR for scanned PDFs is a separate extension (for example Tesseract or a managed OCR service).
- Map-reduce summarization currently summarizes all stored chunks; very large documents may need batching and retry/async processing.
- Evaluate with a small set of representative questions: retrieval precision, answer faithfulness, citation correctness, and “not in document” behavior. Tune chunk size, overlap and k from measured results rather than guessing.

## Run checklist (Windows)

### Python terminal

```powershell
cd E:\path	o\lifeos-aii-python
py -3.12 -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
Copy-Item .env.example .env
# Edit .env and set GROQ_API_KEY
python main.py
```

### Java terminal

```powershell
cd E:\path	o\lifeos-ai
# Confirm application.properties points to http://localhost:8001
.\mvnw.cmd spring-boot:run
```

### Existing endpoint sequence

1. Register/login and obtain JWT.
2. Upload PDF: `POST /api/v1/documents` (multipart field `file`).
3. Index PDF: `POST /api/v1/documents/{documentId}/extract` (Bearer JWT).
4. Ask: `POST /api/v1/documents/{documentId}/ask`, JSON `{"question":"What is this document about?"}`.
5. Summarize: `POST /api/v1/documents/{documentId}/summarize`.

The upload endpoint does not automatically index the PDF; call `/extract` after upload as before.
