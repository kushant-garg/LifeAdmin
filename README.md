# LifeAdmin

LifeAdmin is a personal obligation, recurring chore, and reminder tracker with both a JavaFX desktop application and a modern cloud-hosted web application:
- **Frontend App**: [https://lifeadmin-web-peach.vercel.app](https://lifeadmin-web-peach.vercel.app)
- **Backend API**: [https://lifeadmin-backend.vercel.app](https://lifeadmin-backend.vercel.app)
- **Database**: PostgreSQL hosted on **Neon**.

---

## 1. Live Deployment

| Service | Live URL | Platform |
|---|---|---|
| **Frontend** | [https://lifeadmin-web-peach.vercel.app](https://lifeadmin-web-peach.vercel.app) | Vercel |
| **Backend API** | [https://lifeadmin-backend.vercel.app](https://lifeadmin-backend.vercel.app) (`/api/health`) | Vercel Serverless |
| **Database** | Neon Serverless PostgreSQL | Neon |

---

## 2. Logic Tests

Run the dependency-free reminder and recurrence tests from PowerShell:

```powershell
.\tests\run-tests.ps1
```

---

## 3. Run Locally

In PowerShell:

```powershell
Copy-Item api\.env.example api\.env
Copy-Item web\.env.example web\.env
```

1. In `api/.env`:
   - Set `DATABASE_URL` to your Neon PostgreSQL connection string.
   - Set `JWT_SECRET` to any secret string.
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
