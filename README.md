# ParkGrid – Smart Parking Management System

ParkGrid is a Spring Boot microservices application with a React + Vite frontend for parking-slot discovery, bookings and billing.

## Architecture

| Component | Port | Responsibility |
|---|---:|---|
| React + Vite | 5173 | User and admin interface |
| API Gateway | 8080 | Single API entry point, JWT and role checks, service routing |
| Eureka Server | 8761 | Service discovery |
| Auth Service | 8081 | Registration, login, BCrypt password hashing and JWT |
| Parking Service | 8082 | Parking slot CRUD and availability |
| Booking Service | 8083 | Booking creation and orchestration |
| Billing Service | 8084 | Bill creation and user bill lookup |
| PostgreSQL | 5432 | Persistent relational data |

## Start the database

Install Docker Desktop, then run from the repository root:

```bash
docker compose up -d postgres
```

The default local database settings are for classroom development only. Override them with DB_URL, DB_USERNAME and DB_PASSWORD before using this outside a local lab.

## Start backend services

Open separate terminals. Start Eureka first, then Auth, Parking, Billing, Booking, and finally the Gateway. From each service directory run:

```bash
mvn spring-boot:run
```

Service directories are under Backend/: Eurekaserver2, auth-service, parking-service, booking-service, billing-service, and api-gateway1.

All services use the same local PostgreSQL database in this student project for simple setup. For production, give each service ownership of its own database/schema and avoid cross-service table access.

### Environment variables

Set the same JWT secret in Auth and Gateway:

