"""Minimal JSON HTTP bridge. Uses Python's standard library; no FastAPI required."""
import json
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse
from config import HOST, PORT, MAX_REQUEST_BYTES
from models import require_text
from services.ingestion_service import ingest_pdf
from chains.qa_chain import answer_question
from chains.summary_chain import summarize_document
from vectorstore.chroma_store import get_document_pages
import json as json_module


class RagRequestHandler(BaseHTTPRequestHandler):
    server_version = "LifeOS-RAG/1.0"

    def _send_json(self, status_code, payload):
        body = json.dumps(payload).encode("utf-8")
        self.send_response(status_code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if urlparse(self.path).path == "/health":
            self._send_json(200, {"status": "UP", "service": "lifeos-rag"})
            return
        self._send_json(404, {"error": "Route not found"})

    def do_POST(self):
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if length <= 0 or length > MAX_REQUEST_BYTES:
                self._send_json(413, {"error": "Request body is empty or too large"})
                return
            payload = json.loads(self.rfile.read(length).decode("utf-8"))
            route = urlparse(self.path).path

            if route == "/ingest":
                result = ingest_pdf(
                    require_text(payload, "document_id"),
                    require_text(payload, "file_name"),
                    require_text(payload, "file_base64"),
                )
            elif route == "/ask":
                result = answer_question(
                    require_text(payload, "document_id"),
                    require_text(payload, "question"),
                )
            elif route == "/pages":
                result = get_document_pages(
                    require_text(payload, "document_id")
                )
            elif route == "/summarize":
                raw = summarize_document(require_text(payload, "document_id"))
                # The model is instructed to return JSON; tolerate code fences around it.
                cleaned = raw.strip().removeprefix("```json").removeprefix("```").removesuffix("```").strip()
                try:
                    result = json_module.loads(cleaned)
                except json_module.JSONDecodeError:
                    result = {"summary": raw.strip(), "keyPoints": []}
            else:
                self._send_json(404, {"error": "Route not found"})
                return

            self._send_json(200, result)
        except ValueError as exc:
            self._send_json(400, {"error": str(exc)})
        except Exception as exc:
            self.log_error("RAG request failed: %s", exc)
            self._send_json(500, {"error": "RAG processing failed", "detail": str(exc)})

    def log_message(self, format, *args):
        print("[LifeOS RAG] " + format % args)


def run_server():
    server = ThreadingHTTPServer((HOST, PORT), RagRequestHandler)
    print(f"LifeOS LangChain RAG service listening on http://{HOST}:{PORT}")
    server.serve_forever()


if __name__ == "__main__":
    run_server()
