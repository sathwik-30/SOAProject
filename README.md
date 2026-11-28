# ParkGrid – Smart Urban Parking System

ParkGrid is a Spring Boot microservices application with a React + Vite frontend for parking-slot discovery, bookings and billing.

## Architecture

| Component | Port | Responsibility |
|---|---:|---|
| React + Vite | 5173 | User and admin interface |
| API Gateway | 8080 | API entry point, JWT validation and routing |
| Eureka Server | 8761 | Service discovery |
| Auth Service | 8081 | Registration, email OTP verification, login and JWT |
| Parking Service | 8082 | Parking slot management |
| Booking Service | 8083 | Booking lifecycle |
| Billing Service | 8084 | Parking fee and bill management |
| PostgreSQL | 5432 | Persistent data |

## Local setup (without Docker)

1. Install Java 17, Maven, Node.js and PostgreSQL.
2. Create the PostgreSQL databases required by the services.
3. Configure each service's database URL, username and password using environment variables.
4. Set the environment variables below before starting the Auth Service and API Gateway.

### Required environment variables

Set these in your local environment. Do not commit real values.

- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`: PostgreSQL connection.
- `EUREKA_URL`: Eureka URL (default `http://localhost:8761/eureka/`).
- `JWT_SECRET`: one strong random secret of at least 32 bytes, shared by Auth Service and API Gateway.
- `JWT_EXPIRATION`: token lifetime in milliseconds (default: `3600000`).
- `MAIL_USERNAME`: Gmail address used to send registration OTPs.
- `MAIL_PASSWORD`: Gmail App Password (not your normal Gmail password).

Generate a strong JWT secret, for example with Python:

```bash
python -c "import secrets; print(secrets.token_urlsafe(48))"
```

Example PowerShell setup (replace the placeholders with your own values):

```powershell
$env:JWT_SECRET = "paste-a-new-random-secret-of-at-least-32-bytes"
$env:JWT_EXPIRATION = "3600000"
$env:MAIL_USERNAME = "your-sender@gmail.com"
$env:MAIL_PASSWORD = "your-16-character-gmail-app-password"
```

Never commit `.env` files, Gmail App Passwords, JWT secrets or reCAPTCHA secret keys. The `.env.example` file contains placeholders only. Spring Boot does not automatically load a plain `.env` file; export the variables in your shell or configure them in your deployment platform.

## Start backend services

Open separate terminals. Start Eureka first, then Auth, Parking, Billing, Booking and finally the API Gateway. From each service directory run:

```bash
mvn spring-boot:run
```

Service directories are under `Backend/`: `Eurekaserver2`, `auth-service`, `parking-service`, `booking-service` and `billing-service`, and `api-gateway1`.

## Start frontend

```bash
cd Frontend
npm ci
npm run dev
```

Open the Vite URL printed in the terminal (normally `http://localhost:5173`).

## Registration and login flow

1. The user enters a username, email address and password on the registration screen.
2. The Auth Service generates a six-digit OTP and sends it to the supplied email address.
3. The registration details and a BCrypt-hashed OTP are temporarily stored in `pending_registrations`; the password is BCrypt-encoded.
4. The user enters the OTP. The Auth Service checks the code and its expiry.
5. Only after successful OTP verification is the user inserted into `users` with `emailVerified=true`, and the pending registration is deleted.
6. Login uses username and password only. **Login OTP is intentionally not enabled.**

Registration OTP validity is five minutes. Verification is limited to five incorrect attempts, and resend requests have a 60-second cooldown. Email delivery requires valid Gmail SMTP environment variables. Public registration always creates a `USER`; it cannot assign the `ADMIN` role.

## API examples

All calls go through `http://localhost:8080`. Add `Authorization: Bearer <JWT>` to protected requests.

| Method | Endpoint | Access | Purpose |
|---|---|---|---|
| POST | `/auth/register` | Public | Start registration and send OTP |
| POST | `/auth/verify-otp` | Public | Verify OTP and create account |
| POST | `/auth/resend-otp?email=...` | Public | Resend registration OTP |
| POST | `/auth/login` | Public | Login and receive JWT |
| GET | `/parking/slots` | USER, ADMIN | List parking slots |
| POST | `/parking/slots` | ADMIN | Create parking slot |
| POST | `/bookings` | USER | Create booking |
| GET | `/bookings/my` | USER | View own bookings |
| GET | `/bookings` | ADMIN | View all bookings |
| GET | `/billing/my` | USER | View own bills |
| GET | `/billing` | ADMIN | View all bills |

## Booking lifecycle

`AVAILABLE → BOOKED → ACTIVE → COMPLETED → AVAILABLE`

- Creating a booking marks its parking slot unavailable.
- The booking owner checks in to move BOOKED to ACTIVE.
- The booking owner checks out to move ACTIVE to COMPLETED and release the slot.
- An ADMIN can release an active or booked reservation.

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

GitHub Actions runs the frontend build and Maven verification for the backend services on pushes and pull requests.

## Production-hardening notes

- Use versioned database migrations (Flyway or Liquibase) instead of relying on Hibernate `ddl-auto=update`.
- Use separate database ownership and least-privilege DB accounts for each service.
- Protect service ports and route external traffic through the API Gateway.
- Restrict CORS to the deployed frontend origin.
- Add integration tests for SMTP delivery, OTP expiry/attempt limits, gateway authentication, role permissions, booking workflows and billing.
