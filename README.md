# LifeAdmin

LifeAdmin is a personal obligation, recurring chore, and reminder tracker with both a JavaFX desktop application and a modern serverless web application (React frontend + Express API on **Vercel** + **Neon PostgreSQL** database).

---

## 1. Logic Tests

Run the dependency-free reminder and recurrence tests from PowerShell:

```powershell
.\tests\run-tests.ps1
```

---

## 2. Web Application (React + Node.js + Neon PostgreSQL)

The web version consists of:
- **`web/`**: React + Vite single-page application.
- **`api/`**: Express API with native JWT authentication.
- **`schema.sql`**: PostgreSQL database schema and functions hosted on **Neon**.

### Run Locally

In PowerShell:

```powershell
Copy-Item api\.env.example api\.env
Copy-Item web\.env.example web\.env
```

1. In `api/.env`:
   - Set `DATABASE_URL` to your Neon PostgreSQL connection string.
   - Set `JWT_SECRET` to any secure secret string.
   - `PORT` defaults to `3000`.

2. In `web/.env`:
   - `VITE_API_BASE_URL=http://localhost:3000`.

3. Run API:
   ```powershell
   Set-Location api
   npm install
   npm test
   npm start
   ```

4. Run Frontend (in another terminal):
   ```powershell
   Set-Location web
   npm install
   npm run dev
   ```

Open `http://localhost:5173` in your browser.

---

## 3. 100% Free Deployment on Vercel (No Credit Card Required)

Both the React frontend and the Express backend run together on **Vercel** as a unified full-stack application connecting directly to **Neon PostgreSQL**.

1. Open **[vercel.com/new](https://vercel.com/new)** and sign in with GitHub.
2. Click **Import** next to `kushant-garg/LifeAdmin`.
3. In the project setup:
   - **Framework Preset**: `Other` (or leave default).
   - **Root Directory**: Leave as `./` (repository root).
   - **Build Command**: `npm run build` (automatic).
   - **Output Directory**: `web/dist` (automatic).
4. Under **Environment Variables**, add:
   - **`DATABASE_URL`**: Your Neon connection string:
     `postgresql://user:password@ep-your-project.us-east-2.aws.neon.tech/neondb?sslmode=require`
   - **`JWT_SECRET`**: Any secret string (e.g. `lifeadmin-jwt-production-secret-key-12345`).
5. Click **Deploy**.

Vercel will build the frontend, deploy the API serverless function, and give you your live URL (e.g. `https://lifeadmin.vercel.app`) with zero credit card required and zero CORS configuration!
