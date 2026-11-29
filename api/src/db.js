import "dotenv/config";
import { Pool, neonConfig } from "@neondatabase/serverless";
import ws from "ws";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

neonConfig.webSocketConstructor = ws;

const connectionString = process.env.DATABASE_URL;

export const pool = new Pool({
  connectionString,
});

export async function query(text, params) {
  return pool.query(text, params);
}

export async function initDatabase() {
  try {
    const __dirname = path.dirname(fileURLToPath(import.meta.url));
    const schemaPath = path.resolve(__dirname, "../../schema.sql");
    if (fs.existsSync(schemaPath)) {
      const sql = fs.readFileSync(schemaPath, "utf-8");
      await pool.query(sql);
      console.log("Database schema synchronized with Neon PostgreSQL.");
    }
  } catch (error) {
    console.error("Warning: Automatic database initialization failed:", error.message);
  }
}
