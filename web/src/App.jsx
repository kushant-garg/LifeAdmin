import { useCallback, useEffect, useMemo, useState } from "react";
import {
  apiRequest,
  login,
  register,
  getCurrentUser,
  getStoredToken,
  clearStoredToken,
} from "./lib/api.js";

const CATEGORIES = [
  "Education",
  "Fees",
  "ID & documents",
  "Health",
  "Home",
  "Travel",
  "Finance",
  "Other",
];

const RECURRENCE_OPTIONS = [
  { value: "none", label: "Does not repeat" },
  { value: "weekly", label: "Weekly" },
  { value: "monthly", label: "Monthly" },
  { value: "yearly", label: "Yearly" },
];

function localDateString(date = new Date()) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, "0");
  const day = String(date.getDate()).padStart(2, "0");
  return `${year}-${month}-${day}`;
}

function datePlusDays(days, fromDate = new Date()) {
  const result = new Date(fromDate);
  result.setDate(result.getDate() + days);
  return localDateString(result);
}

function formatDueDate(isoString) {
  if (!isoString) return "—";
  try {
    const parts = isoString.split("-");
    const d = new Date(Number(parts[0]), Number(parts[1]) - 1, Number(parts[2]));
    return d.toLocaleDateString("en-US", {
      weekday: "short",
      month: "short",
      day: "numeric",
      year: "numeric",
    });
  } catch {
    return isoString;
  }
}

function formatRecurrence(recurrence) {
  switch (recurrence) {
    case "yearly":
      return "Every 1 years";
    case "monthly":
      return "Monthly";
    case "weekly":
      return "Weekly";
    case "none":
    default:
      return "Does not repeat";
  }
}

function formatServiceAuthority(service, authority) {
  const s = service?.trim();
  const a = authority?.trim();
  if (s && a) return `${s} - ${a}`;
  if (s) return s;
  if (a) return a;
  return "—";
}

function AuthForm({ onAuthSuccess }) {
  const [mode, setMode] = useState("signin");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  async function submit(event) {
    event.preventDefault();
    setError("");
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
            <input
              autoComplete="email"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@example.com"
              required
            />
          </label>
          <label>
            Password
            <input
              autoComplete={mode === "signup" ? "new-password" : "current-password"}
              type="password"
              minLength={8}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="••••••••"
              required
            />
          </label>
          {error && <div className="message error">{error}</div>}
          <button className="button primary" disabled={busy} type="submit">
            {busy ? "Please wait..." : mode === "signup" ? "Create account" : "Sign in"}
          </button>
        </form>
        <button
          className="link-button"
          type="button"
          onClick={() => {
            setMode(mode === "signup" ? "signin" : "signup");
            setError("");
          }}
        >
          {mode === "signup"
            ? "Already have an account? Sign in"
            : "Don't have an account? Create one"}
        </button>
      </section>
    </main>
  );
}

