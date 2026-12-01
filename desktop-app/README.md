# LifeAdmin – Personal Chore & Document Renewal Tracker

Java course project, Group 3C23 (Kush, Loveleen Singh, Sanvi).
Java + JavaFX (UI) + JDBC/SQLite (database) + Tess4J (OCR).

## Run

Needs JDK 21 or newer and Maven (`winget install Apache.Maven`). From this folder:

```
mvn javafx:run          # start the app
mvn test                # run the JUnit tests
mvn package             # build target/lifeadmin-1.0.0-all.jar  ->  java -jar target/lifeadmin-1.0.0-all.jar
```

The first build downloads JavaFX, the SQLite JDBC driver and Tess4J automatically.
Data is stored in `%USERPROFILE%\.lifeadmin` (database `lifeadmin.db` + `documents\` folder).

OCR uses the English data bundled with Tess4J. If the app says `eng.traineddata` is missing,
download it from https://github.com/tesseract-ocr/tessdata_fast and put it in `%USERPROFILE%\.lifeadmin\tessdata`.

## Setup: config.properties

Private settings live in `config.properties`, which is **git-ignored** so passwords never get committed.

1. Copy `config.example.properties` to `config.properties` (in this folder, or in `%USERPROFILE%\.lifeadmin`).
2. Set `college.email.domain` (students must sign up with this email domain).
3. Set the authority accounts (`authority.1.email`, `.password`, `.name`, ...). They are created on first
   run with the password stored as a PBKDF2 hash. Change the example passwords.
4. Leave `db.url` empty to use the built-in SQLite file.

Without a `config.properties` the app still runs, with defaults and no authority accounts.

### Email sign-up codes (Gmail SMTP)

Students verify their college email with a 6-digit code before choosing a password.

- **Dev mode (default)**: `mail.mode=dev`. No email is sent; the code is shown in the app. Use this for testing.
- **Real email**: turn on 2-Step Verification on the sending Gmail account, create an **app password** at
  https://myaccount.google.com/apppasswords, then set in `config.properties`:
  `mail.mode=smtp`, `mail.smtp.username=<gmail address>`, `mail.smtp.app.password=<16 characters>`.
  The app connects to `smtp.gmail.com:587` with STARTTLS.
- Code rules: only a SHA-256 hash is stored; it expires after 5 minutes, allows 5 tries, is deleted after use,
  and a new code can be requested after 60 seconds. Emails are sent on a background thread.

## Accounts and roles

- **STUDENT**: manages their own chores and documents. Every chore and document query is filtered by the
  logged-in student's id in the DAO layer, and the services check the role, so no student can see another's data.
- **AUTHORITY** (guards, wardens, staff): seeded from `config.properties`; cannot see chores or documents.
- The app opens on a **login screen** used by both roles. Students go to the dashboard; authorities go to the
  scan screen. **Log out** is at the bottom of the sidebar.
- **Sign up** (students only): college email + roll number -> 6-digit email code -> password. In dev mode the
  code is shown on screen.
- Chores made before accounts existed go to the first student who signs up on the PC.
- Database and email work runs on a background thread (`util/Background`), so the window never freezes.

## Campus identity

- **My profile** (students): name, hostel, mess card dates (Active/Expired), photo, and the college ID card
  (PNG/JPG/PDF, max 5 MB; the real file contents are checked; stored privately under a random name).
  OCR reads the roll number off the card and flags a mismatch.
- **My campus QR**: locked until the ID card is uploaded. The QR holds only a random 256-bit token (no personal
  data), works for 2 minutes (`qr.token.seconds`), refreshes itself, and making a new one cancels the old one.
  Only the token's SHA-256 hash is stored.
- **Scan student ID** (authorities only): webcam scanning (webcam-capture + ZXing), **Load QR image**, or type
  the code (USB barcode scanners work in that box). A big green **VALID** shows the student's photo, name, roll
  number, hostel, mess card status and uploaded ID card; expired, replaced, unknown or foreign codes show a red
  **INVALID/EXPIRED** and reveal nothing about anyone. Students can't scan (checked in the service layer).

## Layers (proposal section 7)

| Layer | Package | Classes |
|---|---|---|
| Presentation (JavaFX) | `com.lifeadmin.ui` | `AppNavigator`, `LoginView`, `SignupView`, `CodeInput`, `DashboardView`, `AuthorityHomeView`, `ChoreDialog`, `ScanDocumentDialog`, `DropZone`, `SidebarParts`, `AuthLayout`, `Styles`, `Icons`, `Alerts` |
| Business logic | `com.lifeadmin.service` | `ChoreService`, `DocumentService`, `UserService`, `OtpService`, `Session`, `DateExtractor`, `ChoreFilter` |
| Email | `com.lifeadmin.mail` | `MailSender`, `SmtpMailSender`, `DevMailSender`, `MailSenders` |
| OCR (Tess4J) | `com.lifeadmin.ocr` | `TesseractOcrEngine`, `DocumentImages` |
| Data access (JDBC) | `com.lifeadmin.dao` | `Database`, `ChoreDao`, `DocumentDao`, `UserDao`, `OtpDao` |
| Model | `com.lifeadmin.model` | `Chore`, `Document`, `User`, `Role`, `OtpCode`, `ChoreStatus`, `Recurrence`, `DocumentType` |
| Utilities | `com.lifeadmin.util` | `Config`, `PasswordHasher`, `Background` |

Entry point: `com.lifeadmin.Launcher`.

## Features

- Calm Windows 11 style design with a Settings-style sidebar, and a dark mode switch (remembered between runs)
- Dashboard with overdue / due-soon / active / completed cards, a chore list with tick circles, filters and search
- Drag and drop: drop a document anywhere on the window to scan it, or onto the New chore form / a chore's
  Documents area to attach it (a Browse button is always there too)
- Add, edit, delete chores by hand (title, category, due date, repeat, status, notes); no document needed
- Status: Pending → In progress → Completed; completing a repeating chore schedules the next one
- Attach any file to a chore (copied into LifeAdmin's document locker) and open it later
- Scan a document (image or PDF): drag a box around the date, OCR reads it, pick the date, a chore is created
  - Birth certificate → yearly birthday chore due on the next birthday
  - Insurance, loan EMI, ID document and other types also supported by keyword matching
- Reminder pop-up at start-up for anything overdue or due within 3 days
