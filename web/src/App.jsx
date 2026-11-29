import { useCallback, useEffect, useMemo, useState } from "react";
import {
  apiRequest,
  login,
  register,
  getCurrentUser,
  getStoredToken,
  clearStoredToken,
} from "./lib/api.js";

const CATEGORIES = ["Education", "Fees", "ID & documents", "Health", "Home", "Travel", "Finance", "Other"];
const REMINDER_OPTIONS = [30, 7, 1];

function localDateString(date = new Date()) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

function dueLabel(date) {
  const today = localDateString();
  if (date < today) return "Overdue";
  if (date === today) return "Due today";
  return `Due ${new Date(`${date}T00:00:00`).toLocaleDateString()}`;
}

function AuthForm({ onAuthSuccess }) {
  const [mode, setMode] = useState("signin");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  async function submit(event) {
    event.preventDefault();
    setError("");
    setMessage("");
    setBusy(true);
    try {
      if (mode === "signup") {
        const sessionData = await register(email, password);
        onAuthSuccess(sessionData);
      } else {
        const sessionData = await login(email, password);
        onAuthSuccess(sessionData);
      }
    } catch (requestError) {
      setError(requestError.message || "Could not sign in.");
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="auth-page">
      <section className="auth-card">
        <p className="eyebrow">PERSONAL ADMINISTRATION</p>
        <h1>LifeAdmin</h1>
        <p className="muted">Keep the small things from becoming big things.</p>
        <form className="stack" onSubmit={submit}>
          <label>
            Email
            <input autoComplete="email" type="email" value={email} onChange={(event) => setEmail(event.target.value)} required />
          </label>
          <label>
            Password
            <input autoComplete={mode === "signup" ? "new-password" : "current-password"} type="password" minLength={8} value={password} onChange={(event) => setPassword(event.target.value)} required />
          </label>
          {error && <p className="message error">{error}</p>}
          {message && <p className="message success">{message}</p>}
          <button className="button primary" disabled={busy} type="submit">
            {busy ? "Please wait..." : mode === "signup" ? "Create account" : "Sign in"}
          </button>
        </form>
        <button className="link-button" onClick={() => { setMode(mode === "signup" ? "signin" : "signup"); setError(""); setMessage(""); }}>
          {mode === "signup" ? "Already have an account? Sign in" : "New here? Create an account"}
        </button>
      </section>
    </main>
  );
}

function NewChoreForm({ onCreate, busy }) {
  const [title, setTitle] = useState("");
  const [dueDate, setDueDate] = useState(localDateString());
  const [category, setCategory] = useState("Other");
  const [recurrence, setRecurrence] = useState("none");
  const [reminders, setReminders] = useState(REMINDER_OPTIONS);

  function toggleReminder(days) {
    setReminders((current) => current.includes(days)
      ? current.filter((value) => value !== days)
      : [...current, days].sort((a, b) => b - a));
  }

  async function submit(event) {
    event.preventDefault();
    const created = await onCreate({ title, dueDate, category, recurrence, reminderDaysBefore: reminders });
    if (created) {
      setTitle("");
      setDueDate(localDateString());
      setCategory("Other");
      setRecurrence("none");
      setReminders(REMINDER_OPTIONS);
    }
  }

  return (
    <form className="form-card stack" onSubmit={submit}>
      <div>
        <p className="eyebrow">NEW OBLIGATION</p>
        <h2>Add something to remember</h2>
      </div>
      <label>
        Name
        <input maxLength={255} placeholder="e.g. Renew driving licence" value={title} onChange={(event) => setTitle(event.target.value)} required />
      </label>
      <div className="form-grid">
        <label>
          Due date
          <input type="date" value={dueDate} onChange={(event) => setDueDate(event.target.value)} required />
        </label>
        <label>
          Category
          <select value={category} onChange={(event) => setCategory(event.target.value)}>
            {CATEGORIES.map((item) => <option key={item}>{item}</option>)}
          </select>
        </label>
        <label>
          Repeat
          <select value={recurrence} onChange={(event) => setRecurrence(event.target.value)}>
            <option value="none">Does not repeat</option>
            <option value="weekly">Weekly</option>
            <option value="monthly">Monthly</option>
            <option value="yearly">Yearly</option>
          </select>
        </label>
      </div>
      <fieldset>
        <legend>Remind me</legend>
        <div className="reminder-options">
          {REMINDER_OPTIONS.map((days) => (
            <label className="check-option" key={days}>
              <input checked={reminders.includes(days)} onChange={() => toggleReminder(days)} type="checkbox" />
              {days} {days === 1 ? "day" : "days"} before
            </label>
          ))}
        </div>
        <p className="help-text">Reminders appear in the app when it is open. Missed reminders are shown the next time you sign in.</p>
      </fieldset>
      <button className="button primary" disabled={busy} type="submit">{busy ? "Saving..." : "Add obligation"}</button>
    </form>
  );
}

function Checklist({ chore, token, onError, onRefresh }) {
  const [title, setTitle] = useState("");
  const tasks = chore.chore_subtasks || [];

  async function addTask(event) {
    event.preventDefault();
    try {
      await apiRequest(`/api/chores/${chore.id}/subtasks`, token, {
        method: "POST",
        body: JSON.stringify({ title }),
      });
      setTitle("");
      await onRefresh();
    } catch (error) {
      onError(error.message);
    }
  }

  async function updateTask(task, changes) {
    try {
      if (changes.delete) {
        await apiRequest(`/api/chores/${chore.id}/subtasks/${task.id}`, token, { method: "DELETE" });
      } else {
        await apiRequest(`/api/chores/${chore.id}/subtasks/${task.id}`, token, {
          method: "PATCH",
          body: JSON.stringify({ isDone: changes.isDone }),
        });
      }
      await onRefresh();
    } catch (error) {
      onError(error.message);
    }
  }

  return (
    <div className="checklist">
      <form className="checklist-add" onSubmit={addTask}>
        <input maxLength={255} placeholder="Add a step" value={title} onChange={(event) => setTitle(event.target.value)} required />
        <button className="button secondary" type="submit">Add step</button>
      </form>
      {tasks.length === 0 && <p className="muted small">No steps yet.</p>}
      {tasks.map((task) => (
        <div className="checklist-item" key={task.id}>
          <label className={task.is_done ? "task-done" : ""}>
            <input checked={task.is_done} onChange={(event) => updateTask(task, { isDone: event.target.checked })} type="checkbox" />
            {task.title}
          </label>
          <button aria-label={`Remove ${task.title}`} className="icon-button" onClick={() => updateTask(task, { delete: true })} type="button">Remove</button>
        </div>
      ))}
    </div>
  );
}

function ChoreCard({ chore, token, onComplete, onDelete, onError, onRefresh }) {
  const [showChecklist, setShowChecklist] = useState(false);
  const steps = chore.chore_subtasks || [];
  const completedSteps = steps.filter((task) => task.is_done).length;
  const status = chore.is_done ? "Completed" : dueLabel(chore.due_date);

  return (
    <article className={`chore-card${chore.is_done ? " completed" : ""}`}>
      <div className="chore-main">
        <div className="chore-copy">
          <span className={`status${status === "Overdue" ? " overdue" : ""}`}>{status}</span>
          <h3>{chore.title}</h3>
          <p className="muted">{chore.category} · {new Date(`${chore.due_date}T00:00:00`).toLocaleDateString()}</p>
          <p className="small muted">
            {chore.recurrence === "none" ? "Does not repeat" : `Repeats ${chore.recurrence}`}
            {steps.length > 0 && ` · ${completedSteps}/${steps.length} steps done`}
          </p>
        </div>
        <div className="chore-actions">
          {!chore.is_done && <button className="button primary compact" onClick={() => onComplete(chore.id)}>Complete</button>}
          <button className="button secondary compact" onClick={() => setShowChecklist(!showChecklist)}>
            {showChecklist ? "Hide steps" : "Steps"}
          </button>
          <button className="button danger compact" onClick={() => onDelete(chore.id)}>Delete</button>
        </div>
      </div>
      {showChecklist && <Checklist chore={chore} token={token} onError={onError} onRefresh={onRefresh} />}
    </article>
  );
}

export default function App() {
  const [session, setSession] = useState(null);
  const [authLoading, setAuthLoading] = useState(true);
  const [chores, setChores] = useState([]);
  const [reminders, setReminders] = useState([]);
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [filter, setFilter] = useState("open");

  useEffect(() => {
    const token = getStoredToken();
    if (!token) {
      setAuthLoading(false);
      return;
    }

    getCurrentUser(token)
      .then((user) => {
        setSession({ user, access_token: token });
      })
      .catch(() => {
        clearStoredToken();
        setSession(null);
      })
      .finally(() => {
        setAuthLoading(false);
      });
  }, []);

  const refreshChores = useCallback(async () => {
    if (!session) return;
    const data = await apiRequest("/api/chores", session.access_token);
    setChores(data);
  }, [session]);

  const checkReminders = useCallback(async () => {
    if (!session) return;
    const today = localDateString();
    const data = await apiRequest(`/api/reminders?today=${today}`, session.access_token);
    setReminders((current) => {
      const byChore = new Map(current.map((item) => [item.chore_id, item]));
      for (const reminder of data) byChore.set(reminder.chore_id, reminder);
      return [...byChore.values()];
    });
  }, [session]);

  useEffect(() => {
    if (!session) {
      setChores([]);
      setReminders([]);
      setLoading(false);
      return undefined;
    }
    let active = true;
    setLoading(true);
    Promise.all([refreshChores(), checkReminders()])
      .catch((requestError) => { if (active) setError(requestError.message); })
      .finally(() => { if (active) setLoading(false); });
    const timer = window.setInterval(() => {
      checkReminders().catch((requestError) => { if (active) setError(requestError.message); });
    }, 60_000);
    return () => {
      active = false;
      window.clearInterval(timer);
    };
  }, [session, refreshChores, checkReminders]);

  const visibleChores = useMemo(() => chores.filter((chore) => (
    filter === "all" || (filter === "completed" ? chore.is_done : !chore.is_done)
  )), [chores, filter]);

  async function createChore(values) {
    setError("");
    setBusy(true);
    try {
      await apiRequest("/api/chores", session.access_token, {
        method: "POST",
        body: JSON.stringify(values),
      });
      await refreshChores();
      return true;
    } catch (requestError) {
      setError(requestError.message);
      return false;
    } finally {
      setBusy(false);
    }
  }

  async function completeChore(choreId) {
    setError("");
    try {
      await apiRequest(`/api/chores/${choreId}/complete`, session.access_token, { method: "POST" });
      await refreshChores();
    } catch (requestError) {
      setError(requestError.message);
    }
  }

  async function deleteChore(choreId) {
    if (!window.confirm("Delete this obligation and its checklist?")) return;
    setError("");
    try {
      await apiRequest(`/api/chores/${choreId}`, session.access_token, { method: "DELETE" });
      setChores((current) => current.filter((chore) => chore.id !== choreId));
    } catch (requestError) {
      setError(requestError.message);
    }
  }

  function signOut() {
    clearStoredToken();
    setSession(null);
    setChores([]);
    setReminders([]);
  }

  if (authLoading) return <main className="auth-page"><p className="muted">Loading LifeAdmin...</p></main>;
  if (!session) return <AuthForm onAuthSuccess={(sess) => setSession(sess)} />;

  return (
    <main className="app-shell">
      <header className="topbar">
        <a className="brand" href="/">LifeAdmin</a>
        <div className="account">
          <span>{session.user.email}</span>
          <button className="button secondary compact" onClick={signOut}>Sign out</button>
        </div>
      </header>

      <section className="welcome">
        <div>
          <p className="eyebrow">YOUR PERSONAL ADMIN</p>
          <h1>Keep life moving.</h1>
          <p className="muted">A clear view of the things you need to remember.</p>
        </div>
        <div className="summary">
          <div><strong>{chores.filter((chore) => !chore.is_done).length}</strong><span>Open</span></div>
          <div><strong>{chores.filter((chore) => !chore.is_done && chore.due_date < localDateString()).length}</strong><span>Overdue</span></div>
          <div><strong>{chores.filter((chore) => !chore.is_done && chore.due_date >= localDateString()).length}</strong><span>Upcoming</span></div>
        </div>
      </section>

      {error && <div className="message error" role="alert">{error}</div>}
      {reminders.length > 0 && (
        <aside className="reminder-banner" role="status">
          <div>
            <strong>Reminder{reminders.length === 1 ? "" : "s"} for you</strong>
            <ul>{reminders.map((item) => <li key={item.chore_id}>{item.title} — {dueLabel(item.due_date)}</li>)}</ul>
          </div>
          <button className="icon-button" onClick={() => setReminders([])}>Dismiss</button>
        </aside>
      )}

      <div className="content-grid">
        <NewChoreForm onCreate={createChore} busy={busy} />
        <section className="obligations">
          <div className="section-heading">
            <div>
              <p className="eyebrow">YOUR LIST</p>
              <h2>Obligations</h2>
            </div>
            <select aria-label="Filter obligations" value={filter} onChange={(event) => setFilter(event.target.value)}>
              <option value="open">Open</option>
              <option value="completed">Completed</option>
              <option value="all">Everything</option>
            </select>
          </div>
          {loading && <p className="muted">Loading obligations...</p>}
          {!loading && visibleChores.length === 0 && <div className="empty-state">Nothing here yet. Add an obligation to get started.</div>}
          <div className="chore-list">
            {visibleChores.map((chore) => (
              <ChoreCard
                chore={chore}
                key={chore.id}
                token={session.access_token}
                onComplete={completeChore}
                onDelete={deleteChore}
                onError={setError}
                onRefresh={refreshChores}
              />
            ))}
          </div>
        </section>
      </div>
      <footer>LifeAdmin · Your obligations are private to your account.</footer>
    </main>
  );
}
