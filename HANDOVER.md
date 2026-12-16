# ZMR Rent: knowledge transfer and handover

For ZMR Mobility, and for whoever maintains the app next. Written at the end of the internship
that built it, on 15 December 2026. It follows ZMR's handover checklist: code, services and
accounts, secrets, documentation, feature status, and bugs.

## 1. The two apps

| | Version 1: ZMR Rent Local | Version 2: ZMR Rent Cloud |
|---|---|---|
| Status | **Released, 1.0.0.** Ready to use. Version 1.1.0 (vehicle returns and payment corrections) is in the code, ready to build | **Built and tested on a test server.** Not yet online |
| Where the data lives | On each phone only | On a Supabase server in India; phones keep a copy |
| Logins | Invite link sent by a manager, then a 4-digit PIN | Email and password, created by a manager in the app |
| Reports | Excel files sent up by WhatsApp or email | Live on the server; Excel export for anyone who wants a file |
| Who sees what | Each phone sees what was entered on it | Each city sees its own customers; upper management sees all |
| Running cost | Nothing | About US $25 a month for the server |
| Code | Repository `ZMR-mobility-worker-website-app` | Repository `ZMR-rent-cloud` (app and server) |
| Package name | `com.zmr.rent` | `com.zmr.rent.cloud` (both can be on one phone) |

Both apps let staff register a customer and vehicle, attach six documents, take the ₹2,000
deposit and ₹1,400 advance by UPI QR code, bank transfer or cash, record weekly rent, see who is
past due, and work in English, Hindi, Tamil or Kannada.

**Tech stack (both):** Android app in Kotlin 2.4 with Jetpack Compose (Material 3), Room
(SQLite) on the phone, Gradle 9.8 with Android Gradle Plugin 9.3, Android 8.0 or newer.
**Version 2 adds:** Supabase (PostgreSQL 17, Auth, Storage, one Edge Function in TypeScript),
and WorkManager for background sync. There is no web front end and no separate admin panel.

## 2. Source code and GitHub

| Repository | What it holds | Default branch | Other branches | Tags |
|---|---|---|---|---|
| `ZMR-mobility-worker-website-app` | Version 1: Android app, invite page source, docs | `main` | `feature/rent-tracker-v0.1`: fully merged into `main`, can be deleted | `v1.0.0`, `v1.0-handover`, `v1.1-handover` (latest) |
| `ZMR-rent-cloud` | Version 2: Android app and the server (`supabase/` folder) | `main` | none | `v2.0-handover` |
| `zmr-rent` (public) | The static web page invite links open, on GitHub Pages. Holds no personal data | `main` | none | |

- Today the repositories are under the intern's GitHub account (`spencer2234`), all with full
  history. They are being transferred to the **ZMR-Mobility** organisation (section 9); GitHub
  keeps redirecting the old addresses afterwards.
- There is no unfinished or experimental work on any branch. Everything is on `main`.
- No private packages and no git submodules. Every library comes from Google's and Maven's
  public repositories, with versions in `gradle/libs.versions.toml`.
- GitHub Actions runs lint, the unit tests and a debug build on every pull request
  (`.github/workflows/android.yml`), free.

### Build and run

