# HireFlow Postman checks

This folder contains a Postman collection and a local environment for manually checking the prototype API. It does not create backend features or test application/resume flows that do not have controller endpoints yet.

## Import and configure

1. Import `HireFlow.postman_collection.json` and `HireFlow.local.postman_environment.json` into Postman.
2. Select the **HireFlow Local** environment.
3. Start the app with Docker Compose, then leave `baseUrl` as `http://localhost:8080`.
4. To log in, set `loginEmail` and `loginPassword` to an existing account. A successful login stores its access token in `accessToken` and the matching role variable (`adminToken`, `interviewerToken`, or `candidateToken`).
5. Run requests in the folder for that role. Login sets the refresh cookie in Postman’s cookie jar; **Refresh session** and **Logout** use that cookie.

For local prototype accounts, Compose can seed an admin with `SEED_ADMIN_EMAIL` and `SEED_ADMIN_PASSWORD`. To seed all three demo roles, set `SEED_DEMO_USERS=true` and `SEED_DEMO_PASSWORD` in `.env`; the demo emails are `hr@noqs.test`, `interviewer@noqs.test`, and `candidate@noqs.test`. Use a password accepted by the backend policy (at least 10 characters). Do not enable shared demo credentials for a public deployment.

## Suggested smoke-check order

1. Run **Login**, then **Get my profile**.
2. With an admin token, create a job, list jobs, and check the analytics endpoints. The collection saves `jobId` from a successful create.
3. With an interviewer token, create availability slots and list them. The collection saves the first returned `slotId`.
4. Interview, question, and feedback requests need an `interviewId` created from real application data. Application creation and resume upload/screening endpoints are not implemented in the current backend, so those workflows cannot yet run end-to-end.

The collection uses example request bodies. Change the example email before repeating registration or interviewer invitation, and use future ISO-8601 timestamps when creating slots.

## Deployment notes

On a single Docker host, copy the repository’s `.env.example` to `.env`, set `DB_PASSWORD`, generate a `JWT_SECRET` with at least 32 characters, and set the first admin email/password. Then run:

```sh
docker compose up --build -d
docker compose ps
docker compose logs -f backend
```

For a public deployment, set `FRONTEND_URL` to the public HTTPS origin and `COOKIE_SECURE=true`; terminate HTTPS with a reverse proxy in front of the frontend service. The database and backend host ports are bound to loopback. The frontend is published on port 3000 by default.

The current frontend Dockerfile builds Vite with its default mock mode. The backend API routes are proxied by Nginx, but the frontend bundle will continue using mock data until the frontend build is configured with `VITE_USE_MOCKS=false`. That requires a small change to `frontend/Dockerfile`, which is owned by the frontend contributor and is outside this folder.
