# Authentication, RBAC and user management (Adarsh)

## For everyone: how to protect an endpoint

1. Role check on the controller class or method: `@PreAuthorize("hasRole('ADMIN')")` (roles: ADMIN is HR, INTERVIEWER, CANDIDATE).
2. Ownership check in the service, using `CurrentUser`:
   - `currentUser.id()` is `users.id`
   - `currentUser.candidateProfileId()` is the value stored in `applications.candidate_id`
   - `currentUser.interviewerProfileId()` is the value stored in `assignments.interviewer_id` and `slots.interviewer_id`
   - `currentUser.role()`, `currentUser.isAdmin()`
3. Throw `new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "...")` when ownership fails.

Public paths are listed once, in `SecurityConfig`. Everything else needs a valid token. `GET /api/jobs` and `GET /api/jobs/{id}` are public, but a valid token is still read, so check `currentUser.role()` inside the service if HR should see drafts.

Interviewer ids in every API are **interviewer profile ids**, never user ids.

## Endpoints

| Endpoint | Notes |
|---|---|
| POST /api/auth/register | Creates a CANDIDATE. 201 `{id, email}`. 409 EMAIL_TAKEN |
| POST /api/auth/verify-email | Only needed when REQUIRE_EMAIL_VERIFICATION=true |
| POST /api/auth/login | Body has the access token; refresh token is an HttpOnly cookie |
| POST /api/auth/refresh | Cookie only, no body. Rotates the cookie |
| POST /api/auth/logout | 204, clears the cookie |
| POST /api/auth/forgot-password | Always 202 |
| POST /api/auth/set-password | Interviewer invite or password reset: `{token, password}` |
| GET, PATCH /api/auth/me | PATCH ignores fields that do not apply to the role |
| GET /api/interviewers | HR. `?page&size&status` |
| POST /api/interviewers | HR. Creates a pending interviewer and sends an invite link |
| PATCH /api/interviewers/{id} | HR. `designation`, `expertise`, `status` (ACTIVE or DISABLED) |
| POST /api/interviewers/{id}/invite | HR. Sends a fresh invite link (addition to the contract) |

`GET /api/interviewers` and the interviewer responses also include `userId` (addition to the contract).

## For Kanak

- Keep the access token in memory only. When any call returns 401, call `POST /api/auth/refresh` once, then retry. Never run two refreshes at the same time.
- Send `credentials: 'include'` is not needed because the app and API share one origin (nginx and the Vite proxy).
- Two pages are needed: `/set-password?token=...` (interviewer invite and reset) and `/verify-email?token=...`.
- Error body: `{status, code, title, errors:[{field,message}]}`. Show `title`; use `code` for logic.

## Settings (.env)

`JWT_SECRET` (32+ characters), `SEED_ADMIN_EMAIL` and `SEED_ADMIN_PASSWORD` for the first HR login, `SEED_DEMO_USERS=true` with `SEED_DEMO_PASSWORD` for hr@noqs.test, interviewer@noqs.test and candidate@noqs.test. For the demo leave `REQUIRE_EMAIL_VERIFICATION=false`. Without `SPRING_MAIL_HOST` emails are written to the backend log, which is how you copy an invite link.

## Behaviour worth knowing

- Access token 15 minutes; refresh cookie 7 days, rotated on each use. A disabled user stays signed in until the access token expires (at most 15 minutes) but cannot refresh.
- Login, register and forgot-password allow 10 requests a minute per address (`RATE_LIMIT_PER_MINUTE`).
- Passwords: 10 to 72 bytes, BCrypt cost 12.
- Hibernate does not touch the schema (`ddl-auto: none`). Change tables only with new Flyway files.