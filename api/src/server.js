import "dotenv/config";
import cors from "cors";
import express from "express";
import jwt from "jsonwebtoken";
import bcrypt from "bcryptjs";
import { pool, query } from "./db.js";
import { isIsoDate, normalizeReminderDays } from "./domain/dates.js";

const JWT_SECRET = process.env.JWT_SECRET || "lifeadmin-dev-secret-change-in-production";

if (!process.env.DATABASE_URL) {
  console.warn("WARNING: DATABASE_URL is not set. Set DATABASE_URL to your Neon PostgreSQL connection string.");
}

const allowedOrigins = (process.env.ALLOWED_ORIGINS || "http://localhost:5173,http://127.0.0.1:5173")
  .split(",")
  .map((origin) => origin.trim())
  .filter(Boolean);

const app = express();

app.use(cors({
  origin(origin, callback) {
    if (!origin || allowedOrigins.includes(origin) || allowedOrigins.includes("*") || origin.endsWith(".vercel.app")) {
      return callback(null, true);
    }
    return callback(new Error("This website origin is not allowed."));
  },
  credentials: true,
  methods: ["GET", "POST", "PATCH", "DELETE", "OPTIONS"],
  allowedHeaders: ["Authorization", "Content-Type"],
}));

app.use(express.json({ limit: "100kb" }));

class HttpError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

function route(handler) {
  return (req, res, next) => Promise.resolve(handler(req, res, next)).catch(next);
}

function generateToken(user) {
  return jwt.sign({ id: user.id, email: user.email }, JWT_SECRET, { expiresIn: "30d" });
}

async function authenticate(req, res, next) {
  const authorization = req.get("authorization") || "";
  const token = authorization.startsWith("Bearer ") ? authorization.slice(7) : "";
  if (!token) return next(new HttpError(401, "Please sign in."));

  try {
    const payload = jwt.verify(token, JWT_SECRET);
    const { rows } = await query("select id, email from public.users where id = $1", [payload.id]);
    if (rows.length === 0) {
      return next(new HttpError(401, "User not found or session has expired."));
    }
    req.user = rows[0];
    return next();
  } catch (err) {
    return next(new HttpError(401, "Your session is invalid or has expired."));
  }
}

async function verifyOwnedChore(choreId, userId) {
  const { rows } = await query(
    "select id, user_id from public.chores where id = $1 and user_id = $2",
    [choreId, userId]
  );
  if (rows.length === 0) {
    throw new HttpError(404, "Obligation not found.");
  }
  return rows[0];
}

const apiRouter = express.Router();

// Health check
apiRouter.get("/health", (req, res) => res.json({ status: "ok" }));

// Auth: Sign Up
apiRouter.post("/auth/signup", route(async (req, res) => {
  const { email, password } = req.body || {};
  if (!email || typeof email !== "string" || !email.includes("@")) {
    throw new HttpError(400, "Please enter a valid email address.");
  }
  if (!password || typeof password !== "string" || password.length < 8) {
    throw new HttpError(400, "Password must be at least 8 characters long.");
  }

  const cleanEmail = email.trim().toLowerCase();
  const existing = await query("select id from public.users where lower(email) = $1", [cleanEmail]);
  if (existing.rows.length > 0) {
    throw new HttpError(400, "An account with this email address already exists.");
  }

  const passwordHash = await bcrypt.hash(password, 10);
  const result = await query(
    "insert into public.users (email, password_hash) values ($1, $2) returning id, email",
    [cleanEmail, passwordHash]
  );
  const user = result.rows[0];
  const token = generateToken(user);

  res.status(201).json({ token, user });
}));

