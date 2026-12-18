# AGENTS.md

- Tech stack: Java 17, Spring Boot 3, React + Vite, MySQL (`deskhub_db`).
- Naming: use English for all code identifiers, endpoints, database tables/columns, and error messages.
- Error format: return `{"error":"..."}` with HTTP status `400` (validation/bad input), `404` (not found), or `409` (business/state/capacity conflict).
- System date (`TODAY`): read from `DESKHUB_TODAY` (`deskhub.today`, default `2026-12-15`); never call `LocalDate.now()`.
- No hardcoding: never hardcode booking IDs, dates, or money amounts in business logic.
- Money: store and compute all VND amounts as integer (`int` / `INT`), never floating-point.
- Scope per step: modify only files directly related to the current step.
- Verification: after each step, verify backend with `./gradlew bootRun` + `curl` and frontend with `npm run build`.
- Git hygiene: never commit `.env`, `build/`, `.gradle/`, or `node_modules/`.
