# Vanguard Mutual Insurance — Claim Verification & Settlement Engine

Microservices project for Vanguard Mutual: validates policy coverage, takes in
claims, and executes settlement payouts. Built as six independent Spring Boot
Maven projects that all share one PostgreSQL database for the  `vanguard-mutual`.
## Architecture

```
                    ┌────────────────────┐
                    │   Eureka Server     │  (service registry)
                    │   localhost:9000    │
                    └─────────▲──────────┘
                              │ register / discover
        ┌─────────────────────┼─────────────────────┬─────────────────┐
        │                     │                     │                 │
┌───────┴──────┐      ┌───────┴──────┐      ┌───────┴──────┐  ┌───────┴──────┐
│ Auth Service │      │Policy Service│      │ Claim Service│  │  Settlement  │
│    :8081     │      │    :8082     │◄─────┤    :8083     │─►│Service :8084 │
└──────────────┘      └──────────────┘      └──────────────┘  └──────────────┘
        ▲                     ▲                     ▲                 ▲
        └─────────────────────┴──────────┬──────────┴─────────────────┘
                                          │
                                ┌─────────┴─────────┐
                                │   API Gateway      │
                                │    :8080           │
                                └─────────┬──────────┘
                                          │
                                     Client / Adjuster / Policyholder
```

* **api-gateway** — single entry point. Routes `/auth/**`, `/policies/**`,
  `/claims/**`, `/settlements/**` to the right service by its Eureka logical
  name (`lb://POLICY-SERVICE`, etc.), so calls automatically load-balance
  across every running instance of a service.
* **eureka-server** — service registry every other service registers with
  and discovers peers through.
* **auth-service** — registers policyholders/adjusters/admins and issues
  JWTs (HS256) carrying `username` + `role`.
* **policy-service** — owns the `policy` table. CRUD for policies, and the
  endpoint Claim Service checks coverage against.
* **claim-service** — owns the `claim` table. On submission it calls
  **Policy Service** to validate coverage (Claim → Policy). On approval it
  calls **Settlement Service** to create a payout record (Claim → Settlement).
* **settlement-service** — owns the `settlement` table and executes payouts.

Every service except this Auth is an OAuth2 **resource server** that validates the
JWT locally using an shared HMAC secret (`jwt.secret` in each
`application.properties` — keep these identical across services). The Gateway
itself does not validate tokens; it just routes and load-balances, exactly
like the brief asks.

## Database setup

All services point at one Postgres database. Create it once:

```sql
CREATE DATABASE "vanguard-mutual";
```

Every `application.properties` is already set to:
```
spring.datasource.url=jdbc:postgresql://localhost:5432/vanguard-mutual
spring.datasource.username=postgres
spring.datasource.password=32055
```

`spring.jpa.hibernate.ddl-auto=update` means Hibernate creates the `users`,
`policy`, `claim`, and `settlement` tables automatically the first time each
service starts — matching the schema in the brief (`policy_id`, `user_id`,
`coverage_amount`, `policy_status`, `claim_id`, `policy_id`, `claim_amount`,
`status`, `settlement_id`, `claim_id`, `approved_amount`, `payment_status`).

If your Postgres username/password differ, update all five
`application.properties` files (auth, policy, claim, settlement — gateway and
eureka don't touch the DB).

## Build & run order

From each service folder:

```bash
mvn clean install
```

Then start them **in this order** (each in its own terminal), giving each a
few seconds to register with Eureka before starting the next:

1. `eureka-server` → `mvn spring-boot:run` (check http://localhost:9000)
2. `policy-service`
3. `claim-service`
4. `settlement-service`
5. `auth-service`
6. `api-gateway` (check http://localhost:9000 — all five should show as `UP`)

All client traffic goes through the gateway at `http://localhost:8080`.

## End-to-end test flow

```bash
# 1. Register an admin (creates a policy) and a policyholder (files a claim)
curl -X POST http://localhost:8080/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"admin1","password":"pass123","role":"ADMIN"}'

curl -X POST http://localhost:8080/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"holder1","password":"pass123","role":"POLICYHOLDER"}'

# 2. Log in as admin, capture the token
ADMIN_TOKEN=$(curl -s -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin1","password":"pass123"}' | python3 -c "import sys,json;print(json.load(sys.stdin)['token'])")

# 3. Create a policy (coverage $10,000, ACTIVE) for user_id=1
curl -X POST http://localhost:8080/policies \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"userId":1,"coverageAmount":10000,"policyStatus":"ACTIVE"}'

# 4. Log in as the policyholder
HOLDER_TOKEN=$(curl -s -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"holder1","password":"pass123"}' | python3 -c "import sys,json;print(json.load(sys.stdin)['token'])")

# 5. Submit a claim against policy_id=1 (assuming that's the id returned in step 3)
curl -X POST http://localhost:8080/claims \
  -H "Authorization: Bearer $HOLDER_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"policyId":1,"claimAmount":4000}'
# -> Claim Service calls Policy Service; status becomes VALIDATED or REJECTED

# 6. Adjuster (admin here) approves the claim -> Claim Service calls Settlement Service
curl -X POST http://localhost:8080/claims/1/approve \
  -H "Authorization: Bearer $ADMIN_TOKEN"

# 7. Execute the payout
curl -X POST http://localhost:8080/settlements/1/pay \
  -H "Authorization: Bearer $ADMIN_TOKEN"
```

## Load balancing / scaling out

Start a second instance of any service on a different port, e.g.:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8092
```

It registers under the same Eureka application name (e.g. `POLICY-SERVICE`).
The Gateway's `lb://POLICY-SERVICE` route and Claim Service's `@LoadBalanced
RestTemplate` will then round-robin requests across both instances with no
code changes.

## Testing

Each service ships with `spring-boot-starter-*-test` dependencies. Add
`@SpringBootTest` / `@WebMvcTest` classes per service under
`src/test/java` as you build out coverage (a starter `*ApplicationTests`
class is a natural place to begin — none is included here, so add one when
you write your first test).

## Notes / things to adjust before a real deployment

* The JWT secret is a plain string in `application.properties` for all five
  services — for production, pull it from an environment variable or a
  secrets manager instead.
* Roles used throughout: `POLICYHOLDER`, `ADJUSTER`, `ADMIN`.
* `ddl-auto=update` is convenient for development; swap to a managed
  migration tool (Flyway/Liquibase) before production.