// Auth: Sign In
apiRouter.post("/auth/signin", route(async (req, res) => {
  const { email, password } = req.body || {};
  if (!email || !password) {
    throw new HttpError(400, "Please enter your email and password.");
  }

  const cleanEmail = String(email).trim().toLowerCase();
  const result = await query(
    "select id, email, password_hash from public.users where lower(email) = $1",
    [cleanEmail]
  );

  if (result.rows.length === 0) {
    throw new HttpError(401, "Invalid email or password.");
  }

  const user = result.rows[0];
  const passwordValid = await bcrypt.compare(String(password), user.password_hash);
  if (!passwordValid) {
    throw new HttpError(401, "Invalid email or password.");
  }

  const token = generateToken(user);
  res.json({ token, user: { id: user.id, email: user.email } });
}));

// Auth: Get current session user
apiRouter.get("/auth/me", authenticate, (req, res) => {
  res.json({ user: req.user });
});

// Chores: List
apiRouter.get("/chores", authenticate, route(async (req, res) => {
  const { rows } = await query(`
    select
      c.id, c.user_id, c.title, to_char(c.due_date, 'YYYY-MM-DD') as due_date,
      c.category, c.is_done, c.recurrence, c.reminder_days_before,
      to_char(c.recurrence_anchor_date, 'YYYY-MM-DD') as recurrence_anchor_date,
      c.service, c.authority, c.portal_url,
      c.completed_at, c.created_at,
      coalesce(
        json_agg(
          json_build_object(
            'id', s.id,
            'chore_id', s.chore_id,
            'title', s.title,
            'is_done', s.is_done,
            'created_at', s.created_at
          ) order by s.created_at asc
        ) filter (where s.id is not null),
        '[]'::json
      ) as chore_subtasks
    from public.chores c
    left join public.chore_subtasks s on s.chore_id = c.id
    where c.user_id = $1
    group by c.id
    order by c.due_date asc;
  `, [req.user.id]);

  res.json(rows);
}));

// Chores: Create
apiRouter.post("/chores", authenticate, route(async (req, res) => {
  const body = req.body && typeof req.body === "object" ? req.body : {};
  const {
    title,
    dueDate,
    category = "Other",
    recurrence = "none",
    reminderDaysBefore = [30, 7, 1],
    service = null,
    authority = null,
    portalUrl = null,
  } = body;

  if (typeof title !== "string" || title.trim().length === 0 || title.trim().length > 255) {
    throw new HttpError(400, "Enter an obligation name of 1 to 255 characters.");
  }
  if (!isIsoDate(dueDate)) throw new HttpError(400, "Choose a valid due date.");
  if (!["none", "weekly", "monthly", "yearly"].includes(recurrence)) {
    throw new HttpError(400, "Choose a valid repeat schedule.");
  }
  if (typeof category !== "string" || category.length > 100) {
    throw new HttpError(400, "Choose a valid category.");
  }

  let reminders;
  try {
    reminders = normalizeReminderDays(reminderDaysBefore);
  } catch (error) {
    throw new HttpError(400, error.message);
  }

  const cleanService = typeof service === "string" ? service.trim().slice(0, 255) : null;
  const cleanAuthority = typeof authority === "string" ? authority.trim().slice(0, 255) : null;
  const cleanPortalUrl = typeof portalUrl === "string" ? portalUrl.trim().slice(0, 500) : null;

  const { rows } = await query(`
    insert into public.chores (
      user_id, title, due_date, category, recurrence,
      reminder_days_before, recurrence_anchor_date,
      service, authority, portal_url
    ) values ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10)
    returning
      id, user_id, title, to_char(due_date, 'YYYY-MM-DD') as due_date,
      category, is_done, recurrence, reminder_days_before,
      to_char(recurrence_anchor_date, 'YYYY-MM-DD') as recurrence_anchor_date,
      service, authority, portal_url,
      completed_at, created_at;
  `, [
    req.user.id,
    title.trim(),
    dueDate,
    category,
    recurrence,
    reminders,
    dueDate,
    cleanService,
    cleanAuthority,
    cleanPortalUrl,
  ]);

  const newChore = rows[0];
  newChore.chore_subtasks = [];
  res.status(201).json(newChore);
}));

