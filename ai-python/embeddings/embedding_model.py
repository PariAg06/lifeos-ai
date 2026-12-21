"""all-MiniLM-L6-v2 on ONNX Runtime (no PyTorch), wrapped for LangChain."""
from functools import lru_cache

from chromadb.utils.embedding_functions import ONNXMiniLM_L6_V2
from langchain_core.embeddings import Embeddings

# Small batches keep peak memory low on a 512 MB instance.
BATCH_SIZE = 8


class MiniLMEmbeddings(Embeddings):
    def __init__(self):
        self._model = ONNXMiniLM_L6_V2(preferred_providers=["CPUExecutionProvider"])

    def embed_documents(self, texts):
        vectors = []
        for start in range(0, len(texts), BATCH_SIZE):
            batch = self._model(texts[start:start + BATCH_SIZE])
            vectors.extend(vector.tolist() for vector in batch)
        return vectors

    def embed_query(self, text):
        return self.embed_documents([text])[0]


@lru_cache(maxsize=1)
def get_embeddings():
    return MiniLMEmbeddings()
