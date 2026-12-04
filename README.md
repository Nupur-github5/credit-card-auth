# Card Authorization System (Simulated)

A college minor project. A set of Spring Boot microservices that simulates credit card authorization:
JWT login → card validation with an authorization hold → fraud scoring → decision → saga rollback → async notification.
No real cards, banks or payment networks are involved. All card numbers are test data.

## Architecture

| Module                  | Port | Database  | Purpose |
|-------------------------|------|-----------|---------|
| eureka-server           | 8761 | -         | Service registry |
| api-gateway             | 8080 | -         | Single entry point, routes via `lb://`, adds `X-Request-Id`, validates JWT |
| auth-service            | 8081 | auth_db   | Register / login, issues JWT (seed user `merchant1` / `pass123`) |
| card-validation-service | 8082 | card_db   | Validates card, places/releases holds (pessimistic lock), 50 seeded cards |
| fraud-service           | 8083 | -         | Rule-based risk score (in-memory velocity) |
| authorization-service   | 8084 | txn_db    | Orchestrates the flow and the saga, stores transactions |
| notification-service    | 8085 | notif_db  | Stores and logs notifications |
| common-lib              | -    | -         | Shared filters, error handling, Feign interceptor, stage timer |

```
client -> api-gateway:8080 --(JWT check, X-Request-Id)--> authorization-service
            authorization-service -> card-validation-service  /cards/validate   (place hold)
                                  -> fraud-service            /fraud/check
                                  -> card-validation-service  /cards/release    (saga compensation)
                                  -> notification-service     /notify           (@Async)
```

### Authorization flow and saga
1. `POST /authorize` creates a `txnId`.
2. card-validation-service checks the card exists, is ACTIVE, is not expired and has enough available limit
   (`creditLimit - heldAmount`). If all checks pass, it places a hold.
3. fraud-service returns `riskScore`, `flagged` and `reasons`.
4. Decision:
   - APPROVED: the transaction is stored as `AUTHORIZED` and the hold stays.
   - Card check fails: DECLINED with the card's reason code, stored as `DECLINED`.
   - Fraud flagged, or a downstream call fails after the hold: `/cards/release` is called (compensation) and the
     transaction is stored as `ROLLED_BACK`. If the release call also fails, it is stored as `ROLLBACK_FAILED`.
5. A notification is sent asynchronously. A `TaskDecorator` copies the MDC, so the async thread logs the same request ID.

### Fraud rules
| Rule | Score |
|------|-------|
| amount > 50000 | +40 |
| more than 5 transactions on the same card within 1 minute | +40 |
| local time 00:00-05:00 Asia/Kolkata | +20 |
| country is not `IN` | +30 |

Flagged when score >= 70.

### Seeded test cards (`4111000000000001` ... `4111000000000050`)
| Last digit | Behaviour |
|------------|-----------|
| 1-5 | ACTIVE, limit 100000 |
| 6   | BLOCKED |
| 7   | EXPIRED |
| 8   | ACTIVE, low limit 1000 |
| 9   | ACTIVE, limit 500000 |
| 0   | ACTIVE, limit 200000 |

## Prerequisites
- **JDK 17**. Run `java -version` and `javac -version`; both must work. You need a full JDK, not only a JRE.
  Set `JAVA_HOME` to the JDK folder.
  On Linux, check that `JAVA_HOME` points to a full JDK 17. If `java` on your PATH is a newer runtime without `javac`,
  the build fails with `release version 17 not supported`. Point the build at JDK 17 explicitly:
  ```bash
  ls /usr/lib/jvm/                                      # find the JDK 17 folder
  export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64   # Ubuntu's default path for OpenJDK 17
  ```
  The built jars run fine on Java 17 or newer.
- **MySQL 8** running on `localhost:3306`. The default login is `root` / `root`. The databases are created
  automatically (`createDatabaseIfNotExist=true`).
  On Ubuntu, MySQL's `root` user logs in through the system account (`auth_socket`) and has no password, so the
  services fail with `Access denied for user 'root'@'localhost'`. Give root the password `root` once:
  ```bash
  sudo mysql -e "ALTER USER 'root'@'localhost' IDENTIFIED WITH caching_sha2_password BY 'root'; FLUSH PRIVILEGES;"
  mysql -u root -proot -e "SELECT 1"   # check: prints 1
  ```
  After this, `sudo mysql` without a password no longer works; use `mysql -u root -p`. If you would rather not change
  root, create your own MySQL user and set `DB_USERNAME` / `DB_PASSWORD` instead.
