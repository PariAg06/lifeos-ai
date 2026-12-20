"""Map-reduce summarization over document chunks stored in Chroma."""
from langchain_core.output_parsers import StrOutputParser
from langchain_core.prompts import ChatPromptTemplate
from llm.chat_model import get_chat_model
from vectorstore.chroma_store import get_vector_store

MAP_PROMPT = ChatPromptTemplate.from_messages([
    ("system", "Summarize only facts in this document section. Keep dates, amounts, names, conditions and exclusions. Do not infer."),
    ("human", "Section text:\\n{section_text}"),
])
REDUCE_PROMPT = ChatPromptTemplate.from_messages([
    ("system", "Create a concise, faithful document summary and 5-10 key points. Do not add facts. Return valid JSON with keys summary and keyPoints. keyPoints must be an array of strings."),
    ("human", "Section summaries:\\n{section_summaries}"),
])


def summarize_document(document_id: str):
    store = get_vector_store()
    records = store.get(
        where={
            "$and": [
                {"document_id": document_id},
                {"record_type": "chunk"},
            ]
        },
        include=["documents", "metadatas"],
    )
    texts = records.get("documents") or []
    metadatas = records.get("metadatas") or []
    if not texts:
        raise ValueError("Document is not indexed. Call the extract endpoint first.")

    ordered_sections = sorted(
        zip(texts, metadatas),
        key=lambda item: (int(item[1].get("page", 0)), int(item[1].get("start_index", 0))),
    )

    model = get_chat_model()
    map_chain = MAP_PROMPT | model | StrOutputParser()
    reduce_chain = REDUCE_PROMPT | model | StrOutputParser()

    partial_summaries = []
    for text, metadata in ordered_sections:
        page_number = metadata.get("page", "unknown")
        section_summary = map_chain.invoke({"section_text": text})
        partial_summaries.append(f"Page {page_number}: {section_summary}")

    return reduce_chain.invoke({"section_summaries": "\\n\\n".join(partial_summaries)})
