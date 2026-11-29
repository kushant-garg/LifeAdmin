export function isIsoDate(value) {
  if (typeof value !== "string" || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const [year, month, day] = value.split("-").map(Number);
  const date = new Date(Date.UTC(year, month - 1, day));
  return date.getUTCFullYear() === year
    && date.getUTCMonth() === month - 1
    && date.getUTCDate() === day;
}

export function normalizeReminderDays(value) {
  if (!Array.isArray(value) || value.some((day) => !Number.isInteger(day) || day < 0 || day > 365)) {
    throw new TypeError("Reminder days must be whole numbers from 0 to 365.");
  }
  return [...new Set(value)].sort((a, b) => b - a);
}

export function nextDueDate(anchorDate, currentDueDate, recurrence) {
  if (!isIsoDate(anchorDate) || !isIsoDate(currentDueDate)) {
    throw new TypeError("A valid anchor date and current due date are required.");
  }
  const [anchorYear, anchorMonth, anchorDay] = anchorDate.split("-").map(Number);
  const [currentYear, currentMonth, currentDay] = currentDueDate.split("-").map(Number);
  if (Date.UTC(currentYear, currentMonth - 1, currentDay) < Date.UTC(anchorYear, anchorMonth - 1, anchorDay)) {
    throw new RangeError("Current due date cannot be before its recurrence anchor.");
  }

  if (recurrence === "weekly") {
    const elapsedWeeks = Math.floor(
      (Date.UTC(currentYear, currentMonth - 1, currentDay) - Date.UTC(anchorYear, anchorMonth - 1, anchorDay))
      / (7 * 24 * 60 * 60 * 1000),
    );
    return formatUtcDate(new Date(Date.UTC(anchorYear, anchorMonth - 1, anchorDay + (elapsedWeeks + 1) * 7)));
  }

  if (recurrence === "monthly") {
    const elapsedMonths = (currentYear - anchorYear) * 12 + currentMonth - anchorMonth;
    return anchoredDate(anchorYear, anchorMonth + elapsedMonths + 1, anchorDay);
  }

  if (recurrence === "yearly") {
    return anchoredDate(anchorYear + currentYear - anchorYear + 1, anchorMonth, anchorDay);
  }

  throw new TypeError(`Unsupported recurrence interval: ${recurrence}`);
}

function anchoredDate(year, month, day) {
  const firstOfMonth = new Date(Date.UTC(year, month - 1, 1));
  const lastDay = new Date(Date.UTC(firstOfMonth.getUTCFullYear(), firstOfMonth.getUTCMonth() + 1, 0)).getUTCDate();
  return formatUtcDate(new Date(Date.UTC(firstOfMonth.getUTCFullYear(), firstOfMonth.getUTCMonth(), Math.min(day, lastDay))));
}

function formatUtcDate(date) {
  return [
    date.getUTCFullYear().toString().padStart(4, "0"),
    (date.getUTCMonth() + 1).toString().padStart(2, "0"),
    date.getUTCDate().toString().padStart(2, "0"),
  ].join("-");
}