Install [Android Studio](https://developer.android.com/studio), open the repository folder and
press **Run**. From a terminal:

| Command | What it does |
|---|---|
| `./gradlew testDebugUnitTest` | Unit tests (115 in Version 1, 99 in Version 2), no phone needed |
| `./gradlew lintDebug` | Android lint |
| `./gradlew installDebug` | Install a test build on the running emulator or phone |
| `./gradlew assembleRelease` | Signed APK to send out (needs `keystore.properties`) |
| `npm install`, then `npm run db:start` / `db:reset` / `db:test` / `db:stop` | Version 2 only: run the server on your computer with Docker Desktop, load test data, run the 21 database tests, stop it |

Step-by-step setup from a fresh computer: Version 1 [README.md](README.md); Version 2
`ZMR-rent-cloud/docs/server-setup.md`.

## 3. Services, accounts and billing

| Service | Used for | Account today | Plan and cost | What to do |
|---|---|---|---|---|
| GitHub | Code for both versions, and CI | Intern's personal account | Free | Transfer the three repositories to the ZMR-Mobility organisation |
| GitHub Pages | The invite page for Version 1 | Intern's account (`zmr-rent` repository) | Free | Moves with the `zmr-rent` repository. Its address changes, so update **Invite page link** in Company settings afterwards |
| Google Drive | Hosting the Version 1 APK download | Intern's Google account | Free | Upload the APK to a ZMR Drive and set the new link in Company settings → App download link |
| Supabase | Version 2's database, logins, file storage and function | **Not created yet.** Only a test server on the intern's computer | Pro plan, about US $25 a month, from ZMR's account | ZMR creates the project itself (section 8) |
| UPI | Renters pay by QR code to ZMR's own UPI ID | ZMR's merchant UPI ID, entered in Company settings | ZMR's existing account | Nothing; the app only shows the QR code |

**Not used by either app:** a hosting server or VPS, a domain or DNS records, Google Play
Console, Firebase or Google Cloud, a payment gateway (Razorpay or similar), an SMS, WhatsApp or
email service (the app opens the phone's own WhatsApp and email apps), maps or other paid APIs,
an admin panel, and design files (the screens were designed in code). **There are no paid
subscriptions** today.

**Scheduled work:** none on any server. Version 2's app uploads and downloads in the background
on each phone (Android WorkManager, after every save and every 15 minutes).

## 4. Secrets and private files

Sent **separately and privately**, never by email or in a repository:

| Item | What it is | Why it matters |
|---|---|---|
| `release-key/zmr-release.jks` | The key that signs the APK. Key alias: `zmr` | **Every update must be signed with this key.** If it is lost, phones refuse updates, and reinstalling deletes Version 1's records |
| Key store password and key password | The passwords for that key | Needed for every release build. Sent by a different channel from the key file |
| `upper_management.txt` | Upper management's names, contact details and PIN hashes, built into the Version 1 APK | Without it a build has no upper management accounts ([docs/upper-management.md](docs/upper-management.md)) |
| Upper management's PINs | The PINs that file was made with | Given to each person privately, with the setup guide |
| `ZMR-Rent.apk`, `ZMR-Rent-Staff.apk` | Version 1.0.0 with and without upper management built in. Build 1.1.0 from `main` to give phones vehicle returns and payment corrections ([docs/release-v1.md](docs/release-v1.md)) | The first is for upper management only; the second is safe for all staff |
| `ZMR-Rent-Setup-Guide-Upper-Management.docx` | First-time steps for upper management | Send with each person's PIN |

- **Production settings:** Version 2 needs two values (server address and public key, see
  `server.properties.example`). They will come from ZMR's own Supabase project. There is no
  staging server; the local test server is the test environment.
- **Database backup:** there is no server database yet. Version 1's records are on each phone,
  and Android backs them up to that person's Google account. Version 2's test server holds only
  made-up data.
- **Uploaded documents:** Version 1 keeps them in the app's private storage on the phone and
  sends them as a zip with the Excel file. Version 2 uploads them to a private Supabase Storage
  bucket, `documents`, in folders by city.

## 5. Documentation

| ZMR asked for | Where it is |
|---|---|
| README: what the app does, who uses it, stack, run from a fresh machine | [README.md](README.md) (V1); `ZMR-rent-cloud/README.md` and `docs/server-setup.md` (V2) |
| Architecture overview with a diagram | [docs/architecture.md](docs/architecture.md) (V1); `ZMR-rent-cloud/docs/architecture.md` (V2) |
| Database schema | Same architecture documents; V2's full definition is `supabase/migrations/` |
| API documentation | `ZMR-rent-cloud/docs/architecture.md`, "Server API". Version 1 has no API |
| Deployment guide | [docs/release-v1.md](docs/release-v1.md) (APK); `ZMR-rent-cloud/docs/server-setup.md`, Part 2 (server) |
| Environment setup | `keystore.properties.example` (both) and `server.properties.example` (V2), explained in the V2 architecture document, "Settings". Android builds use these files instead of a `.env` file |
| Business logic: rent, dues, deposits, refunds, late fees, reminders | [docs/business-rules.md](docs/business-rules.md) |
| User roles and permissions | V2 architecture document, "Who can do what"; Version 1 in [README.md](README.md) |
| Third-party integrations | Section 3 above, and "Services" in each architecture document |
| Troubleshooting and logs | "Troubleshooting" in each architecture document; `server-setup.md`, "Problems" |
| Test accounts | V2: four test logins in `supabase/seed.sql`, for the local test server only (`docs/server-setup.md`, step 2). V1: debug builds have **Continue as guest**; real accounts are made by invite |
| Why things were built this way | [docs/decisions.md](docs/decisions.md) |
| Server costs and decisions for Version 2 | `ZMR-rent-cloud/docs/server-requirements.md` |

## 6. Feature status

| Feature | Version 1 | Version 2 |
|---|---|---|
| Renter onboarding (customer, vehicle, dates, rent) | Done | Done |
| KYC documents | Partly: six documents collected; nothing is verified | Partly: same, uploaded to the server |
| Vehicle assignment and inventory by city | Done | Done |
| Returning a vehicle and renting it to someone else, with each customer's vehicle history | Done | Done |
| Rent schedule and dues (weekly rent day, past due) | Done | Done |
| Late fees | Not started (not yet decided by ZMR) | Not started |
| Payment collection: UPI QR, bank transfer, cash | Done | Done |
| Payment receipts for renters | Not started | Not started |
| Correcting a wrong payment | Done | Done |
| Deposit refunds | Not started (not yet decided by ZMR) | Not started |
| Automatic payment confirmation (gateway) | Not started; needs a gateway account | Not started |
| Reminders and notifications | Not started | Not started |
| Reports | Done: Excel sent up by WhatsApp or email, combined by managers | Done: data is live on the server, plus Excel export |
| Dashboard | Not started | Not started; Supabase's dashboard shows the raw data |
| Admin panel | Not started; Company settings and adding logins are in the app | Same |
| Logins and roles (employee, manager, upper management) | Done | Done |
| Working offline and syncing | Offline only | Done |
| Languages (English, Hindi, Tamil, Kannada) | Done; translations not yet checked by native speakers | Done; same |
| Moving Version 1 records into Version 2 | | Not started |
| Server online for ZMR | | Not started; needs ZMR's Supabase account |

## 7. Bugs fixed up to 16 December 2026

All fixes are on `main` in the repositories.

| Bug | Fixed in |
|---|---|
| Typing a PIN needed a tap on the person's name first, and the keyboard's Enter key did nothing | V1, 14 Dec |
| App bundle builds could drop the languages the phone was not set to | V1, 14 Dec |
| Anyone could tap "Set up as CEO" on a new phone and become upper management | V1, 24 Nov: limited to the people built into the APK, with their PIN |
| "Continue as guest" was in release builds | V1, 25 Nov: test builds only |
| A lost invite could not be sent again, and a forgotten PIN could not be reset | V1, 25 Nov: adding the same person again sends a new invite and resets the PIN |
| Upper management could not add a new city on the server | V2, 14 Dec, with tests |
| A returned vehicle could not be rented to someone else | V1 and V2, 15 Dec: saving a customer as Returned frees the vehicle and keeps the rental in their vehicle history |
| A wrongly typed payment could not be corrected | V1 and V2, 16 Dec: each payment has a **Correct** button; the wrong amount stays in the history with who corrected it and why ([docs/business-rules.md](docs/business-rules.md), "Payments") |

## 8. Open bugs and limits

| Problem | How to reproduce | Seriousness |
|---|---|---|
| V2: a document added on another phone cannot be opened | Add a document on phone A; on phone B the customer shows it but cannot open it | Medium: it is safely stored on the server |
| V2: the first "Create login" after a quiet period can say the server cannot be reached | Leave the server unused for a while, then add a login. Tapping again works and gives a new temporary password | Low |
| V2: one login showed "Could not reach the server" while the server was running | Seen once in testing; could not be repeated | Low |
| V2: no password reset by email | A person who forgets their password is added again by their manager, which gives a new temporary password | Low |
| V1: records live only on the phone that entered them | A lost or reset phone loses whatever was not already sent in an Excel file | High for Version 1; Version 2 solves it |
| V1: no screen to change your own details except email | | Low |

## 9. Handover checklist

- [ ] Transfer `ZMR-mobility-worker-website-app`, `ZMR-rent-cloud` and `zmr-rent` to the
      ZMR-Mobility GitHub organisation (repository **Settings → General → Danger Zone → Transfer
      ownership**). History, branches, tags, issues and settings move with them. Afterwards an
      organisation owner checks who has access, and removes the intern's access when ready.
- [ ] Send the `release-key` folder, `upper_management.txt`, the APKs and the setup guide through
      a private shared folder, and the key passwords by a different channel.
- [ ] Upload the APK to a ZMR Drive and update **App download link** in Company settings; update
      **Invite page link** after the `zmr-rent` repository moves.
- [ ] Give upper management their PINs and the setup guide, privately.
- [ ] Decide on Version 2 and answer the open questions ([docs/open-questions.md](docs/open-questions.md)).

## 10. Version 2: going live

Version 2 has been tested end to end against a test server: an employee in Delhi registered a
customer with a photo and payments; with no signal, a payment waited and uploaded by itself
later; an employee in Lucknow could not see the Delhi customer; upper management saw it,
created a manager login, and the new manager had to choose a password. 21 database tests check
who can see and change what, and that payments can never be edited.

To use it for real:

1. Read `ZMR-rent-cloud/docs/server-requirements.md`: costs, decisions and data protection
   points.
2. A developer follows Part 2 of `ZMR-rent-cloud/docs/server-setup.md` to create the server in
   ZMR's own Supabase account (a few hours).
3. Build the Version 2 APK pointed at that server, and share it like Version 1.

## 11. Making changes

1. Every word on screen is in `app/src/main/res/values*/strings.xml`, in four languages.
2. Run `./gradlew lintDebug testDebugUnitTest` before sharing a change.
3. To release a Version 1 update, follow [docs/release-v1.md](docs/release-v1.md): raise
   `versionCode`, build with the release key, replace the file on Drive. People install it over
   the old app and keep their records.
4. Never commit real customer or staff data. Tests use made-up people.
