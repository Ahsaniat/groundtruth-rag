"""A dependency-free, OpenAI-compatible embedding service.

It hashes word unigrams and bigrams into a fixed-width vector and L2-normalises it.
This is a deterministic lexical embedder, not a neural model: it keeps the demo free,
offline and reproducible. Point EMBEDDING_BASE_URL at any OpenAI-compatible endpoint
(and set EMBEDDING_MODEL / EMBEDDING_API_KEY) to use real embeddings instead.
"""
import hashlib
import json
import math
import os
import re
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

DIM = int(os.getenv("EMBEDDING_DIM", "384"))
MODEL = os.getenv("EMBEDDING_MODEL", f"local-hash-{DIM}")
PORT = int(os.getenv("PORT", "8080"))

STOPWORDS = set("""
a an and are as at be been but by can could did do does for from had has have how i if in
into is it its may might must my no not of on or our should so than that the their then
there these they this those to too under up us was we were what when where which while
who why will with would you your
""".split())
TOKEN = re.compile(r"[a-z0-9]+")


def tokens(text):
    return [t for t in TOKEN.findall(text.lower()) if len(t) >= 2 and t not in STOPWORDS]


def _add(vector, feature, weight):
    digest = hashlib.sha256(feature.encode("utf-8")).digest()
    h = int.from_bytes(digest[:8], "big")
    index = h % DIM
    sign = 1.0 if ((h // DIM) % 2 == 0) else -1.0
    vector[index] += sign * weight


def embed(text):
    vector = [0.0] * DIM
    words = tokens(text)
    for i, word in enumerate(words):
        _add(vector, word, 1.0)
        if i + 1 < len(words):
            _add(vector, word + "_" + words[i + 1], 0.5)
    norm = math.sqrt(sum(x * x for x in vector))
    if norm < 1e-9:
        vector[0] = 1.0
    else:
        vector = [x / norm for x in vector]
    return [round(x, 6) for x in vector]


class Handler(BaseHTTPRequestHandler):
    # HTTP/1.1 keeps connections alive; every response sets Content-Length, so this is safe.
    protocol_version = "HTTP/1.1"
    server_version = "GroundTruthEmbeddings/0.1"

    def _send(self, status, payload):
        body = json.dumps(payload).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if self.path in ("/health", "/healthz"):
            self._send(200, {"status": "ok", "model": MODEL, "dimension": DIM})
        elif self.path in ("/v1/models", "/models"):
            self._send(200, {"object": "list", "data": [{"id": MODEL, "object": "model"}]})
        else:
            self._send(404, {"error": "not found"})

    def do_POST(self):
        if self.path not in ("/v1/embeddings", "/embeddings"):
            self._send(404, {"error": "not found"})
            return
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if length <= 0 or length > 2_000_000:
                self._send(400, {"error": "invalid body size"})
                return
            payload = json.loads(self.rfile.read(length))
            raw = payload.get("input")
            texts = [raw] if isinstance(raw, str) else raw
            if not isinstance(texts, list) or not texts or not all(isinstance(t, str) for t in texts):
                self._send(400, {"error": "input must be a string or a non-empty list of strings"})
                return
            if len(texts) > 512:
                self._send(400, {"error": "at most 512 inputs per request"})
                return
            data = [
                {"object": "embedding", "index": i, "embedding": embed(text)}
                for i, text in enumerate(texts)
            ]
            prompt_tokens = sum(len(tokens(t)) for t in texts)
            self._send(200, {
                "object": "list",
                "model": payload.get("model") or MODEL,
                "data": data,
                "usage": {"prompt_tokens": prompt_tokens, "total_tokens": prompt_tokens},
            })
        except (ValueError, TypeError) as exc:
            self._send(400, {"error": str(exc)})
        except Exception as exc:  # keep serving; one bad request must not kill the process
            print(f"embedding error: {exc}", file=sys.stderr)
            self._send(500, {"error": "internal error"})

    def log_message(self, fmt, *args):
        print(f"{self.address_string()} {fmt % args}", file=sys.stderr)


if __name__ == "__main__":
    print(f"embedding service listening on :{PORT} model={MODEL} dim={DIM}", file=sys.stderr)
    ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()
