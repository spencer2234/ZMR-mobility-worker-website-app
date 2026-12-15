# ZMR Rent: handover

For ZMR Mobility, and for whoever maintains the app next. Written at the end of the internship
that built it (December 2026). It covers both versions of the app: what exists, where every
piece is, what must be handed over, and what is not finished.

## 1. The two apps

| | Version 1: ZMR Rent Local | Version 2: ZMR Rent Cloud |
|---|---|---|
| Status | **Released, 1.0.0.** Ready to use. | **Built and tested on a test server.** Not yet online. |
| Where the data lives | On each phone only | On a Supabase server in India; phones keep a copy |
| Logins | Invite link sent by a manager, then a 4-digit PIN | Email and password, created by a manager in the app |
| Reports | Excel files sent up by WhatsApp or email | Live on the server; Excel export for anyone who wants a file |
| Who sees what | Each phone sees what was entered on it | Each city sees its own customers; upper management sees all |
| Running cost | Nothing | About US $25 a month for the server |
| Code | This repository | Repository `ZMR-rent-cloud` |
| Package name | `com.zmr.rent` | `com.zmr.rent.cloud` (both can be on one phone) |

**Version 1 can be used now.** Version 2 needs ZMR to set up a server account first (section 6).

Both apps share the same screens and rules: register a customer and vehicle, attach six
documents, take the ₹2,000 deposit and ₹1,400 advance by UPI QR code, bank transfer or cash,
record weekly rent, see who is past due, and work in English, Hindi, Tamil or Kannada.

## 2. Where everything is

### Code (GitHub, account `spencer2234`)

