# DSA Visualization & Experimental Learning Platform

Full-stack React + Spring Boot web app for animated, step-by-step
visualization of data structures and algorithms.

## Structure

- `frontend/src/pages/` — route-level views, including algorithm visualizers, Race Mode,
  Challenges, Playground and Experiment.
- `frontend/src/components/` — reusable layout, visualizer, form and feedback components.
- `frontend/src/engine/` — deterministic step generators, quiz question generation and
  operation-count benchmarks. Algorithm calculations stay separate from React rendering.
- `frontend/src/services/` — API clients and browser-backed local state.
- `backend/src/main/java/com/dsaviz/` — Spring REST controllers, services, DTOs, entities,
  repositories and JWT security configuration.
- `backend/src/test/` — Spring integration tests using an in-memory H2 database.
- `docs/` — API references and project documentation.

### Screenshots

Replace these placeholders with current captures before publishing a release:

> **Screenshot placeholder — Algorithm visualizer:** capture the visualizer with its
> playback controls and step explanation visible.

> **Screenshot placeholder — Race Mode:** capture at least two race lanes and the results
> summary.

> **Screenshot placeholder — Playground and Experiment:** capture a saved input preset and
> the operation-growth chart.

## Getting started

### Frontend

```bash
cd frontend
npm install
npm run dev
```

Run the frontend test suite and production build with `npm test -- --run` and
`npm run build`.

### Backend

```bash
cd backend
copy src\main\resources\application-example.properties src\main\resources\application.properties
./mvnw spring-boot:run
```

A Maven wrapper is included, so no local Maven install is needed. Set the required
environment variables in your shell or IDE run configuration. For Docker Compose, copy
`backend/.env.example` to the repository root as `.env`. See
**[docs/auth-api.md](docs/auth-api.md)** for the full walkthrough, including Brevo setup
and deployment.

### Database migrations

Production schema changes are managed by Flyway from
`backend/src/main/resources/db/migration/`. New empty databases apply the versioned SQL
migrations in order. Existing databases are baselined at version 1 so the baseline
describes their current schema without recreating the existing tables; later migrations
are then applied normally. Hibernate validates the resulting schema at startup.

To make a schema change, add a new immutable migration such as
`V3__describe_change.sql`, then `V4__describe_next_change.sql` for the next change. Never
edit a migration that has already been applied; add a new version instead. Keep Hibernate
validation enabled in production and use the H2 `create-drop` configuration for tests.

### Authentication

Email + password with one-time-code email verification and JWT sessions.
Endpoints, error format, design decisions and known gaps:
**[docs/auth-api.md](docs/auth-api.md)**.
Profile fields, avatar uploads, password changes, account deletion, and progress:
**[docs/profile-api.md](docs/profile-api.md)**.

```bash
<<<<<<< HEAD
cd backend && ./mvnw test    # H2 integration suite; no production services needed
=======
cd backend && ./mvnw test    # 26 integration tests, no external services needed
>>>>>>> ec54a96dbcee286cfb2ef9ffbcd8ee2cca08ab35
```

### Browser security

The frontend sets a Content Security Policy in `frontend/index.html`, and the backend
adds CSP, frame, referrer, permissions, content-type, and HTTPS-only HSTS headers to
responses. Theme initialization is an external same-origin script so the policy can
disallow inline JavaScript. No `innerHTML` or `dangerouslySetInnerHTML` sinks are used in
the frontend source.

The policy permits inline styles for existing visual components and HTTPS connections for
the configurable API and remote avatar images. Restrict `connect-src` to the deployed API
origin when maintaining a deployment-specific policy. JWTs remain in `localStorage`, so
preventing injection and keeping dependencies current are still important.

The CSP meta tag cannot enforce `frame-ancestors`; configure equivalent response headers
on the static frontend host, since backend headers only protect responses served by it.

## Deployment

`backend/Dockerfile` builds a stateless image that honours `PORT`, so it
runs unchanged on Render, Railway, Fly.io or a plain VM. Health check:
`GET /actuator/health`.
For local PostgreSQL + backend development, copy `backend/.env.example` to the repository
root as `.env` and run `docker compose up --build`.

## Team

| Module                             | Owner                       |
| ---------------------------------- | --------------------------- |
| Sorting & searching visualizers    |                             |
| Data structure visualizers         |                             |
| Backend (auth, progress API)       |                             |
| Cloudinary / email / deployment    |                             |
