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

## Layers (proposal section 7)

| Layer | Package | Classes |
|---|---|---|
| Presentation (JavaFX) | `com.lifeadmin.ui` | `DashboardView`, `ChoreDialog`, `ScanDocumentDialog`, `DropZone`, `Styles`, `Icons`, `Alerts` |
| Business logic | `com.lifeadmin.service` | `ChoreService`, `DocumentService`, `DateExtractor`, `ChoreFilter` |
| OCR (Tess4J) | `com.lifeadmin.ocr` | `TesseractOcrEngine`, `DocumentImages` |
| Data access (JDBC) | `com.lifeadmin.db` | `Database`, `ChoreDao`, `DocumentDao` |
| Model | `com.lifeadmin.model` | `Chore`, `Document`, `ChoreStatus`, `Recurrence`, `DocumentType` |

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