- **Maven**: optional. The project includes the Maven Wrapper (`mvnw.cmd` / `mvnw`), which downloads Maven 3.9.9 on
  first use. You need an internet connection the first time.
- Optional: IntelliJ IDEA (Community is fine). The Lombok plugin is bundled in recent versions.

### Environment variables (all optional)
| Variable | Default | Used by |
|----------|---------|---------|
| `DB_HOST` / `DB_PORT` | `localhost` / `3306` | services with a DB |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / `root` | services with a DB |
| `JWT_SECRET` | `oist-cardauth-minor-project-jwt-secret-key-2026-change-me` | api-gateway, auth-service (must match) |
| `FAIL_RATE` | `0` | every service that uses common-lib (0-100 % of requests return 503) |
| `EUREKA_URL` | `http://localhost:8761/eureka/` | all clients |
| `SERVER_PORT` | port in the table above | any service (overrides its port) |

If your MySQL password is not `root`, set it before starting, for example in the same cmd window:
`set DB_PASSWORD=yourpassword` (Windows) or `DB_PASSWORD=yourpassword ./run-all.sh` (Linux/macOS).

## Build
```bat
mvnw.cmd clean package -DskipTests
```
On Linux/macOS:
```bash
./mvnw clean package -DskipTests
```
(or `mvn clean package -DskipTests` if Maven is installed). Each service jar is created as `<module>/target/<module>.jar`.

## Import into IntelliJ IDEA
1. **File → Open** and select this folder (the one that contains the parent `pom.xml`). Choose **Open as Project**.
2. IntelliJ detects the Maven multi-module project and imports all 8 modules. Wait for indexing to finish.
3. **File → Project Structure → Project**: set SDK to a JDK 17 and language level to 17.
4. **Settings → Build, Execution, Deployment → Compiler → Annotation Processors**: tick
   *Enable annotation processing* (needed for Lombok).
5. In the Maven tool window, run **card-auth-system → Lifecycle → package** once. You can also run each
   `*Application` class directly with its green run icon, in the order below.

## Run order
Start MySQL first, then:

**Option A, one click (Windows):** double-click `run-all.bat`. It builds the project if any jar is missing, starts
eureka-server, waits 20 seconds, then opens a separate window for each service.

**Option A, one command (Linux/macOS):**
```bash
./run-all.sh     # builds if any jar is missing, starts eureka-server, waits 20 s, starts the rest
./stop-all.sh    # stops every service started by run-all.sh
```
The services run in the background. Each one logs to `logs/<service>.log` and writes its process ID to
`logs/<service>.pid`. Follow a log with `tail -f logs/api-gateway.log`. Running `./run-all.sh` again skips the services
that are still running. If the build step fails with `release version 17 not supported`, export `JAVA_HOME` as shown
in Prerequisites and run it again.

**Option B, manually** (each command in its own terminal, from the project folder):
```bat
java -jar eureka-server\target\eureka-server.jar
java -jar auth-service\target\auth-service.jar
java -jar card-validation-service\target\card-validation-service.jar
java -jar fraud-service\target\fraud-service.jar
java -jar authorization-service\target\authorization-service.jar
java -jar notification-service\target\notification-service.jar
java -jar api-gateway\target\api-gateway.jar
```
Open http://localhost:8761. After about 30-40 seconds, all 6 applications should be listed. Wait for that before you
send requests, because the gateway returns 503 for a service it cannot discover yet.

## Test

### Demo page
Open **http://localhost:8080/** in a browser. The api-gateway serves this page, and it needs no token. It logs in as
`merchant1` automatically, then lets you fill in card number, amount, currency, merchant ID and country and send
`POST /authorize`. The result shows a green `APPROVED` or red `DECLINED` / reason badge above the JSON response. The page
lists the test cards ...01 (active), ...06 (blocked), ...07 (expired) and ...08 (low limit); **Use** fills in the
card number.

### HTTP requests
Open `requests.http` in IntelliJ (or VS Code with the REST Client extension) and run the requests from top to bottom.
Request 1 (login) saves the token, and request 3 saves the `txnId` for the later requests.

Using curl from cmd (on Linux/macOS, use single quotes around the JSON instead of escaped double quotes):
```bat
curl -X POST http://localhost:8080/auth/login -H "Content-Type: application/json" -d "{\"username\":\"merchant1\",\"password\":\"pass123\"}"

curl -X POST http://localhost:8080/authorize -H "Authorization: Bearer <token>" -H "Content-Type: application/json" -d "{\"cardNumber\":\"4111000000000001\",\"amount\":2500,\"currency\":\"INR\",\"merchantId\":\"M-1001\",\"country\":\"IN\"}"
```