| Repository | Visibility | What it holds |
|---|---|---|
| `ZMR-mobility-worker-website-app` | Private | Version 1 (this repository). Branch `main`, tag `v1.0.0` |
| `ZMR-rent-cloud` | Private | Version 2: the app and the server (`supabase/` folder) |
| `zmr-rent` | Public | The web page invite links open (https://spencer2234.github.io/zmr-rent/). Holds no personal data |

### Files kept out of git on purpose

They are secret or personal, so they are not in any repository. Today they are on the intern's
computer and **must be handed to ZMR privately** (for example a private Google Drive folder that
only ZMR owns).

| File | What it is | Why it matters |
|---|---|---|
| `release-key/zmr-release.jks` and `keystore.properties` | The key that signs the APK, and its passwords | **Every update must be signed with this key.** If it is lost, phones refuse updates, and reinstalling deletes Version 1's records |
| `app/src/main/assets/upper_management.txt` | Upper management's names, contact details and PIN codes (stored as hashes) for Version 1 | Without it, a build has no upper management accounts. See [docs/upper-management.md](docs/upper-management.md) |
| `release-v1.0.0/ZMR-Rent.apk` | The released app, with upper management built in | Share only with ZMR staff, never publicly |
| `release-v1.0.0/ZMR-Rent-Staff.apk` | The same app without upper management accounts | Safe to give to managers and employees |
| `release-v1.0.0/ZMR-Rent-Setup-Guide-Upper-Management.docx` | First-time setup steps for upper management | Send privately with each person's PIN |

The APK download link (Google Drive, "Anyone with the link") is set in the app under Company
settings → App download link.

## 3. Handover checklist

- [ ] Move the three GitHub repositories to a ZMR GitHub account or organisation
      (Settings → Danger Zone → Transfer), or add ZMR's developer as an admin.
- [ ] Copy the `release-key` folder and `upper_management.txt` to a private ZMR-owned location.
      Keep at least two copies.
- [ ] Move the Google Drive APK file to a ZMR-owned Drive (use **Manage versions** to keep the
      same link), or upload it again and update the App download link in the app.
- [ ] Give upper management their PINs and the setup guide, privately.
- [ ] Decide on Version 2 (section 6) and answer the open questions (section 8).

## 4. Making changes

Everything a developer needs is in [README.md](README.md): how to build, how the code is
organised, and the rules it follows. In short:

1. Install [Android Studio](https://developer.android.com/studio), open the folder, press **Run**.
2. Every word on screen is in `app/src/main/res/values*/strings.xml`, in four languages. Change
   wording there, not in the code.
3. Before sharing a change: `./gradlew lintDebug testDebugUnitTest` (110 tests in Version 1; 93 in
   Version 2). GitHub runs the same checks on every pull request.
4. Never commit real customer or staff data. Tests use made-up people.

### Releasing a new Version 1 APK

The full steps are in [docs/release-v1.md](docs/release-v1.md):

1. Put `keystore.properties` and `upper_management.txt` back in place.
2. Raise `versionCode` (and `versionName`) in `app/build.gradle.kts`.
3. `./gradlew assembleRelease`, then replace the file on Google Drive using **Manage versions**.
4. People install it over the old app; their records stay.

## 5. How Version 1 is used

1. Upper management installs the APK, taps **Log in → Set up as upper management**, picks their
   name and types their PIN.
2. In **Company settings** (gear icon) they check the UPI and bank details and paste the app
   download link.
3. **Other → Add manager login** sends a manager an invite link by WhatsApp or email. Managers
   add employees the same way. Each person chooses their own PIN.
4. Employees register customers and take payments. **Send data** builds an Excel file for their
   manager. Managers combine their team's files (**Other → Send manager data**) and send one file
   up. **Weekly status** shows who has not sent one.

## 6. Version 2: what is needed to go live

Version 2 has been tested end to end against a server running on a computer:

- an employee in Delhi registered a customer with a photo and payments;
- with no signal, a payment waited on the phone and uploaded by itself when the signal came back;
- an employee in Lucknow could not see the Delhi customer;
- upper management saw it, created a manager login, and the new manager had to choose a password;
- 18 server tests check who can see and change what, and that payments can never be edited.

To use it for real, ZMR needs to:

1. Read [ZMR-rent-cloud/docs/server-requirements.md](https://github.com/spencer2234/ZMR-rent-cloud/blob/main/docs/server-requirements.md):
   costs (about US $25 a month), what to decide, and the data protection points.
2. Have a developer follow Part 2 of
   [ZMR-rent-cloud/docs/server-setup.md](https://github.com/spencer2234/ZMR-rent-cloud/blob/main/docs/server-setup.md)
   to create the server in ZMR's own Supabase account (a few hours).
3. Build the Version 2 APK pointed at that server, and share it like Version 1.

Not built yet in Version 2: importing Version 1's records, opening a document added on another
phone (it is stored on the server), and password reset by email (a manager issues a new
temporary password instead).

## 7. Known limits of Version 1

- Records live only on the phone that entered them. A lost or reset phone loses its records,
  except what was already sent up in Excel files.
- Reports depend on people sending their files; nothing checks the numbers centrally.
- Documents leave the phone only inside the Excel send (as a zip), through WhatsApp or email.
- There is no edit screen for a person's own details other than their email.

## 8. Open questions for ZMR

The questions that change how the app should work are in
[docs/open-questions.md](docs/open-questions.md), for example deposit refunds, partial payments,
what happens when a vehicle is returned, and how long to keep customers' documents. Answer them
there, with the date, so the next developer builds the right thing.

## 9. Other documents

| Document | What it covers |
|---|---|
| [README.md](README.md) | Building, code layout, rules for developers |
| [docs/requirements.md](docs/requirements.md) | What ZMR asked for |
| [docs/decisions.md](docs/decisions.md) | Why the app works the way it does |
| [docs/release-v1.md](docs/release-v1.md) | Signing, hosting and updating the APK |
| [docs/upper-management.md](docs/upper-management.md) | Adding or changing upper management in Version 1 |
| [docs/two-versions-plan.md](docs/two-versions-plan.md) | The plan behind the two versions |
| [docs/server-requirements.md](docs/server-requirements.md) | Points to Version 2's server requirements |
