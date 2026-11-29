# LifeAdmin

LifeAdmin is a personal obligation, recurring chore, and reminder tracker with both a JavaFX desktop application and a modern cloud-hosted web application:
- **Backend API (`api/`)**: Express API with native JWT authentication deployed on **Vercel** (or Render).
- **Frontend App (`web/`)**: React + Vite single-page application deployed on **Vercel**.
- **Database (`schema.sql`)**: PostgreSQL database hosted on **Neon**.

---

## 1. Logic Tests

Run the dependency-free reminder and recurrence tests from PowerShell:

```powershell
.\tests\run-tests.ps1
```

---

## 2. Run Locally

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

---

## 3. 100% Free Deployment on Vercel (No Credit Card Required)

Deploy both the backend and frontend as two independent services on Vercel from this repository.

### Step 1: Deploy Backend (`lifeadmin-backend`)

1. Open **[vercel.com/new](https://vercel.com/new)** and click **Import** next to `kushant-garg/LifeAdmin`.
2. In the project settings:
   - **Project Name**: `lifeadmin-backend` (or your choice).
   - **Root Directory**: Click **Edit** and choose **`api`**.
3. Under **Environment Variables**, add:
   - **`DATABASE_URL`**: Your Neon PostgreSQL connection string.
   - **`JWT_SECRET`**: Any secure secret string.
4. Click **Deploy**.
5. Once deployed, copy your backend URL (e.g. `https://lifeadmin-backend.vercel.app`).
   - You can verify by opening `https://<your-backend-url>/api/health` -> `{"status":"ok"}`.

### Step 2: Deploy Frontend (`lifeadmin-frontend`)

1. Go back to **[vercel.com/new](https://vercel.com/new)** and click **Import** next to `kushant-garg/LifeAdmin` again.
2. In the project settings:
   - **Project Name**: `lifeadmin-web` (or your choice).
   - **Root Directory**: Click **Edit** and choose **`web`**.
3. Under **Environment Variables**, add:
   - **`VITE_API_BASE_URL`**: Your backend URL from Step 1 (e.g. `https://lifeadmin-backend.vercel.app` without a trailing slash).
4. Click **Deploy**.
5. Open your live frontend URL!