Expected results:
| Request | Result |
|---------|--------|
| card ...01, 2500, IN | `APPROVED` |
| card ...06 | `DECLINED` / `CARD_BLOCKED` |
| card ...07 | `DECLINED` / `CARD_EXPIRED` |
| card ...08, 5000 | `DECLINED` / `INSUFFICIENT_LIMIT` |
| card ...10, 75000, US | `DECLINED` / `FRAUD_SUSPECTED`, status `ROLLED_BACK`, card heldAmount unchanged |
| card ...09, 60000 x 6 within a minute | first 5 `APPROVED`, 6th `FRAUD_SUSPECTED` |
| any call without a token | HTTP 401 JSON from the gateway |

Between 00:00 and 05:00 IST the night rule adds +20, so some results can differ. For example, one transaction over
50000 inside India scores 60, which is still approved.

Approved holds stay in place, as they would for a real authorization. If you repeat the velocity test, card ...09
eventually runs out of limit (`INSUFFICIENT_LIMIT`). To free it, release holds with `POST /cards/release`, or reset with
`DROP DATABASE card_db;` and restart card-validation-service, which re-seeds the cards.

### Tracing a request
Every log line includes the request ID in square brackets, and each stage logs its own time:
```
[authorization-service] [8f06ffaf-...] StageTimer - stage=card-validate took=425ms
[card-validation-service] [8f06ffaf-...] StageTimer - stage=hold-place took=8ms
[fraud-service] [8f06ffaf-...] StageTimer - stage=fraud-rules took=0ms
[notification-service] [8f06ffaf-...] NOTIFICATION txnId=TXN-... type=AUTH_APPROVED
[api-gateway] [8f06ffaf-...] POST /authorize status=200 OK total=1231ms
```
To follow one request across services, copy the `X-Request-Id` response header and search for it in every window.
You can also send your own value in the `X-Request-Id` request header.

## FAIL_RATE testing (failure injection)
`FAIL_RATE` makes a service return HTTP 503 JSON (`SIMULATED_FAILURE`) for that percentage of requests. Use it to see
the saga in action.

1. Close the fraud-service window, then start it again with failures enabled:
   ```bat
   set FAIL_RATE=100
   java -jar fraud-service\target\fraud-service.jar
   ```
2. Authorize with card `4111000000000002`. You get `DECLINED` / `FRAUD_SERVICE_ERROR`.
3. `GET /authorize/{txnId}` shows `"status":"ROLLED_BACK"`, and `GET /cards/4111000000000002` shows `heldAmount` 0
   (the hold was placed and then released).
4. Try `FAIL_RATE=50` on card-validation-service: some requests fail with `CARD_SERVICE_ERROR`. If the release call
   fails too, the transaction is stored as `ROLLBACK_FAILED`.
5. Set `FAIL_RATE=0` (or open a new window) and restart to return to normal.

PowerShell syntax: `$env:FAIL_RATE=100; java -jar fraud-service\target\fraud-service.jar`

## Error format
Every service returns errors in the same JSON shape:
```json
{"timestamp":"...","status":400,"code":"VALIDATION_FAILED","message":"amount must be greater than or equal to 0.01","path":"/authorize","requestId":"..."}
```
Codes: `VALIDATION_FAILED`, `MALFORMED_JSON`, `UNAUTHORIZED`, `INVALID_CREDENTIALS`, `USERNAME_TAKEN`, `CARD_NOT_FOUND`,
`TXN_NOT_FOUND`, `DOWNSTREAM_ERROR` (502), `SIMULATED_FAILURE` (503), `INTERNAL_ERROR` (500).

## Troubleshooting
- **`release version 17 not supported` / no compiler**: `JAVA_HOME` points to a JRE. Install a JDK 17 (for example
  Eclipse Temurin) and point `JAVA_HOME` to it.
- **`Access denied for user 'root'`**: set `DB_USERNAME` / `DB_PASSWORD` to match your MySQL. On Ubuntu, see the
  root password command under Prerequisites.
- **Gateway returns 503 right after startup**: the services have not registered yet. Wait for them to appear in
  Eureka (about 30 seconds).
- **Port already in use**: something else is using that port. Stop it, or start the service with `set SERVER_PORT=xxxx`.
  On Linux, find the process with `ss -ltnp | grep :8080`. `run-all.sh` prints a warning for any port already in use.
