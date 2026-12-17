# Approval Workflow Management System (Full-Stack)

A full-stack Approval Workflow application built with **Spring Boot (JWT + HttpOnly Cookies + CSRF Protection)**, **MongoDB Atlas**, and **React (Vite)**, deployed on Render.

---

## Live Deployments

* **Frontend UI:** `https://approval-workflow-frontend.onrender.com`
* **Backend REST API:** `https://approval-workflow-jwt-vh5b.onrender.com`
* **Swagger UI (API Docs):** `https://approval-workflow-jwt-vh5b.onrender.com/swagger-ui.html`

> **Note:** Both services run on Render's Free tier. If inactive for 15 minutes, the first request may take ~50 seconds while the server wakes up.

---

## Tech Stack

* **Backend:** Java 17+, Spring Boot, Spring Security, Spring Data MongoDB, JJWT, Springdoc OpenAPI
* **Frontend:** React, Vite, React Router, Axios
* **Database:** MongoDB Atlas (`approval_app`)
* **Authentication & Security:** Stateless JWT stored in `HttpOnly` cookie (`accessToken`) + `CookieCsrfTokenRepository` (`XSRF-TOKEN` cookie & `X-XSRF-TOKEN` header)

---

## Authentication & CSRF Flow

1. **Fetch CSRF Token:** Call `GET /api/auth/csrf` first. The server sets a readable `XSRF-TOKEN` cookie and returns the token in JSON.
2. **Echo CSRF Header:** For all state-changing requests (`POST`, `PUT`, `PATCH`, `DELETE`), send the header `X-XSRF-TOKEN: <token>`.
3. **Login:** Call `POST /api/auth/login` with credentials. The backend sets an `HttpOnly` cookie (`accessToken`), which the browser sends automatically on subsequent requests.

---

## API Endpoints Reference

### 1. Authentication (`/api/auth`)

| Method | Endpoint | Auth Required | CSRF Header | Description |
| :--- | :--- | :---: | :---: | :--- |
| `GET` | `/api/auth/csrf` | Public | No | Issues `XSRF-TOKEN` cookie and returns `{ headerName, token }`. |
| `POST` | `/api/auth/register` | Public | Yes | Registers a new user account (`USER` role by default). |
| `POST` | `/api/auth/login` | Public | Yes | Authenticates user and sets the `HttpOnly` `accessToken` cookie. |
| `POST` | `/api/auth/logout` | Authenticated | Yes | Clears the `accessToken` cookie (`Max-Age=0`). |

---

### 2. Users (`/api/users`)

| Method | Endpoint | Role / Access | CSRF Header | Description |
| :--- | :--- | :---: | :---: | :--- |
| `GET` | `/api/users/me` | Any Authenticated | No | Returns the currently logged-in user's profile. |
| `GET` | `/api/users` | `ADMIN` | No | Paginated list of all users (`?page=0&size=10`). |
| `GET` | `/api/users/{id}` | `ADMIN` | No | Retrieves details of a specific user by ID. |
| `PUT` | `/api/users/{id}` | `ADMIN` | Yes | Updates a user's name and email. |
| `PATCH` | `/api/users/{id}/active` | `ADMIN` | Yes | Activates or deactivates a user account (`{ "active": true/false }`). |

---

### 3. Approval Requests (`/api/requests`)

| Method | Endpoint | Role / Access | CSRF Header | Description |
| :--- | :--- | :---: | :---: | :--- |
| `GET` | `/api/requests` | Authenticated | No | Searches/filters requests (`status`, `priority`, `category`, `createdByUserId`, `assignedReviewerId`, `page`, `size`). |
| `GET` | `/api/requests/by-user/{userId}` | Authenticated | No | Lists requests created by a specific user. |
| `GET` | `/api/requests/{id}` | Authenticated | No | Retrieves full details, SLA info, decision, and audit history for a request. |
| `POST` | `/api/requests` | `USER` | Yes | Creates a new request in `DRAFT` status. |
| `PUT` | `/api/requests/{id}` | `USER` (Creator) | Yes | Edits an existing `DRAFT` request. |
| `DELETE` | `/api/requests/{id}` | `USER` (Creator) / `ADMIN` | Yes | Soft-deletes a `DRAFT` request. |
| `POST` | `/api/requests/{id}/submit` | `USER` (Creator) | Yes | Submits a `DRAFT` request (`PENDING`) and starts the SLA timer. |
| `POST` | `/api/requests/{id}/approve` | `REVIEWER` / `ADMIN` | Yes | Approves a `PENDING` or `ESCALATED` request (`{ "reason": "..." }`). |
| `POST` | `/api/requests/{id}/reject` | `REVIEWER` / `ADMIN` | Yes | Rejects a `PENDING` or `ESCALATED` request (`{ "reason": "..." }`). |
| `POST` | `/api/requests/{id}/escalate` | `REVIEWER` / `ADMIN` | Yes | Escalates an overdue `PENDING` request (`ESCALATED`) and marks SLA breached. |
| `PATCH` | `/api/requests/{id}/assign/{reviewerId}` | `ADMIN` | Yes | Assigns or reassigns a request to an active `REVIEWER`. |
| `POST` | `/api/requests/{id}/close` | `ADMIN` | Yes | Closes an `APPROVED` or `REJECTED` request. |
| `POST` | `/api/requests/{id}/archive` | `ADMIN` | Yes | Archives a `CLOSED` request (makes it read-only). |

---

## Sample Accounts (Seed Data)

Default password for sample accounts: `Password@123`

* **Admin:** `admin@approvalflow.test` (Priya)
* **Reviewer:** `ravi.reviewer@approvalflow.test` (Ravi), `meena.reviewer@approvalflow.test` (Meena)
* **User (Requester):** `asha@approvalflow.test` (Asha), `karthik@approvalflow.test` (Karthik), `divya@approvalflow.test` (Divya)

---

## Local Setup

### Backend (`5-SpringBoot-Approval-Workflow-Jwt`)
1. Create a `.env` file with `MONGODB_URI`, `JWT_SECRET`, `COOKIE_SECURE=false`, `COOKIE_SAME_SITE=Lax`, and `FRONTEND_ORIGIN=http://localhost:5173`.
2. Run `./mvnw spring-boot:run`.

### Frontend (`6-React-Approval-Workflow-Frontend`)
1. Create a `.env` file with `API_TARGET=http://localhost:8080` (or your Render backend URL).
2. Run `npm install && npm run dev`.
