# LifeAdmin demo (about 5 minutes)

Run it with dev mode email, so no real email is needed.

## Setup (once)
1. Copy `config.example.properties` to `config.properties` (leave `mail.mode=dev`).
2. Start the app: `mvn javafx:run` (or double-click `Run LifeAdmin.bat` in the shared zip).

## 1. Student signs up
1. **Create an account** -> email `asha@thapar.edu`, roll number `102203001` -> **Send code**.
2. The amber dev-mode note shows the 6-digit code. Type it in.
3. Choose a password (for example `secret123`) -> you land on the dashboard.

## 2. Chores and documents
1. **New chore** -> "Pay hostel mess fee", due next week, repeats monthly.
2. Drag `samples/sample_birth_certificate.png` onto the window -> **Scan whole page** ->
   pick the date of birth -> **Create chore** (a yearly Birthday chore appears).
3. Select a chore -> add checklist steps, tick one off, tick the chore done (a repeating chore reschedules).

## 3. Campus identity
1. **My profile** -> fill in name and hostel -> **Save changes**.
2. Drop `samples/sample_id_card.png` on the ID card area. OCR confirms the roll number matches.
3. **My campus QR** -> the QR appears with a 2-minute countdown. Take a screenshot of it (Win+Shift+S, save as PNG).

## 4. Guard scans the student
1. Log out (bottom left) -> log in as `guard.hostel@thapar.edu` with the password from `config.properties`.
2. **Load QR image** -> choose the screenshot -> big green **VALID** with Asha's details and ID card.
3. Type `hello` in the code box -> red **INVALID**. Wait 2 minutes and load the screenshot again -> **EXPIRED**.
4. **Scan history** shows every scan.

## Points to mention
- The QR holds only a random token, never personal data; it expires in 2 minutes.
- Passwords are PBKDF2 hashes; email codes are SHA-256 hashes; config with passwords is git-ignored.
- Students only see their own data; guards can't see chores or documents (checked in the service layer).
- 80 automated tests: `mvn test`.
