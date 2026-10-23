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


## Completed hardening and S3 configuration

### Role-based access control
- `USER` is assigned during public registration; clients cannot submit a role.
- `/api/v1/admin/**` requires `ROLE_ADMIN`; `/api/v1/admin/health` is a small protected example endpoint.
- To promote a trusted account, update the database using an administrator-controlled process, for example: `UPDATE users SET role = 'ADMIN' WHERE email = 'admin@example.com';` Do not expose this SQL as a public API.
- Verify that a normal user's JWT receives `403 Forbidden` at `/api/v1/admin/health`, and an ADMIN user's JWT receives `200 OK`.

### Actual PDF validation
- Upload validates non-empty file, declared `application/pdf` content type, maximum 10 MB, and attempts to parse the actual bytes using PDFBox before storage. A renamed text file should be rejected.

### Source-page identification
- The Q&A prompt requests an explicit `Source pages: [1, 2]` line. The service only returns page numbers that exist in the extracted content; it no longer guesses based on loose word matching. LLM citations are still model-generated and should be treated as references, not a formal guarantee of factual correctness. If the model omits citations, the API returns `Source page not identified`.

### AWS S3 storage (optional)
Local storage remains the default. To use S3, create a bucket and provide AWS credentials using the AWS SDK default credential chain (for example, an AWS profile locally or an IAM role in AWS). Then set these environment variables before starting the app:

```properties
STORAGE_PROVIDER=s3
AWS_REGION=ap-south-1
AWS_S3_BUCKET=your-existing-bucket-name
```

The runtime identity needs permission to `s3:PutObject` and `s3:GetObject` for the bucket/prefix used by LifeOS. Do not hard-code AWS access keys in source code. Existing `storage_key` values are backend storage keys; keep the same storage provider for existing documents unless you migrate their objects.

### Smoke-test checklist
1. Register a user and log in to obtain a JWT.
2. Call `GET /api/v1/admin/health` with a USER token (expect 403).
3. Promote a test account to ADMIN in a local development database, log in again, and call the endpoint (expect 200).
4. Upload a real PDF under 10 MB (expect success), then try a `.txt` file renamed to `.pdf` with `Content-Type: application/pdf` (expect rejection).
5. Ask a question whose answer appears on a known page; check the returned `source` field against the PDF. Also test a question with no answer in the document.
6. Test S3 only after setting the three environment variables and confirming the AWS identity has bucket permissions.

## Bootstrap frontend

The browser UI is served by Spring Boot from `src/main/resources/static/`:

- `index.html` — sign-in, registration, document workspace
- `app.css` — responsive Bootstrap-oriented styling
- `app.js` — calls the existing authenticated REST APIs

Start the Spring Boot application and open `http://localhost:8080/`. The frontend and API share the same origin, so no separate CORS configuration is needed. The UI supports registration/login, PDF upload, per-account document listing, text extraction, summaries, and document questions. AI actions require the configured Ollama model to be running and able to fit in available memory.

### Local environment variables

Before deploying, set strong, unique values for `JWT_SECRET`, `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD`. Do not commit `.env` files, credentials, uploaded PDFs, or production secrets. Local file storage is the default; files saved to an ephemeral hosting filesystem may be lost after redeploy/restart, so configure persistent storage or a cloud object store before relying on production uploads.
