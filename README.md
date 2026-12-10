# Spring AI Assistant API

A Java and Spring Boot REST API that demonstrates AI chat and retrieval-augmented generation (RAG) with Spring AI and the Gemini Developer API. It also includes a small in-memory knowledge-document API and a sample weather endpoint.

## What this project does

- Sends chat prompts to Gemini using Spring AI's `ChatClient`.
- Accepts one system instruction followed by one or more user messages.
- Searches in-memory knowledge documents by keyword and uses matching documents as context for a chat response.
- Adds, lists, retrieves, searches, and deletes knowledge documents.
- Returns sample weather data for Pune, Mumbai, and Delhi.
- Validates API input and returns a consistent JSON error response.

## Requirements

- Java 21
- Maven 3.6.3 or later
- A Gemini Developer API key from [Google AI Studio](https://aistudio.google.com/apikey)

The application uses Spring Boot 3.5.7, Spring AI 1.1.0, and the `gemini-3.5-flash-lite` model. Gemini's free tier has usage limits and model availability can change; quota exhaustion or rate limiting can temporarily prevent chat requests.

## Configure the API key

1. Create a Gemini API key in [Google AI Studio](https://aistudio.google.com/apikey).
2. From the project root, copy the example environment file:

   ```powershell
   Copy-Item .env.example .env
   ```

3. Open `.env` and replace the example value with your key:

   ```dotenv
   GEMINI_API_KEY=PASTE_YOUR_GEMINI_API_KEY_HERE
   ```

Spring Boot imports this file when the application starts. The key stays on your computer; do not put it in a Postman request, source code, screenshots, or a public commit. `.env` is listed in `.gitignore`; `.env.example` contains only a placeholder and is safe to share. If a real key is ever published, revoke it in Google AI Studio and create another one.

## Run the application

From the project root:

```powershell
mvn clean test
mvn spring-boot:run
```

The API listens at `http://localhost:8080`. Check that it started with:

```text
GET http://localhost:8080/actuator/health
```

## Try chat in Postman

Create a `POST` request to `http://localhost:8080/api/chat`, set `Content-Type` to `application/json`, then select **Body → raw → JSON** and send:

```json
{
  "messages": [
    {
      "role": "system",
      "message": "You are a senior Java developer. Explain concepts in simple language with practical examples."
    },
    {
      "role": "user",
      "message": "What is Spring Boot?"
    }
  ]
}
```

The `messages` array must start with exactly one non-blank `system` message and contain at least one non-blank `user` message. Additional user messages are accepted in order. Other roles are not supported. The API returns the assistant's answer in the existing `reply` response field.

## API endpoints

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/api/chat` | Send system and user messages to Gemini |
| `POST` | `/api/knowledge/documents` | Add a document (`title` and `content`) |
| `GET` | `/api/knowledge/documents` | List documents |
| `GET` | `/api/knowledge/documents/{id}` | Retrieve a document |
| `DELETE` | `/api/knowledge/documents/{id}` | Delete a document |
| `GET` | `/api/knowledge/search?query=spring&limit=5` | Search documents by keyword |
| `POST` | `/api/knowledge/chat` | Ask a question using matching documents |
| `GET` | `/api/tools/weather?location=Pune` | Look up sample weather data |
| `GET` | `/actuator/health` | Check application health |

Knowledge chat accepts the existing request format:

```json
{
  "message": "What does the sample document say about Actuator?"
}
```

## Errors

Errors use the same JSON structure across the API:

```json
{
  "timestamp": "2026-12-09T08:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Request validation failed",
  "fieldErrors": {
    "messages[1].message": "message is required"
  }
}
```

Invalid input returns `400`; missing resources return `404`; unsupported methods and content types return `405` and `415`. Gemini failures return a safe error response (`502` or `503`) without returning provider error details or credentials. If the server detects a prompt-configuration error, it returns a generic `500` response rather than exposing internal exception text. Check the server logs and verify the request format, API key, model availability, and Gemini quota.

## How knowledge search works

Documents are stored in memory and loaded again with sample data each time the app starts. Search ranks documents by how many distinct query terms appear in their title and content. Matching text is added to the Gemini prompt; no matching documents means the app returns a no-context response without calling Gemini. This sample does not use embeddings or a vector database, and document changes are lost when the process stops.

## Tests

Run the unit, controller, and application-context tests with:

```powershell
mvn clean test
```

Tests use test configuration and do not call Google's API or require a real Gemini key.

## Scope and deployment notes

The weather endpoint uses fixed demonstration values, not a live forecast. This project has no authentication, persistent document storage, or distributed rate limiting; do not expose it publicly as a production service without adding the protections and operations your deployment requires.
