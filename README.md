# LifeOS AI 🤖

**LifeOS AI** is an AI-powered document assistant built with **Java, Spring Boot, Spring Security, JWT, PostgreSQL, JPA/Hibernate, Apache PDFBox, and an LLM API**.

The current version focuses on a complete end-to-end workflow:

```text
User
 ↓
Authentication
 ↓
Upload PDF
 ↓
Store Document
 ↓
Extract Text
 ↓
Generate AI Summary
 ↓
Ask Questions About Document
 ↓
Get AI Answer
```

The project is currently implemented as a **modular Spring Boot application**, with authentication, document processing, and AI functionality organized into separate modules.

---

## 🎯 Current Project Goal

The goal of the current version is to build a secure backend that allows users to upload documents and use AI to understand and interact with their contents.

The current implementation provides:

* Secure user authentication
* JWT-based authorization
* User-specific document management
* PDF upload and storage
* PDF text extraction
* AI-generated document summaries
* Document-based question answering

---

# ✨ Features

## 🔐 Authentication

* User registration
* User login
* JWT authentication
* BCrypt password hashing
* Role-based access control
* Protected endpoints
* Authenticated user information

### Authentication Flow

```text
Register
   ↓
Login
   ↓
Verify Password
   ↓
Generate JWT
   ↓
Client sends JWT
   ↓
Spring Security validates JWT
   ↓
Access protected APIs
```

---

## 📄 Document Upload

Authenticated users can upload PDF documents.

The document upload process handles:

* Multipart file upload
* File validation
* File metadata
* File storage
* Database persistence
* User-document ownership

### Upload Flow

```text
Authenticated User
        ↓
   Upload PDF
        ↓
   Validate File
        ↓
   Store File
        ↓
   Save Metadata
        ↓
   Return Document ID
```

The project roadmap defines the document metadata around fields such as user ID, file name, file type, file size, storage key, status, and creation time.

---

# 📑 PDF Text Extraction

The application uses **Apache PDFBox** to extract text from uploaded PDF documents.

### Processing Flow

```text
PDF
 ↓
PDFBox
 ↓
Extract Text
 ↓
Process Page Content
 ↓
Store Extracted Content
```

The extracted content is stored so that it can later be used by the AI functionality.

The current project roadmap specifically separates PDF extraction from the AI layer: PDF → text → database.

---

# 🤖 AI Document Summary

The application can generate an AI-powered summary from the extracted document text.

### Flow

```text
Uploaded PDF
     ↓
Extracted Text
     ↓
AI Service
     ↓
LLM
     ↓
Structured Summary
```

The summary can contain information such as:

* Key points
* Important dates
* Coverage
* Premium
* Exclusions
* Renewal information

For example, an uploaded insurance policy can be analyzed by the AI instead of treating the application as a generic chatbot.

This document-grounded summary approach is part of the current project milestone.

---

# 💬 Document Q&A

Users can ask questions about their uploaded documents.

Example:

```text
Question:
"What is the expiry date?"
```

The application uses the extracted document content as context for the AI.

### Current Q&A Flow

```text
User Question
      ↓
Retrieve Document Text
      ↓
Provide Document Context
      ↓
LLM
      ↓
Answer
      ↓
Source Page
```

Example:

```json
{
  "question": "When does this insurance policy expire?"
}
```

Example response:

```json
{
  "answer": "The policy expires on 11/01/2027.",
  "source": "Page 4"
}
```

This is the **current pre-RAG implementation**. The project's future roadmap plans to replace this approach with chunking, embeddings, vector search, retrieval, and an LLM.

---

# 🏗️ Architecture

The current project uses a **modular monolithic Spring Boot architecture**.

```text
                    ┌─────────────────┐
                    │      Client     │
                    │   Postman/UI    │
                    └────────┬────────┘
                             │
                             ▼
                    ┌─────────────────┐
                    │   Spring Boot   │
                    │    REST API     │
                    └────────┬────────┘
                             │
          ┌──────────────────┼──────────────────┐
          │                  │                  │
          ▼                  ▼                  ▼
     ┌──────────┐      ┌───────────┐      ┌──────────┐
     │   Auth   │      │ Document  │      │    AI    │
     │  Module  │      │  Module   │      │  Module  │
     └────┬─────┘      └─────┬─────┘      └────┬─────┘
          │                   │                 │
          ▼                   ▼                 ▼
     Spring Security      PDFBox             LLM API
          │                   │
          │                   ▼
          │              Extracted Text
          │                   │
          └───────────────────┼───────────────┐
                              ▼               │
                       ┌──────────────┐       │
                       │  PostgreSQL  │◄──────┘
                       └──────────────┘
```

The project roadmap intentionally recommends starting with a modular Spring Boot application rather than immediately creating multiple microservices.

---

# 🛠️ Tech Stack

| Technology          | Purpose                        |
| ------------------- | ------------------------------ |
| **Java 21**         | Backend development            |
| **Spring Boot**     | Application framework          |
| **Spring Security** | Authentication & authorization |
| **JWT**             | Stateless authentication       |
| **BCrypt**          | Password hashing               |
| **Spring Data JPA** | Database persistence           |
| **Hibernate**       | ORM                            |
| **PostgreSQL**      | Relational database            |
| **Apache PDFBox**   | PDF text extraction            |
| **LLM API**         | AI summary & document Q&A      |
| **Maven**           | Build & dependency management  |
| **Git**             | Version control                |
| **Docker**          | Development environment        |

The project roadmap specifies Java 21, Spring Boot, Spring Security, PostgreSQL, Redis, Maven/Gradle, Docker, and Git as the intended technology foundation.

---

# 📁 Project Structure

```text
lifeos-ai/
│
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── ...
│   │   │
│   │   └── resources/
│   │       └──
```


---

## Updated Python + LangChain RAG implementation

The AI pipeline has been moved to the `ai-python/` service. Read **[RAG-IMPLEMENTATION-GUIDE.md](RAG-IMPLEMENTATION-GUIDE.md)** for architecture, setup, endpoint flow, model selection and interview explanations. The Python service uses LangChain `PyPDFLoader`, recursive splitting, Hugging Face embeddings, Chroma, a document-scoped retriever, prompt augmentation and Groq-hosted generation.


---

## Updated Python + LangChain RAG implementation

The AI pipeline has been moved to the `ai-python/` service. Read **[RAG-IMPLEMENTATION-GUIDE.md](RAG-IMPLEMENTATION-GUIDE.md)** for architecture, setup, endpoint flow, model selection and interview explanations. The Python service uses LangChain `PyPDFLoader`, recursive splitting, Hugging Face embeddings, Chroma, a document-scoped retriever, prompt augmentation and Groq-hosted generation.


## Single-service Render deployment

The root `Dockerfile` builds and runs the frontend (served by Spring Boot), Spring Boot API, and private Python RAG API in one container. See [DEPLOY-RENDER.md](DEPLOY-RENDER.md) for Render Blueprint setup, required environment variables, and persistent storage configuration.
