import test from "node:test";
import assert from "node:assert/strict";
import { isIsoDate, nextDueDate, normalizeReminderDays } from "./dates.js";

test("validates real calendar dates", () => {
  assert.equal(isIsoDate("2028-02-29"), true);
  assert.equal(isIsoDate("2027-02-29"), false);
  assert.equal(isIsoDate("2027-2-09"), false);
});

test("keeps month-end recurrences anchored to the original day", () => {
  const anchor = "2025-01-31";
  const february = nextDueDate(anchor, anchor, "monthly");
  assert.equal(february, "2025-02-28");
  assert.equal(nextDueDate(anchor, february, "monthly"), "2025-03-31");
});

test("keeps leap-day annual recurrences anchored", () => {
  const anchor = "2024-02-29";
  const first = nextDueDate(anchor, anchor, "yearly");
  assert.equal(first, "2025-02-28");
  assert.equal(nextDueDate(anchor, first, "yearly"), "2026-02-28");
});

test("normalizes selected reminder days and rejects invalid values", () => {
  assert.deepEqual(normalizeReminderDays([1, 30, 7, 7]), [30, 7, 1]);
  assert.throws(() => normalizeReminderDays([-1]), /0 to 365/);
});
