# Java & Spring Boot Learning Platform

Practice Java and Spring Boot interview questions through short drills. The pilot covers Spring transaction self-invocation and duplicate keys in `Collectors.toMap`. Guided practice includes a cheat card and warm-up. Interview mode starts at the drill and tracks time. Both modes finish with a written explanation and a self-check rubric. The review queue and printable skim sheet use the learner’s saved progress and notes.

## Run with Docker Compose

From the project root, start the React frontend, Spring Boot API and PostgreSQL together.

```sh
LEARNING_INVITE_CODE='replace-with-your-invite' docker compose up --build -d
```

Open http://localhost:8080 and use the invite code to create an account. Set `APP_PORT` or `DB_PORT` if the default host ports (8080 and 5432) are in use. For repeat launches, put `LEARNING_INVITE_CODE` in a local `.env` file and run `docker compose up -d`.

Compose builds the frontend into the Spring Boot image and waits for PostgreSQL before starting the app. Use `docker compose logs -f app` to follow startup. `docker compose down` stops the stack and keeps PostgreSQL data in the `learning-db` volume. Java grading is optional and uses the host-run setup below.

## Run for development

You need a JDK (21+), Maven, Node.js 22.12+ and a local PostgreSQL instance. Docker can start PostgreSQL and is required for running Java submissions.

```sh
docker compose up -d db
npm --prefix frontend ci
npm --prefix frontend run build
mvn -f backend/pom.xml clean package
LEARNING_INVITE_CODE='replace-with-your-invite' java -jar backend/target/learning-platform-0.1.0-SNAPSHOT.jar
```

Open http://localhost:8080 and use the invite code to create an account. The packaged Spring Boot application serves the frontend and API from the same origin. For frontend development, run `npm --prefix frontend run dev` while the backend is running on port 8080.

Spring Boot applies the Flyway migrations on startup. The local database defaults are `jdbc:postgresql://localhost:5432/learning`, username `learning` and password `learning`. Use `DATABASE_URL`, `DATABASE_USER` and `DATABASE_PASSWORD` for a different database. Set `SESSION_COOKIE_SECURE=true` when serving the application over HTTPS. Omitting the invite code disables registration.

## Enable Java grading

Build the worker image on the host that runs Spring Boot, with a Docker CLI and daemon accessible to the backend process.

```sh
docker build -t learnjava-runner:local runner
APP_RUNNER_ENABLED=true LEARNING_INVITE_CODE='replace-with-your-invite' \
  java -jar backend/target/learning-platform-0.1.0-SNAPSHOT.jar
```

The worker handles guided, blank-slate and curveball submissions. The curveball adds a first-seen key order requirement. With grading disabled, the Spring drill, review queue and skim sheet still work.

## Project layout

- `backend/` contains Spring Security, the content registry, attempt grading, and PostgreSQL persistence.
- `backend/src/main/resources/topics/` contains the versioned lesson and rubric JSON files.
- `frontend/` contains the React and TypeScript interface. CodeMirror loads when a Java exercise needs it.
- `runner/` contains the JDK/JUnit worker and trusted Java grading fixtures.

## Interface design

The [design guide](docs/design.md) documents Breakpoint’s visual tokens, screen patterns, accessibility requirements, and UI verification steps.
