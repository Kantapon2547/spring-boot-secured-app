# 🍽️ Restaurant App — Secured Spring Boot + React

**Kantapon Hemmadhun — 6510545276**

A secured restaurant app built for **Software Development Security (01219325)** at Kasetsart University. The Spring Boot REST API uses JWT in an HttpOnly cookie and supports username/password login, sign-up, and **Google OAuth login**. The React (Vite) frontend consumes it.

---

## 📋 Tech Stack

| Layer | Technology |
|---|---|
| Backend | Java 25, Spring Boot 4.1.1, Spring Web MVC, Spring Security |
| Persistence | Spring Data JPA + Hibernate (database set via `.env`) |
| Auth | JWT (HttpOnly, Secure cookie), BCrypt, Google ID token verification (`google-api-client`) |
| Frontend | React, React Router, Axios, Vite (HTTPS via `vite-plugin-mkcert`) |
| Build Tool | Maven Wrapper (`mvnw`), npm |

---

## 🗂️ Project Structure

```
src/main/java/ku/restaurant/
├── controller/    # AuthenticationController, RestaurantController
├── dto/           # LoginRequest, SignupRequest, GoogleAuthRequest, ...
├── entity/        # User (with provider field), Restaurant
├── repository/    # Spring Data repositories
├── security/      # SecurityConfig, JwtUtil, JwtCookieAuthFilter, CORS, ...
└── service/       # UserService, RestaurantService

restaurant-frontend/
├── index.html                     # Loads Google Identity Services script
└── src/
    ├── api/axios.js
    ├── components/GoogleLoginButton.jsx
    └── pages/                     # Login, Register, Restaurant, RestaurantAdd
```

---

## ⚙️ Setup & Configuration

### 1. Create a Google OAuth Client ID

1. In [Google Cloud Console](https://console.cloud.google.com), create a project.
2. Configure the OAuth consent screen.
3. Create credentials → **OAuth client ID** → **Web application**.
4. Add `https://localhost:3001` under **Authorized JavaScript origins**.
5. Copy the Client ID (it can take a few minutes to take effect).

### 2. Backend environment variables

```bash
cp src/main/resources/.env.example src/main/resources/.env
```

Fill in `src/main/resources/.env`:

```properties
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/postgres
SPRING_DATASOURCE_USERNAME=your_db_user
SPRING_DATASOURCE_PASSWORD=your_db_password
JWT_SECRET=your_jwt_secret
DB_SECRET=16_or_32_character_key
GOOGLE_CLIENT_ID=YOUR_GOOGLE_CLIENT_ID.apps.googleusercontent.com
```

> The `dev` profile (`application-dev.properties`) sets the JDBC driver and Hibernate dialect. Make sure they match the database in `SPRING_DATASOURCE_URL`.

The backend runs over **HTTPS** (the auth cookie is `Secure`) using `keystore.p12` on the classpath. The keystore password defaults to `changeit`; override it with `SSL_KEYSTORE_PASSWORD`.

### 3. Run the backend

```bash
./mvnw spring-boot:run
```

Runs on **https://localhost:8443**. Only the origin `https://localhost:3001` is allowed by CORS.

### 4. Frontend environment variables

Create `restaurant-frontend/.env` (next to `package.json`):

```properties
VITE_GOOGLE_CLIENT_ID=YOUR_GOOGLE_CLIENT_ID.apps.googleusercontent.com
```

### 5. Run the frontend

```bash
cd restaurant-frontend
npm install
npm run dev
```

Open **https://localhost:3001/login**. Restart `npm run dev` after changing `.env`; Vite only reads it at startup.

---

## 🔐 Authentication Flow (Google OAuth)

```
[React] user clicks "Continue with Google"
   → Google returns an ID token (credential) to the frontend
[React] POST /api/auth/google { credential }
   → [Spring Boot] verifies the token with Google, finds or creates the user
     (email as username, provider = GOOGLE)
   → issues the usual JWT and sets it as an HttpOnly cookie
[React] later requests send the cookie automatically (e.g. /api/restaurants)
```

The Google token is never stored on the client; both login methods share the same JWT cookie.

---

## 🔌 API Endpoints

### Authentication — `/api/auth` (public)

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/auth/signup` | Register a new user |
| `POST` | `/api/auth/login` | Login with username/password |
| `POST` | `/api/auth/google` | Login with Google ID token |
| `GET` | `/api/auth/me` | Current authenticated user |
| `POST` | `/api/auth/logout` | Logout (clear cookie) |

### Restaurants — `/api`

| Method | Endpoint | Access |
|---|---|---|
| `GET` | `/api/restaurants`, `/{id}`, `/name/{name}`, `/location/{location}` | `ROLE_USER`, `ROLE_ADMIN` |
| `POST` | `/api/restaurants` | `ROLE_ADMIN` |
| `PUT` | `/api/restaurants` | `ROLE_ADMIN` |
| `DELETE` | `/api/restaurants/{id}` | `ROLE_ADMIN` |

New Google users are created with `ROLE_USER`.

---

## 🧪 Running Tests

```bash
./mvnw test
```

---

## 📝 Notes

- `.env` files are **git-ignored**; never commit credentials or the Client ID secret.
- Use `.env.example` as the template for other developers.
- Use Firefox if Google Sign-In has trouble on `https://localhost:3001`; accept the self-signed certificate warning.
- Lab progress: Lab 7 and Lab 8 screenshots are in `screenshots/`; Lab 9 adds Google OAuth login.
