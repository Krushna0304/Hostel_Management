# Hostel Management Backend

Spring Boot 3 REST API for the Hostel Management System. The application targets Java 21 and uses Maven, PostgreSQL, and MongoDB.

## Requirements

- Java 21
- PostgreSQL and MongoDB
- Use the included Maven Wrapper (`mvnw` / `mvnw.cmd`)

## Run locally

Start the required databases, configure the connection and service credentials for your environment, then run from this directory:

```powershell
.\mvnw.cmd spring-boot:run
```

On macOS/Linux:

```bash
./mvnw spring-boot:run
```

The API listens on port `8080` by default. Configuration is in `src/main/resources/application.properties` with profile-specific files alongside it. Keep local secrets out of source control; `.env` is ignored by Git.

## Build and tests

```powershell
.\mvnw.cmd clean package
.\mvnw.cmd test
```

Use `./mvnw` on macOS/Linux.

## Database scripts

- `src/main/resources/db/migration/` contains migrations packaged with the application.
- `../database/migrations/` contains SQL scripts that must be reviewed and applied manually when needed.

Manual scripts do not run automatically during application startup.

## Repository layout

```text
.
├── .mvn/                         # Maven Wrapper configuration
├── src/main/java/               # Application source
├── src/main/resources/          # Spring configuration and resources
├── src/test/java/               # Automated tests
├── Dockerfile
├── mvnw / mvnw.cmd
└── pom.xml
```

Shared SQL scripts are kept in the repository-level `../database/migrations/` folder.

