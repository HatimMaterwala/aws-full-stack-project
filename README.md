# Customer Manager API

A Spring Boot REST API for managing customers, with JWT login and private profile photos.
It runs in Docker on AWS, and every merge to `main` is tested and deployed automatically.

React app: [aws-full-stack-project-frontend](https://github.com/HatimMaterwala/aws-full-stack-project-frontend)

## Architecture

```mermaid
flowchart LR
    user([Browser])

    subgraph aws [AWS, ca-central-1]
        cf[CloudFront<br/>HTTPS]
        web[(S3<br/>React files)]
        subgraph eb [Elastic Beanstalk]
            nginx[nginx] --> api[Spring Boot API<br/>Docker container]
        end
        db[(RDS PostgreSQL<br/>no public access)]
        photos[(S3<br/>profile photos, private)]
        sm[Secrets Manager<br/>DB password]
        ecr[ECR<br/>Docker images]
    end

    user -->|website| cf
    cf -->|"/*"| web
    cf -->|"/api/*"| nginx
    api -->|SQL| db
    api -->|reads password| sm
    api -->|uploads photo| photos
    user -->|"temporary signed link"| photos
    ecr -->|image| api
```

### From merge to live

```mermaid
flowchart LR
    pr[Pull request] --> test[Unit and integration tests<br/>with a real PostgreSQL]
    test -->|merged to main| oidc[Temporary AWS login<br/>GitHub OIDC]
    oidc --> jib[Jib builds the image<br/>and pushes it to ECR]
    jib --> deploy[Elastic Beanstalk<br/>deploys the new version]
    deploy --> check[Check the version<br/>and call /ping]
```

### How a private photo is shown

```mermaid
sequenceDiagram
    participant B as Browser
    participant A as API
    participant S as S3 (private)
    B->>A: GET /customers/7/profile-image + JWT
    A->>A: Check the JWT, sign a link (10 minutes)
    A-->>B: { url, expiresInSeconds }
    B->>S: GET signed link
    S-->>B: The photo
```

## Tech

| Area | Tools |
|---|---|
| API | Java 17, Spring Boot 3, Spring Security, JWT |
| Data | PostgreSQL, Flyway, JdbcTemplate, Spring Data JPA |
| AWS | Elastic Beanstalk, RDS, S3, ECR, Secrets Manager, IAM, CloudFront |
| Delivery | Docker, Jib, GitHub Actions, OIDC |
| Tests | JUnit 5, Mockito, Testcontainers, WebTestClient |

## Decisions worth explaining

- **Photos are private.** The bucket blocks public access. The API checks the login, then returns an S3 pre-signed link that expires after 10 minutes. The photo endpoint used to be open, so anyone could try id 1, 2, 3 and see every photo (an IDOR bug).
- **No database password in the code.** RDS creates and rotates it in Secrets Manager. The app reads it through an IAM role.
- **No AWS keys in GitHub.** GitHub Actions gets a short-lived login with OIDC, and only the `main` branch of this repository is trusted.
- **The database is not on the internet.** Its security group only accepts the API's security group.
- **A failed deploy cannot look green.** Elastic Beanstalk can roll back quietly, so the pipeline checks that the version it built is the one running.

## API

| Method | Path | Login needed | What it does |
|---|---|---|---|
| POST | `/api/v1/auth/login` | No | Log in. The JWT comes back in the `Authorization` header |
| POST | `/api/v1/customers` | No | Register a customer |
| GET | `/api/v1/customers` | Yes | List customers |
| GET | `/api/v1/customers/{id}` | Yes | Get one customer |
| PUT | `/api/v1/customers/{id}` | Yes | Update name, email or age |
| DELETE | `/api/v1/customers/{id}` | Yes | Delete a customer |
| POST | `/api/v1/customers/{id}/profile-image` | Yes | Upload a photo (form field `file`, up to 10 MB) |
| GET | `/api/v1/customers/{id}/profile-image` | Yes | Get a temporary link to the photo |
| GET | `/ping` | No | Health check |

## Run it on your computer

You need Java 17, Maven and Docker. Photo upload also needs AWS credentials that can use the S3 bucket in `application.yml`.

1. Create a `.env` file in this folder (it is ignored by Git):
   ```
   DB_USERNAME=hypnodox
   DB_PASSWORD=choose-a-password
   ```
2. Start PostgreSQL. The first time, also create the database:
   ```
   docker compose up -d
   docker compose exec db createdb -U hypnodox customer
   ```
3. Start the API on http://localhost:8080:
   ```
   mvn spring-boot:run
   ```

Run every test with `mvn verify`. PostgreSQL and Docker must be running.

### Profiles

| Profile | Database password comes from |
|---|---|
| default | `.env` |
| `aws` | Secrets Manager, with the local database |
| `prod` | Secrets Manager, with RDS |

## What I would add next

- Roles, so a normal user can only change their own account
- A staging environment with a manual approval before production
- HTTPS between CloudFront and the API

## Credits

Started from the [Amigoscode](https://github.com/amigoscode/full-stack-professional) full-stack course code (customer CRUD and JWT login).
I built the S3 photos, Secrets Manager setup, AWS environment and deployment pipeline from there.
