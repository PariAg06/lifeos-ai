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

    def _read_request_body(self):
        transfer_encoding = self.headers.get("Transfer-Encoding", "").lower()

        if "chunked" in transfer_encoding:
            chunks = []
            total = 0
            while True:
                line = self.rfile.readline()
                if not line:
                    raise ValueError("Incomplete chunked request")
                try:
                    chunk_size = int(line.split(b";", 1)[0].strip(), 16)
                except ValueError as exc:
                    raise ValueError("Invalid chunk size") from exc

                if chunk_size == 0:
                    # Consume optional trailer headers and their final blank line.
                    while True:
                        trailer = self.rfile.readline()
                        if not trailer or trailer in (b"\\r\\n", b"\\n"):
                            break
                    break

                total += chunk_size
                if total > MAX_REQUEST_BYTES:
                    raise OverflowError("Request body exceeds configured limit")

                chunk = self.rfile.read(chunk_size)
                if len(chunk) != chunk_size:
                    raise ValueError("Incomplete chunked request body")
                chunks.append(chunk)

                if self.rfile.read(2) != b"\\r\\n":
                    raise ValueError("Invalid chunk framing")

            if total == 0:
                raise ValueError("Request body is empty")
            return b"".join(chunks)

        content_length = self.headers.get("Content-Length")
        if content_length is None:
            raise ValueError("Missing Content-Length")
        try:
            length = int(content_length)
        except ValueError as exc:
            raise ValueError("Invalid Content-Length") from exc

        if length <= 0:
            raise ValueError("Request body is empty")
        if length > MAX_REQUEST_BYTES:
            raise OverflowError("Request body exceeds configured limit")

        body = self.rfile.read(length)
        if len(body) != length:
            raise ValueError("Incomplete request body")
        return body

    def do_POST(self):
        try:
            self.log_message(
                "POST %s content_length=%s transfer_encoding=%s",
                self.path,
                self.headers.get("Content-Length", "<missing>"),
                self.headers.get("Transfer-Encoding", "<none>"),
            )
            body = self._read_request_body()
            payload = json.loads(body.decode("utf-8"))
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
                result = get_document_pages(require_text(payload, "document_id"))
            elif route == "/summarize":
                raw = summarize_document(require_text(payload, "document_id"))
                cleaned = raw.strip().removeprefix("```json").removeprefix("```").removesuffix("```").strip()
                try:
                    result = json_module.loads(cleaned)
                except json_module.JSONDecodeError:
                    result = {"summary": raw.strip(), "keyPoints": []}
            else:
                self._send_json(404, {"error": "Route not found"})
                return

            self._send_json(200, result)
        except OverflowError as exc:
            self._send_json(413, {"error": str(exc)})
        except (ValueError, json.JSONDecodeError) as exc:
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
