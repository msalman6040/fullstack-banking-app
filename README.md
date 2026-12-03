# SalBank: Full-Stack Banking App

A full-stack banking application where users can open checking and savings accounts, deposit, withdraw and transfer money, and view a full transaction ledger. It's built with a **Spring Boot REST API** and a **JavaScript web dashboard**.

The focus is on the things that matter in real financial software: **money is never stored as floating point, every balance change is atomic and recorded in a ledger, overdrafts are blocked, and concurrent updates can't silently overwrite each other.**

![SalBank dashboard](docs/dashboard.png)

## Features
- **Accounts:** open checking or savings accounts with an optional opening deposit and a unique 10-digit account number
- **Deposits and withdrawals:** validated amounts (positive, at most 2 decimal places), with overdraft protection
- **Transfers:** atomic transfers between accounts. Both sides succeed or neither does, and the two ledger entries are linked by a shared reference ID
- **Transaction history:** every balance change writes a ledger entry with the resulting balance
- **Web dashboard:** account overview, total balance, history, and forms for every operation
- **API docs:** interactive Swagger UI generated from the code
- **Zero-setup database:** runs on in-memory H2 by default, with an optional MySQL profile

## Engineering highlights
| Concern | How it's handled |
|---|---|
| Money precision | `BigDecimal` with scale 2 everywhere; amounts with more than 2 decimals are rejected |
| Atomicity | `@Transactional` service methods: a failed transfer leaves both accounts unchanged |
| Audit trail | Every deposit, withdrawal and transfer leg is stored as an immutable ledger row with `balanceAfter` |
| Concurrency | JPA optimistic locking (`@Version`); a conflicting update returns `409 Conflict` |
| Validation | Bean Validation on all request bodies, plus business-rule checks in the service layer |
| Error handling | Central `@RestControllerAdvice` returns consistent JSON errors (`400`, `404`, `409`, `422`) |
| Front-end safety | The dashboard renders server data with `textContent`, never `innerHTML` |

## Tech stack
**Backend:** Java 17, Spring Boot 3, Spring Web, Spring Data JPA, Hibernate, Bean Validation, springdoc-openapi  
**Frontend:** HTML, JavaScript (fetch API), Bootstrap 5  
**Database:** H2 (default), MySQL (profile)  
**Testing:** JUnit 5, Mockito, Spring MockMvc

## Architecture
```
Browser dashboard (static/)  ──fetch──▶  REST controllers  ──▶  AccountService  ──▶  JPA repositories  ──▶  H2 / MySQL
                                         (validation)          (business rules,
                                                                transactions)
```
```
src/main/java/com/salman/bank/
  controller/   AccountController, TransferController
  service/      AccountService: deposits, withdrawals, transfers, ledger
  model/        Account, BankTransaction (JPA entities)
  repository/   Spring Data JPA repositories
  dto/          request/response records
  exception/    domain exceptions + GlobalExceptionHandler
  config/       DemoDataLoader (sample accounts on startup)
src/main/resources/static/   dashboard (index.html, app.js, styles.css)
```

## REST API
| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/accounts` | Open an account |
| GET | `/api/accounts` | List accounts |
| GET | `/api/accounts/{accountNumber}` | Get one account |
| POST | `/api/accounts/{accountNumber}/deposit` | Deposit `{ "amount": 100.00, "description": "..." }` |
| POST | `/api/accounts/{accountNumber}/withdraw` | Withdraw (returns `422` if funds are insufficient) |
| GET | `/api/accounts/{accountNumber}/transactions` | Transaction history, newest first |
| POST | `/api/transfers` | Transfer `{ "fromAccount", "toAccount", "amount", "description" }` |

Example error response:
```json
{
  "timestamp": "2026-12-03T18:30:00Z",
  "status": 422,
  "error": "Unprocessable Entity",
  "message": "Insufficient funds in account 1012345678: balance is 20.00, requested 25.00",
  "fieldErrors": null
}
```

## Running locally
Requires **Java 17+** and **Maven**.
```bash
mvn spring-boot:run
```
Then open:
- Dashboard: http://localhost:8080
- API docs: http://localhost:8080/swagger-ui.html
- H2 console: http://localhost:8080/h2-console (JDBC URL `jdbc:h2:mem:bankdb`, user `sa`)

Two sample accounts with some history are created on startup.

**Using MySQL instead:**
```bash
export DB_USERNAME=root
export DB_PASSWORD=yourpassword
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

## Tests
```bash
mvn test
```
- `AccountServiceTest`: unit tests with Mockito for deposits, overdraft protection, atomic transfers, same-account transfers, unknown accounts and amount validation
- `BankingApiIntegrationTest`: end-to-end API tests with MockMvc against the in-memory database (happy path, `422` overdraft, `400` validation errors, `404`)

## Possible next steps
- Authentication with Spring Security + JWT so each user only sees their own accounts
- Pagination for transaction history
- Scheduled monthly interest for savings accounts
- Docker Compose for the app + MySQL
