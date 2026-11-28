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
2. Create the PostgreSQL database used by the auth service (default: `parkgrid_auth`).
3. Check each backend service's `application.properties` for its database URL, username and password. The defaults are for local development only.
4. Configure the environment variables listed below before starting the Auth Service.

### Environment variables

Set these in your local environment (do not commit real values):

- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`: PostgreSQL connection.
- `EUREKA_URL`: Eureka URL (default `http://localhost:8761/eureka/`).
- `JWT_SECRET`: same strong secret in Auth Service and API Gateway (at least 32 bytes).
- `JWT_EXPIRATION`: token lifetime in milliseconds.
- `MAIL_USERNAME`: Gmail address used to send registration OTPs.
- `MAIL_PASSWORD`: Gmail App Password (not your normal Gmail password).
- `RECAPTCHA_SECRET_KEY`: Google reCAPTCHA v2 secret key.

Create a local `Frontend/.env` file containing:

```env
VITE_RECAPTCHA_SITE_KEY=your-google-recaptcha-v2-site-key
```

Add `localhost` to the allowed domains when creating the reCAPTCHA v2 checkbox keys. Restart the Vite development server after changing `Frontend/.env`.

Never commit `.env` files, Gmail App Passwords, JWT secrets or reCAPTCHA secret keys. The repository's `.env.example` files contain placeholders only.

## Start backend services

Open separate terminals. Start Eureka first, then Auth, Parking, Billing, Booking and finally the API Gateway. From each service directory run:

```bash
mvn spring-boot:run
```

Service directories are under `Backend/`: `Eurekaserver2`, `auth-service`, `parking-service`, `booking-service`, `billing-service` and `api-gateway1`.

## Start frontend

```bash
cd Frontend
npm ci
npm run dev
```

Open the Vite URL printed in the terminal (normally `http://localhost:5173`).

## Registration and login flow

1. The user enters a username, email address and password on the registration screen.
2. The frontend obtains a Google reCAPTCHA v2 checkbox token.
3. The Auth Service validates the CAPTCHA and sends a six-digit OTP to the supplied email address.
4. The registration details and a hashed OTP are temporarily stored in `pending_registrations`; the password is BCrypt-encoded.
5. The user enters the OTP. The Auth Service checks the code and its expiry.
6. Only after successful OTP verification is the user inserted into `users` with `emailVerified=true`, and the pending registration is deleted.
7. Login uses username and password only. No OTP is requested during login.

OTP validity is five minutes, incorrect attempts are limited, and resend requests have a cooldown. Email delivery requires valid Gmail SMTP environment variables and CAPTCHA requires both the frontend site key and backend secret key.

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

Public registration creates USER accounts only. Never accept an ADMIN role from public registration.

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
- Use a strong JWT secret and restrict CORS to the deployed frontend origin.
- Add integration tests for OTP delivery, CAPTCHA validation, gateway authentication, role permissions, booking workflows and billing.