- JWT_SECRET: shared HMAC secret (use a strong secret of at least 32 bytes)
- JWT_EXPIRATION: token lifetime in milliseconds (default 3600000)
- DB_URL, DB_USERNAME, DB_PASSWORD: database connection
- EUREKA_URL: Eureka URL (default http://localhost:8761/eureka/)

Do not commit real secrets or production credentials.

## Start frontend

```bash
cd Frontend
npm ci
npm run dev
```

Open the Vite URL printed in the terminal (normally http://localhost:5173).

## API examples

All calls go through http://localhost:8080. Add Authorization: Bearer <JWT> to protected requests.

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| POST | /auth/register | Public | Register a USER account |
| POST | /auth/login | Public | Login and receive JWT |
| GET | /parking/slots | USER, ADMIN | List parking slots |
| GET | /parking/slots/{id} | USER, ADMIN | Read one slot |
| POST | /parking/slots | ADMIN | Create slot |
| PUT | /parking/slots/{id} | ADMIN | Update slot |
| PUT | /parking/slots/{id}/availability?available=false | ADMIN/service | Mark slot unavailable |\n| PUT | /parking/slots/{id}/availability?available=true | ADMIN | Manually free a parking slot |
| DELETE | /parking/slots/{id} | ADMIN | Delete slot |
| POST | /bookings | USER | Book a slot; username is taken from verified JWT at Gateway |
| POST | /bookings/{id}/check-in | Booking owner | Check in and mark booking ACTIVE |
| POST | /bookings/{id}/check-out | Booking owner | Complete booking and release parking slot |
| POST | /bookings/{id}/admin-release | ADMIN | Override checkout and release parking slot |
| PATCH | /bookings/{id}/status | ADMIN | Update booking status |
| GET | /bookings/my | USER, ADMIN | Current user's bookings |
| GET | /bookings | ADMIN | List all bookings |
| GET | /billing/my | USER, ADMIN | Current user's bills |
| GET | /billing | ADMIN | List all bills |
| POST | /billing | ADMIN/service | Create bill |

### Example registration

```json
{
  "username": "student1",
  "password": "StrongPassword123"
}
```

Public registration always creates the USER role. Create administrator accounts through a controlled, trusted administrative process; never accept an ADMIN role from public registration.

### Example parking slot

```json
{
  "slotNumber": "A-01",
  "location": "Block A",
  "available": true
}
```

### Example booking

```json
{
  "parkingSlotId": 1,
  "bookingDate": "2026-11-28"
}
```

The Gateway overwrites the X-Username header using the validated JWT and the Booking Controller uses that identity rather than trusting a username from the request body.

## Booking lifecycle

`AVAILABLE → BOOKED → ACTIVE → COMPLETED → AVAILABLE`

- Creating a booking marks its parking slot unavailable.
- The booking owner checks in to move BOOKED to ACTIVE; the service records checkInTime.
- The booking owner checks out to move ACTIVE to COMPLETED; the service records checkOutTime and marks the parking slot available again.
- An ADMIN can use the admin-release endpoint to close a BOOKED or ACTIVE booking and release its slot.
- The student UI shows their booking history, timestamps and the appropriate Check In / Check Out action. The admin booking table provides a Release Slot override.

## Role permissions

- USER: view parking, create bookings, view their own bookings and bills, and check in/out only their own bookings.
- ADMIN: add, update and remove parking slots; manually free an unavailable slot; view all bookings and bills; create bills; and override-release bookings.\n- The admin parking screen displays Free Slot for unavailable slots and Remove Slot for every slot. Both actions require confirmation. Removing a slot referenced by booking history may be rejected by the database; release its booking first. Manually freeing a slot does not complete or cancel its booking, so use the booking Release Slot action when an active booking must also be closed.
- Missing or invalid JWT: HTTP 401.
- Authenticated role without permission: HTTP 403.

## Database checks

Connect to the parkgrid_auth database and inspect the generated tables:

```sql
SELECT * FROM users;
SELECT * FROM parking_slot;
SELECT * FROM booking;
SELECT * FROM bill;
```

Hibernate creates/updates tables for this local demo. For a production deployment, use versioned migrations (Flyway or Liquibase), separate database ownership per service, and least-privilege DB accounts.

## Quality checks

Frontend:

```bash
cd Frontend
npm ci
npm run build
```

Each backend service:

```bash
mvn clean verify
```

GitHub Actions runs the frontend build and Maven verification for all six Spring services on pushes and pull requests.

## Important production-hardening notes

- The project currently uses synchronous Feign calls from Booking to Parking and Billing. A local database transaction cannot roll back remote service side effects. For production-grade reliability, add a Saga/outbox workflow, idempotency keys, retry limits and compensating actions.
- Protect service ports from public access; route external traffic through the Gateway. Gateway headers such as X-Username are trusted only when direct service access is blocked or independently authenticated.
- Move from ddl-auto=update to Flyway/Liquibase migrations before production.
- Configure CORS for the exact frontend origin when deploying.
- Add integration tests for gateway authentication, role permissions, CRUD flows, booking failure compensation and billing isolation.


## Docker deployment (local demonstration)

The repository includes Dockerfiles for the React frontend and all six Spring Boot services, plus a full Docker Compose stack.

1. Install Docker Desktop and start it.
2. Copy `.env.example` to `.env`.
3. Set a strong `DB_PASSWORD` and a random `JWT_SECRET` of at least 32 characters in `.env`.
4. Start the complete application from the repository root:

```bash
docker compose up --build -d
```

5. Open the application at http://localhost:3000. The API Gateway is at http://localhost:8080 and the Eureka dashboard is at http://localhost:8761.
6. Check service logs with `docker compose logs -f` and stop the stack with `docker compose down`.

The PostgreSQL data is stored in the named `parkgrid-db` volume. Do not run `docker compose down -v` unless you intentionally want to delete the local database volume.

For a cloud deployment, set `VITE_API_BASE_URL` to the public HTTPS API Gateway URL at frontend build time, and set `APP_CORS_ALLOWED_ORIGINS` to the exact public frontend origin. Configure database and JWT secrets in the hosting provider's secret manager; do not commit a real `.env` file. The Compose file is a self-hosted/demo starting point, not a complete AWS/Terraform production deployment.

## Fee calculation tests

The booking service contains unit tests for the one-hour free threshold and minute-prorated charges. Run them with:

```bash
cd Backend/booking-service
mvn test
```

Expected examples: 60 minutes = ₹0; 75 minutes = ₹125; 90 minutes = ₹150; 120 minutes = ₹200.
