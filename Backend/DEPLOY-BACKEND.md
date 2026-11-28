# ParkGrid backend deployment (Docker Compose)

This deploys the backend only: PostgreSQL, Eureka, Auth, Parking, Booking,
Billing, and the API Gateway. The single public application entry point is
port 8080 on the API Gateway. The Eureka dashboard is exposed on 8761 for
administration; do not expose PostgreSQL (5432) publicly.

## Requirements
- A Linux VM with Docker Engine and the Docker Compose plugin.
- Enough memory for six Java services plus PostgreSQL (plan for at least 4 GB;
  8 GB is more comfortable).
- Inbound TCP 8080. Optionally allow 8761 only from your own IP.

## Start
1. From this directory, copy `.env.example` to `.env`.
2. Set strong unique values for DB_PASSWORD and JWT_SECRET. Keep `.env` private.
3. Run: `docker compose up -d --build`
4. Check: `docker compose ps` and `docker compose logs -f api-gateway`
5. API base URL: `http://YOUR_VM_PUBLIC_IP:8080`

The gateway routes /auth/**, /parking/**, /bookings/** and /billing/** to
registered services. Allow a few minutes for Eureka registration after startup.

## Notes
- Auth, Parking, and Booking use the `parkgrid_auth` database, matching their
  current application configuration. Billing uses `parkgrid_billing`.
- The database volume persists data across container restarts.
- MAIL_USERNAME and MAIL_PASSWORD are optional at startup, but email OTP
  delivery requires valid Gmail SMTP credentials (use a Gmail app password).
- Put a TLS reverse proxy in front of port 8080 before production use.
- This file does not deploy the frontend.
