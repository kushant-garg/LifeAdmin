import "dotenv/config";
import { Pool, neonConfig } from "@neondatabase/serverless";
import ws from "ws";

neonConfig.webSocketConstructor = ws;

const connectionString = process.env.DATABASE_URL;

export const pool = new Pool({
  connectionString,
  max: 5,
  idleTimeoutMillis: 30000,
  connectionTimeoutMillis: 10000,
});

pool.on("error", (err) => {
  console.warn("Neon database pool idle warning:", err?.message || err);
});

export async function query(text, params) {
  try {
    return await pool.query(text, params);
  } catch (err) {
    const isReset = err && (
      err.message?.includes("closed") ||
      err.message?.includes("ECONNRESET") ||
      err.message?.includes("socket hang up") ||
      err.message?.includes("Connection terminated")
    );
    if (isReset) {
      console.warn("Retrying database query due to connection reset:", err.message);
      return await pool.query(text, params);
    }
    throw err;
  }
}
