# Deploy LifeOS AI as one Render service

This repository is configured to run the static frontend, Spring Boot API, and Python RAG API in **one Docker-based Render web service**.

- Public traffic enters through Spring Boot on Render's `$PORT`.
- Spring Boot serves `src/main/resources/static/` and the `/api/...` endpoints.
- Python RAG listens only on `127.0.0.1:8001`; it is not exposed publicly.
- Uploaded PDFs and Chroma data are stored under `/var/data`, mounted as a Render persistent disk.

## 1. Push this project to GitHub

Commit the contents of this project root (the folder containing `Dockerfile` and `render.yaml`) to the branch you want Render to deploy.

## 2. Create the Render service

1. In Render, choose **New → Blueprint**.
2. Connect the GitHub repository and select your branch.
3. Render detects `render.yaml` and creates one web service named `lifeos-ai`.
4. The service uses the root `Dockerfile`. Do not create separate Static Site, Python, or Spring services.

The Blueprint uses a Starter web-service plan because persistent disks are not available on Render's free web-service plan. The disk is mounted at `/var/data`.

## 3. Configure required environment variables

Set these values in the Render service's Environment page:

| Variable | Required value |
|---|---|
| `SPRING_DATASOURCE_URL` | JDBC URL for your existing PostgreSQL database, e.g. `jdbc:postgresql://HOST:5432/DBNAME` |
| `SPRING_DATASOURCE_USERNAME` | PostgreSQL username |
| `SPRING_DATASOURCE_PASSWORD` | PostgreSQL password |
| `JWT_SECRET` | A long random secret (use at least 32 random bytes) |
| `GROQ_API_KEY` | Your Groq API key |

`PORT`, `AI_PYTHON_BASE_URL`, `RAG_HOST`, `RAG_PORT`, `RAG_DATA_DIR`, and `UPLOAD_DIR` are already defined in `render.yaml`. Render supplies the public port; the app is configured to listen on it.

Do not commit real credentials or `.env` files to GitHub.

## 4. Deploy and verify

After the image builds, open:

- `https://YOUR-SERVICE.onrender.com/` — frontend
- `https://YOUR-SERVICE.onrender.com/api/v1/health` — Spring Boot health endpoint

The Python service is private to the container. Its health endpoint is available internally at `http://127.0.0.1:8001/health`.

## 5. Important persistence and operational notes

- The persistent disk keeps uploaded PDFs and Chroma's local vector database across container restarts and deployments.
- A Render persistent disk is attached to a single running instance; do not scale this service horizontally while using local Chroma storage.
- PostgreSQL remains an external managed database. This is still one application service: frontend, Java API, and Python RAG are deployed together.
- The first build downloads Python ML dependencies and the embedding model, so the initial build/startup can take several minutes.
- If the service cannot connect to PostgreSQL, check the JDBC URL, credentials, and database network access in Render logs.
- If document ingestion fails, check that `GROQ_API_KEY` is set and inspect the Python RAG log lines.
