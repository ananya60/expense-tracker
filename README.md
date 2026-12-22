# Expense Tracker REST API

Spring Boot 3 REST API to record expenses, set monthly budgets and see spending summaries.
Secured with JWT (roles: USER, ADMIN).

## Tech stack
Java 17, Spring Boot 3.2, Spring Data JPA (Hibernate), Spring Security + JWT (jjwt),
H2 (default) / MySQL, Bean Validation, springdoc Swagger UI, JUnit 5 + Mockito, Maven.

## Run
Requirements: JDK 17+, Maven 3.9+

    mvn spring-boot:run

- Swagger UI:   http://localhost:8080/swagger-ui.html
- H2 console:   http://localhost:8080/h2-console   (JDBC URL: jdbc:h2:mem:expensedb, user: sa, no password)
- Seeded admin: admin@example.com / admin123

Use MySQL instead (create DB `expense_tracker` first, edit credentials in application-mysql.properties):

    mvn spring-boot:run -Dspring-boot.run.profiles=mysql

Run tests:

    mvn test


## Frontend

A plain HTML/CSS/JavaScript single-page UI lives in `src/main/resources/static`
(`index.html`, `css/style.css`, `js/app.js`). Spring Boot serves it, so after
`mvn spring-boot:run` just open http://localhost:8080 (same origin, no CORS setup).

Features: login/register, monthly summary with budget progress bar, spending by
category, add/edit/delete expenses, filter + search + sort + pagination, manage categories,
budget-exceeded warnings.

## Try it (curl)

    # 1. register (returns a token and creates 5 default categories)
    curl -X POST localhost:8080/api/auth/register -H "Content-Type: application/json" \
      -d '{"name":"Ravi","email":"ravi@example.com","password":"secret123"}'

    # 2. use the token
    TOKEN=<paste token>
    curl localhost:8080/api/categories -H "Authorization: Bearer $TOKEN"

    # 3. set a budget and add an expense
    curl -X PUT localhost:8080/api/budgets -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
      -d '{"year":2026,"month":12,"limitAmount":500}'
    curl -X POST localhost:8080/api/expenses -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
      -d '{"title":"Groceries","amount":650,"expenseDate":"2026-12-10","categoryId":1}'
    # -> response contains "budgetWarning"

    # 4. search with pagination and sorting
    curl "localhost:8080/api/expenses?keyword=groc&page=0&size=5&sortBy=amount&direction=desc" \
      -H "Authorization: Bearer $TOKEN"

    # 5. summary
    curl "localhost:8080/api/summary/monthly?year=2026&month=12" -H "Authorization: Bearer $TOKEN"

## Endpoints

| Method | URL | Access | Purpose |
|---|---|---|---|
| POST | /api/auth/register | public | Register, returns JWT |
| POST | /api/auth/login | public | Login, returns JWT |
| GET/POST | /api/categories | user | List / create category |
| PUT/DELETE | /api/categories/{id} | user | Update / delete (blocked if it has expenses) |
| POST | /api/expenses | user | Create expense (returns budget warning if over limit) |
| GET | /api/expenses | user | Filter (categoryId, from, to, keyword), page, size, sortBy, direction |
| GET/PUT/DELETE | /api/expenses/{id} | user | Read / update / delete one expense |
| PUT | /api/budgets | user | Set or change budget for a month (upsert) |
| GET | /api/budgets?year=&month= | user | Read budget |
| GET | /api/summary/monthly?year=&month= | user | Total, budget status, per-category totals |
| GET | /api/admin/users | ADMIN | List all users |

## Package layout

    controller  -> HTTP only (validation, status codes)
    service     -> business rules and transactions
    repository  -> Spring Data JPA + Specifications + JPQL
    entity      -> JPA entities (User, Category, Expense, Budget)
    dto         -> request/response records (entities never leave the service layer)
    security    -> JWT service, filter, user details
    exception   -> custom exceptions + @RestControllerAdvice
    config      -> SecurityConfig, OpenApiConfig, DataSeeder