// Chores: Complete (with automatic recurring advance)
apiRouter.post("/chores/:choreId/complete", authenticate, route(async (req, res) => {
  try {
    const { rows } = await query(
      "select public.complete_chore($1::uuid, $2::uuid) as result",
      [req.params.choreId, req.user.id]
    );
    res.json(rows[0].result);
  } catch (error) {
    if (error.message && error.message.includes("Obligation not found")) {
      throw new HttpError(404, "Obligation not found.");
    }
    throw error;
  }
}));

// Chores: Delete
apiRouter.delete("/chores/:choreId", authenticate, route(async (req, res) => {
  await query(
    "delete from public.chores where id = $1 and user_id = $2",
    [req.params.choreId, req.user.id]
  );
  res.status(204).end();
}));

// Subtasks: Create
apiRouter.post("/chores/:choreId/subtasks", authenticate, route(async (req, res) => {
  await verifyOwnedChore(req.params.choreId, req.user.id);
  const body = req.body && typeof req.body === "object" ? req.body : {};
  const title = typeof body.title === "string" ? body.title.trim() : "";
  if (!title || title.length > 255) throw new HttpError(400, "Enter a step name of 1 to 255 characters.");

  const { rows } = await query(
    "insert into public.chore_subtasks (chore_id, title) values ($1, $2) returning *",
    [req.params.choreId, title]
  );
  res.status(201).json(rows[0]);
}));

// Subtasks: Update status
apiRouter.patch("/chores/:choreId/subtasks/:subtaskId", authenticate, route(async (req, res) => {
  await verifyOwnedChore(req.params.choreId, req.user.id);
  const body = req.body && typeof req.body === "object" ? req.body : {};
  if (typeof body.isDone !== "boolean") throw new HttpError(400, "Choose whether this step is complete.");

  const { rows } = await query(
    "update public.chore_subtasks set is_done = $1 where id = $2 and chore_id = $3 returning *",
    [body.isDone, req.params.subtaskId, req.params.choreId]
  );
  if (rows.length === 0) throw new HttpError(404, "Checklist step not found.");
  res.json(rows[0]);
}));

// Subtasks: Delete
apiRouter.delete("/chores/:choreId/subtasks/:subtaskId", authenticate, route(async (req, res) => {
  await verifyOwnedChore(req.params.choreId, req.user.id);
  const { rows } = await query(
    "delete from public.chore_subtasks where id = $1 and chore_id = $2 returning id",
    [req.params.subtaskId, req.params.choreId]
  );
  if (rows.length === 0) throw new HttpError(404, "Checklist step not found.");
  res.status(204).end();
}));

// Reminders: Claim due reminders
apiRouter.get("/reminders", authenticate, route(async (req, res) => {
  const today = req.query.today || new Date().toISOString().slice(0, 10);
  if (!isIsoDate(today)) throw new HttpError(400, "A valid reminder-check date is required.");

  const { rows } = await query(
    "select chore_id, title, to_char(due_date, 'YYYY-MM-DD') as due_date, days_before from public.claim_due_reminders($1::uuid, $2::date)",
    [req.user.id, today]
  );

  const onePerChore = new Map(rows.map((reminder) => [reminder.chore_id, reminder]));
  res.json([...onePerChore.values()]);
}));

// Mount router under /api AND directly at root so both /api/* and /* are handled
app.use("/api", apiRouter);
app.use(apiRouter);

// Error handling middleware
app.use((error, req, res, next) => {
  if (res.headersSent) return next(error);
  if (error instanceof HttpError) return res.status(error.status).json({ error: error.message });
  if (error.type === "entity.parse.failed") return res.status(400).json({ error: "Request body must be valid JSON." });
  if (error.message === "This website origin is not allowed.") {
    return res.status(403).json({ error: error.message });
  }
  console.error("LifeAdmin API request failed:", error);
  return res.status(500).json({ error: "The request could not be completed. Please try again." });
});

const port = Number(process.env.PORT || 3000);

if (!process.env.VERCEL) {
  app.listen(port, "0.0.0.0", () => {
    console.log(`LifeAdmin API listening on port ${port}`);
  });
}

export default app;