function NewObligationModal({ isOpen, onClose, onCreate, busy }) {
  const [title, setTitle] = useState("");
  const [category, setCategory] = useState("Education");
  const [dueDate, setDueDate] = useState(localDateString());
  const [recurrence, setRecurrence] = useState("none");
  const [service, setService] = useState("");
  const [authority, setAuthority] = useState("");
  const [portalUrl, setPortalUrl] = useState("");
  const [reminders, setReminders] = useState([30, 7, 1]);
  const [fileAttached, setFileAttached] = useState(null);

  if (!isOpen) return null;

  function toggleReminder(days) {
    setReminders((curr) =>
      curr.includes(days) ? curr.filter((d) => d !== days) : [...curr, days].sort((a, b) => b - a)
    );
  }

  async function handleSubmit(event) {
    event.preventDefault();
    const created = await onCreate({
      title,
      category,
      dueDate,
      recurrence,
      service,
      authority,
      portalUrl,
      reminderDaysBefore: reminders,
    });
    if (created) {
      setTitle("");
      setService("");
      setAuthority("");
      setPortalUrl("");
      setFileAttached(null);
      onClose();
    }
  }

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-dialog" onClick={(e) => e.stopPropagation()}>
        <div className="modal-titlebar">
          <span>New obligation</span>
          <button className="modal-close-btn" type="button" onClick={onClose}>
            ×
          </button>
        </div>

        <div className="modal-banner">Build a reminder that works for you</div>

        <form onSubmit={handleSubmit} className="modal-body">
          <div className="modal-section-header">
            <h4>OBLIGATION DETAILS</h4>
            <p>Add the essentials now. You can always refine this later.</p>
          </div>

          <div className="form-row">
            <label>Name</label>
            <input
              type="text"
              required
              placeholder="e.g. Renew driving licence"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
            />
          </div>

          <div className="form-row">
            <label>Category</label>
            <select value={category} onChange={(e) => setCategory(e.target.value)}>
              {CATEGORIES.map((cat) => (
                <option key={cat} value={cat}>
                  {cat}
                </option>
              ))}
            </select>
          </div>

          <div className="form-row">
            <label>Due date</label>
            <input
              type="date"
              required
              value={dueDate}
              onChange={(e) => setDueDate(e.target.value)}
            />
          </div>

          <div className="form-row">
            <label>Repeat</label>
            <div className="repeat-row">
              <select value={recurrence} onChange={(e) => setRecurrence(e.target.value)}>
                {RECURRENCE_OPTIONS.map((opt) => (
                  <option key={opt.value} value={opt.value}>
                    {opt.label}
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div className="form-row">
            <label>Service</label>
            <input
              type="text"
              placeholder="e.g. Driving licence renewal"
              value={service}
              onChange={(e) => setService(e.target.value)}
            />
          </div>

          <div className="form-row">
            <label>Authority</label>
            <input
              type="text"
              placeholder="e.g. RTO / College office"
              value={authority}
              onChange={(e) => setAuthority(e.target.value)}
            />
          </div>

          <div className="form-row">
            <label>Official portal</label>
            <input
              type="url"
              placeholder="https://..."
              value={portalUrl}
              onChange={(e) => setPortalUrl(e.target.value)}
            />
          </div>

          <div className="form-row">
            <label>Supporting file</label>
            <div className="file-input-wrapper">
              <input
                type="file"
                id="modal-file-input"
                style={{ display: "none" }}
                onChange={(e) => setFileAttached(e.target.files?.[0]?.name || null)}
              />
              <button
                type="button"
                className="choose-file-btn"
                onClick={() => document.getElementById("modal-file-input")?.click()}
              >
                Choose file
              </button>
              <span className="file-name-text">
                {fileAttached || "Optional PDF or image"}
              </span>
            </div>
          </div>

          <div className="modal-reminders">
            <label className="reminders-label">Remind me before due:</label>
            <div className="reminders-checkboxes">
              {[30, 7, 1].map((days) => (
                <label key={days} className="remind-chk">
                  <input
                    type="checkbox"
                    checked={reminders.includes(days)}
                    onChange={() => toggleReminder(days)}
                  />
                  {days} {days === 1 ? "day" : "days"} before
                </label>
              ))}
            </div>
          </div>

          <div className="modal-actions">
            <button className="button primary" type="submit" disabled={busy}>
              {busy ? "Saving..." : "Add obligation"}
            </button>
            <button
              className="button cancel-btn"
              type="button"
              onClick={onClose}
              disabled={busy}
            >
              Cancel
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

export default function App() {
  const [session, setSession] = useState(null);
  const [bootstrapped, setBootstrapped] = useState(false);
  const [chores, setChores] = useState([]);
  const [activeTab, setActiveTab] = useState("overview");
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [actionError, setActionError] = useState("");

  const refreshChores = useCallback(async (token) => {
    try {
      const data = await apiRequest("/api/chores", token);
      setChores(data || []);
    } catch (err) {
      console.error("Failed to load obligations:", err);
      setActionError(err.message || "Failed to load obligations.");
    }
  }, []);

  useEffect(() => {
    async function initSession() {
      const storedToken = getStoredToken();
      if (!storedToken) {
        setBootstrapped(true);
        return;
      }
      try {
        const user = await getCurrentUser(storedToken);
        setSession({ user, access_token: storedToken });
        await refreshChores(storedToken);
      } catch (err) {
        clearStoredToken();
        setSession(null);
      } finally {
        setBootstrapped(true);
      }
    }
    initSession();
  }, [refreshChores]);

  function handleAuthSuccess(sessionData) {
    setSession(sessionData);
    refreshChores(sessionData.access_token);
  }

  function handleSignOut() {
    clearStoredToken();
    setSession(null);
    setChores([]);
  }

  async function handleCreateObligation(data) {
    if (!session?.access_token) return false;
    setBusy(true);
    setActionError("");
    try {
      await apiRequest("/api/chores", session.access_token, {
        method: "POST",
        body: JSON.stringify(data),
      });
      await refreshChores(session.access_token);
      return true;
    } catch (err) {
      setActionError(err.message || "Could not add obligation.");
      return false;
    } finally {
      setBusy(false);
    }
  }

  async function handleCompleteObligation(choreId) {
    if (!session?.access_token) return;
    try {
      await apiRequest(`/api/chores/${choreId}/complete`, session.access_token, {
        method: "POST",
      });
      await refreshChores(session.access_token);
    } catch (err) {
      setActionError(err.message || "Could not complete obligation.");
    }
  }

  async function handleDeleteObligation(choreId) {
    if (!session?.access_token) return;
    if (!confirm("Are you sure you want to delete this obligation?")) return;
    try {
      await apiRequest(`/api/chores/${choreId}`, session.access_token, {
        method: "DELETE",
      });
      await refreshChores(session.access_token);
    } catch (err) {
      setActionError(err.message || "Could not delete obligation.");
    }
  }

  const today = localDateString();
  const next30DaysDate = datePlusDays(30);

  const openChores = useMemo(() => {
    return chores.filter((c) => !c.is_done);
  }, [chores]);

  const overdueChores = useMemo(() => {
    return openChores.filter((c) => c.due_date < today);
  }, [openChores, today]);

  const dueSoonChores = useMemo(() => {
    return openChores.filter(
      (c) => c.due_date >= today && c.due_date <= next30DaysDate
    );
  }, [openChores, today, next30DaysDate]);

  const completedChores = useMemo(() => {
    return chores.filter((c) => c.is_done);
  }, [chores]);

  const displayedChores = useMemo(() => {
    switch (activeTab) {
      case "due_soon":
        return dueSoonChores;
      case "overdue":
        return overdueChores;
      case "completed":
        return completedChores;
      case "overview":
      default:
        return openChores;
    }
  }, [activeTab, openChores, dueSoonChores, overdueChores, completedChores]);

  if (!bootstrapped) {
    return (
      <div className="auth-page">
        <p className="muted">Loading LifeAdmin...</p>
      </div>
    );
  }

  if (!session) {
    return <AuthForm onAuthSuccess={handleAuthSuccess} />;
  }

  return (
    <div className="desktop-layout">
      {/* Top Header */}
      <header className="desktop-header">
        <div className="header-brand-group">
          <div className="header-title">
            LifeAdmin <span className="header-divider">|</span>{" "}
            <span className="header-subtitle-tag">PERSONAL ADMIN</span>
          </div>
          <p className="header-description">
            A considered place for the details that keep life moving.
          </p>
        </div>
        <div className="header-actions">
          <button className="signout-btn" onClick={handleSignOut} title="Sign out of LifeAdmin">
            Sign out
          </button>
        </div>
      </header>

      <div className="desktop-workspace">
        {/* Left Sidebar */}
        <aside className="desktop-sidebar">
          <div className="sidebar-section-title">Personal admin</div>
          <nav className="sidebar-nav">
            <button
              className={`sidebar-tab ${activeTab === "overview" ? "active" : ""}`}
              onClick={() => setActiveTab("overview")}
            >
              <span className="tab-icon">⌂</span>
              <span>Overview</span>
            </button>
            <button
              className={`sidebar-tab ${activeTab === "due_soon" ? "active" : ""}`}
              onClick={() => setActiveTab("due_soon")}
            >
              <span className="tab-icon">⏱</span>
              <span>Due soon</span>
            </button>
            <button
              className={`sidebar-tab ${activeTab === "overdue" ? "active" : ""}`}
              onClick={() => setActiveTab("overdue")}
            >
              <span className="tab-icon">!</span>
              <span>Overdue</span>
            </button>
            <button
              className={`sidebar-tab ${activeTab === "completed" ? "active" : ""}`}
              onClick={() => setActiveTab("completed")}
            >
              <span className="tab-icon">✓</span>
              <span>Completed</span>
            </button>
          </nav>

          <div className="sidebar-new-btn-wrapper">
            <button
              className="sidebar-new-btn"
              onClick={() => setIsModalOpen(true)}
            >
              + New obligation
            </button>
          </div>
        </aside>

        {/* Main Content Area */}
        <main className="desktop-main">
          {actionError && (
            <div className="action-error-banner">
              {actionError}
              <button onClick={() => setActionError("")}>×</button>
            </div>
          )}

          {/* Metric Summary Cards */}
          <section className="metrics-row">
            <div className="metric-card metric-open" onClick={() => setActiveTab("overview")}>
              <div className="metric-header">
                <span>OPEN</span>
                <span className="metric-arrow">→</span>
              </div>
              <div className="metric-count">{openChores.length}</div>
              <div className="metric-footer">things to act on</div>
            </div>

            <div className="metric-card metric-due-soon" onClick={() => setActiveTab("due_soon")}>
              <div className="metric-header">
                <span>NEXT 30 DAYS</span>
                <span className="metric-icon">⏱</span>
              </div>
              <div className="metric-count">{dueSoonChores.length}</div>
              <div className="metric-footer">approaching</div>
            </div>

            <div className="metric-card metric-overdue" onClick={() => setActiveTab("overdue")}>
              <div className="metric-header">
                <span>OVERDUE</span>
                <span className="metric-alert-icon">!</span>
              </div>
              <div className="metric-count">{overdueChores.length}</div>
              <div className="metric-footer">needs attention</div>
            </div>
          </section>

          {/* Overdue Alert Banner */}
          {overdueChores.length > 0 && (
            <div className="overdue-alert-banner">
              <span className="alert-bang">!</span>
              <span>
                You have {overdueChores.length} overdue obligation
                {overdueChores.length === 1 ? "" : "s"} that needs attention.
              </span>
            </div>
          )}

          {/* Data Grid Table */}
          <section className="table-container">
            {displayedChores.length === 0 ? (
              <div className="empty-state-view">
                {activeTab === "due_soon" && (
                  <p className="empty-state-message">
                    Nothing urgent yet — add an obligation to get started.
                  </p>
                )}
                {activeTab === "overdue" && (
                  <p className="empty-state-message">
                    No overdue obligations — all clear!
                  </p>
                )}
                {activeTab === "completed" && (
                  <p className="empty-state-message">
                    No completed obligations yet.
                  </p>
                )}
                {activeTab === "overview" && (
                  <p className="empty-state-message">
                    No obligations yet — click "+ New obligation" to get started.
                  </p>
                )}
              </div>
            ) : (
              <table className="desktop-table">
                <thead>
                  <tr>
                    <th className="col-obligation">OBLIGATION</th>
                    <th className="col-category">CATEGORY</th>
                    <th className="col-service">SERVICE / AUTHORITY</th>
                    <th className="col-due">DUE DATE</th>
                    <th className="col-repeats">REPEATS</th>
                    <th className="col-status">STATUS</th>
                    <th className="col-actions">ACTIONS</th>
                  </tr>
                </thead>
                <tbody>
                  {displayedChores.map((chore) => {
                    const isOverdue = !chore.is_done && chore.due_date < today;
                    return (
                      <tr key={chore.id} className={chore.is_done ? "row-done" : ""}>
                        <td className="col-obligation">
                          <span className="obligation-title">{chore.title}</span>
                        </td>
                        <td className="col-category">{chore.category || "Other"}</td>
                        <td className="col-service">
                          {formatServiceAuthority(chore.service, chore.authority)}
                        </td>
                        <td className={`col-due ${isOverdue ? "text-overdue" : ""}`}>
                          {formatDueDate(chore.due_date)}
                        </td>
                        <td className="col-repeats">
                          {formatRecurrence(chore.recurrence)}
                        </td>
                        <td className="col-status">
                          {chore.is_done ? (
                            <span className="status-label status-completed">Completed</span>
                          ) : isOverdue ? (
                            <span className="status-label status-overdue">Overdue</span>
                          ) : (
                            <span className="status-label status-open">Open</span>
                          )}
                        </td>
                        <td className="col-actions">
                          <div className="action-btn-group">
                            {!chore.is_done && (
                              <button
                                className="row-action-btn complete-btn"
                                onClick={() => handleCompleteObligation(chore.id)}
                                title="Mark as completed"
                              >
                                Complete
                              </button>
                            )}
                            {chore.portal_url && (
                              <a
                                href={chore.portal_url}
                                target="_blank"
                                rel="noreferrer"
                                className="row-action-btn portal-btn"
                                title="Open official portal"
                              >
                                Portal
                              </a>
                            )}
                            <button
                              className="row-action-btn delete-btn"
                              onClick={() => handleDeleteObligation(chore.id)}
                              title="Delete obligation"
                            >
                              Delete
                            </button>
                          </div>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            )}
          </section>
        </main>
      </div>

      {/* New Obligation Modal */}
      <NewObligationModal
        isOpen={isModalOpen}
        onClose={() => setIsModalOpen(false)}
        onCreate={handleCreateObligation}
        busy={busy}
      />
    </div>
  );
}
