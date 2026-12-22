# Interview Notes: Expense Tracker

## 30-second pitch
"It's a REST API where users register, log expenses by category, set a monthly budget and get
summaries. Each user only sees their own data. It uses JWT authentication with USER and ADMIN
roles. The business rule is that when an expense pushes the month over budget, the API returns
a warning. I also added pagination, dynamic filtering, global exception handling, Swagger docs
and Mockito tests."

## Resume bullets (pick 3-4)
- Built a secure Expense Tracker REST API with Spring Boot, Spring Data JPA and MySQL, with
  JWT authentication and role-based access control (USER / ADMIN).
- Implemented expense CRUD with dynamic filtering (JPA Specifications), pagination and sorting,
  plus monthly budget tracking and category-wise spending summaries.
- Designed a layered architecture (Controller, Service, Repository) with DTO records, Bean
  Validation and a global exception handler returning consistent JSON errors.
- Documented the API with Swagger/OpenAPI and wrote JUnit 5 and Mockito unit tests for the
  service layer.

## Where each concept lives in the code
| Concept | File | What to say |
|---|---|---|
| Layered architecture | controller/, service/, repository/ | Controller handles HTTP, service holds rules, repository talks to DB |
| DTOs | dto/ (records) | Entities are not exposed; the password never leaves the service |
| Validation | ExpenseRequest, @Valid in controllers | Bad input is rejected with 400 before it reaches the service |
| Exception handling | GlobalExceptionHandler | One place maps exceptions to 400/401/403/404/409/500 |
| @Transactional | AuthService.register, ExpenseService | Register saves user and default categories atomically; reads use readOnly = true |
| JPA relationships | Expense -> Category, User | @ManyToOne with LAZY loading; mapping to DTO happens inside the transaction |
| Pagination, sorting | ExpenseService.search | PageRequest + Sort; sort fields are whitelisted; page size capped at 50 |
| Dynamic filters | ExpenseSpecifications | Optional filters combined with Specification.and, null specs are ignored |
| JPQL | ExpenseRepository | SUM and GROUP BY with a constructor expression into a record |
| JWT flow | JwtService, JwtAuthFilter, SecurityConfig | Filter reads the Bearer token, validates it, sets the SecurityContext |
| Password hashing | SecurityConfig | BCrypt, never stored in plain text |
| Role-based access | SecurityConfig (/api/admin/**) | hasRole("ADMIN") on the admin endpoints |
| Data isolation | CurrentUser + findByIdAndUserId | Another user's id returns 404, so ids can't be guessed to read others' data |
| Swagger | OpenApiConfig | Bearer auth button in Swagger UI |
| Testing | ExpenseServiceTest | Mockito mocks the repositories; tests the budget rule and ownership check |

## Likely questions, with short answers
1. **Walk me through a request.** Filter checks the JWT, controller validates the DTO, service
   applies rules in a transaction, repository saves, service maps to a response DTO.
2. **Why DTOs?** To avoid exposing entities (e.g. password), and to decouple the API from the schema.
3. **Why LAZY?** Avoid loading related rows unless needed. Risk is LazyInitializationException, which
   I avoid by mapping inside @Transactional (and open-in-view is off).
4. **How does JWT auth work here?** Login returns a signed token with the email as subject. Each
   request sends it in the Authorization header. The server is stateless, so there are no sessions.
5. **Why disable CSRF?** The API is stateless and uses a header token, not cookies, so CSRF doesn't apply.
6. **PUT vs PATCH?** PUT replaces the whole resource (what I use); PATCH changes only some fields.
7. **How do you stop user A reading user B's expense?** Every lookup is scoped by user id.
8. **How would you improve it?** Refresh tokens, Flyway migrations, Docker, recurring expenses,
   integration tests with Testcontainers, caching summaries.
9. **What if two requests change the same budget?** Unique constraint on (user, year, month) stops
   duplicates; I could add @Version for optimistic locking.
10. **Why Specifications instead of one big query?** Filters are optional, so I compose only the
    ones the caller provided.

## Frontend talking points (plain JS)
- **Served by Spring Boot** from `static/`, so the browser and API share one origin and no CORS config is needed.
  If the UI were hosted separately I would add CORS configuration in Spring.
- **`api()` wrapper**: adds the `Authorization: Bearer` header, parses the backend's JSON error format and shows
  `fieldErrors` from validation; a 401 logs the user out.
- **Token storage**: kept in `localStorage` for simplicity. Trade-off: readable by JavaScript if there is an XSS
  bug, which is why user text is escaped before rendering. An HttpOnly cookie is the more secure alternative.
- **Event delegation** for the edit/delete buttons in the table, **debounce** on the search box,
  and `async/await` with `fetch`.
- UI state (page, sort field, filters) is sent as query parameters, so pagination, sorting and filtering are done
  on the server and not in the browser.
