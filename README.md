# Project Estimator

## Run with Docker Compose

1. Use the ignored `.env` file (copy `.env.example` only if `.env` does not already exist).
2. Set `ADMIN_PASSWORD` in `.env` to a strong password of at least 12 characters, different from the database password.
3. Start the application from the project root:

   ```powershell
   docker compose up --build
   ```

The application listens on `http://localhost:8080`. The home page provides login, API status, and an admin user-creation form. `GET /api/health` is public.

After signing in, administrators can create users from the dashboard. Regular users can sign in and view their account and service status.

## Create users

Only the configured administrator can create accounts. Send an HTTP Basic authenticated request to `POST /api/users`:

```json
{
  "username": "new-user",
  "password": "a-strong-password-of-12-or-more"
}
```

Usernames are case-insensitive, 3-50 characters, and may contain letters, numbers, `@`, periods, underscores, and hyphens. New accounts receive the `USER` role; the request cannot assign administrator privileges. Passwords are stored as hashes.

Example request (replace the admin password with the value configured in `.env`):

```powershell
curl.exe -u "admin:your-admin-password" `
  -H "Content-Type: application/json" `
  -d '{"username":"new-user","password":"a-strong-password-of-12-or-more"}' `
  http://localhost:8080/api/users
```