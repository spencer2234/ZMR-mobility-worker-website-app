# ZMR Rent

ZMR Mobility's Android app for renting out electric vehicles in India. Employees register
customers and their vehicles, record deposits and weekly rent, and send Excel reports up the
company: employee to manager, manager to upper management.

This is **Version 1 (ZMR Rent Local)**: everything is stored on the phone and it works with no
network. Version 2, which keeps the data on a server, is a separate project (see
[Version 2](#version-2-the-server-app)).

**Taking over this project? Start with [HANDOVER.md](HANDOVER.md).**

## What the app does

| Area | What it does |
|---|---|
| Accounts | Upper management is built into the APK and sets up with a PIN. They invite managers, and managers invite employees, with a link sent by WhatsApp or email. Everyone logs in with their own 4-digit PIN. |
| Register customer | Renter or lessee, phone, vehicle (number, RC, model, city), start and return date, weekly rent, pending amounts. Then six optional documents (photo, licence, ID and address proof, parent's ID and address proof). |
| First payment | ₹2,000 deposit + ₹1,400 rent advance by ZMR's UPI QR code, bank transfer or cash. Saved as two payments with a reference number. |
| Rent | Weekly rent payments from a customer's page. Past due is worked out from the start date. |
| Renters and Inventory | A searchable list with what each renter owes, and every vehicle, rented or free, by city. |
| Reports | Excel files sent by WhatsApp or email. Managers combine their employees' files and upper management combines the managers' files into one company report. Weekly status shows who has not sent one. |
| Company settings | UPI ID, bank details, deposit and advance amounts, and the links sent in invites. Managers and upper management only. |
| Languages | English, Hindi, Tamil and Kannada, switched under Other → Language. |

## Build and run

You need [Android Studio](https://developer.android.com/studio) (2026.1 or newer). It includes
the JDK and the Android SDK.

1. Open this folder in Android Studio and let Gradle sync.
2. Pick a phone or emulator and press **Run**.

From a terminal (set `JAVA_HOME` to a JDK 17 or newer; Android Studio's own `jbr` folder works):

```sh
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest    # all unit tests, no phone needed
./gradlew lintDebug            # Android lint
./gradlew installDebug         # install on the connected phone or emulator
./gradlew assembleRelease      # signed release APK (needs keystore.properties, see docs/release-v1.md)
```

On Windows use `gradlew.bat` in place of `./gradlew`.

Debug builds have **Continue as guest** on the first screen, to try the Employee, Manager and
Upper management views without accounts. Release builds do not.

Two files are kept out of git on purpose, so a fresh copy of the repo builds an app with no
upper management accounts and cannot make a signed release:

- `app/src/main/assets/upper_management.txt`, the upper management accounts ([docs/upper-management.md](docs/upper-management.md));
- `keystore.properties` and the release key ([docs/release-v1.md](docs/release-v1.md)).

## How the code is organised

```
app/src/main/java/com/zmr/rent/
  ZmrApplication.kt, AppContainer.kt   start-up, and the shared objects every screen uses
  MainActivity.kt                      the single activity; also receives invite links
  data/
    AppDatabase.kt, Migrations.kt      Room database on the phone, and its upgrades
    Triggers.kt                        database rule: payments can never be edited or deleted
    entity/                            tables: Renter, Vehicle, Payment, User, TeamMember, Setting, documents
    dao/                               database queries
    repository/                        the only way screens read or change data
    session/                           who is logged in
  domain/                              plain Kotlin rules with no Android: money, phone and vehicle
                                       numbers, PINs, invites, rent owed, validation, Excel (xlsx/, report/)
  ui/
    ZmrApp.kt                          every screen and how you move between them
    login/ home/ addrenter/ renters/ payment/ inventory/ reports/ settings/ team/
                                       one folder per area; a screen and its ViewModel sit together
    components/                        shared pieces: FormScreen, BigButton, ChoiceGrid, DateField, top bar
    theme/                             colours and the large type
  util/                                sending through WhatsApp and email, app language
app/src/main/res/values*/strings.xml   every word on screen: English, Hindi (hi), Tamil (ta), Kannada (kn)
app/src/test/                          unit tests, including database tests that run without a phone
app/schemas/                           the database layout for each version, kept in git
invite-page/                           the web page invite links open, and the guide for new employees
docs/                                  requirements, decisions, releases, plans
.github/                               CI (lint, tests, debug build), issue and pull request templates
```

Stack: Kotlin, Jetpack Compose with Material 3, Room, Navigation Compose, ViewModels. Library
versions are in [gradle/libs.versions.toml](gradle/libs.versions.toml).

## How accounts and reports work

There is no server. Each phone keeps its own data, and the company works through invite links
and Excel files:

1. Upper management installs the APK, taps **Log in → Set up as upper management**, picks their
   name and types the PIN they were given.
2. They open **Other → Add manager login**, fill in the manager's details and tap **Send by
   WhatsApp**. The manager taps the link, installs the app and picks their own PIN
   ([invite-page/README.md](invite-page/README.md)). Managers add employees the same way.
3. An employee taps **Send data**: the app builds an Excel file of the customers and payments
   they entered and opens WhatsApp or email addressed to their manager.
4. The manager opens **Other → Send manager data**, adds their employees' files and sends one
   combined file up. Upper management does the same with the managers' files.

## Rules this codebase follows

Reasons are in [docs/decisions.md](docs/decisions.md).

- **The phone's database is the source of truth.** Everything works with no network.
- **Money is whole paise in a `Long`.** ₹1,400 is `140000`. Never a float or double.
- **Amounts are shown the Indian way**: `₹1,00,000`. Use `Money.format`.
- **Phone numbers are 10-digit Indian mobiles**, stored without `+91`. Use `IndianPhone`.
- **Dates and "today" use Indian Standard Time.** Use `IndiaTime`.
- **Vehicle numbers are stored as capitals and digits only.** Use `VehicleNumber.normalize`.
- **One vehicle, one renter**, enforced by the database, not just the screen.
- **Nothing is deleted.** A renter who leaves is put on hold; a payment is never changed.
- **No text written into screens.** Every word goes in all four `strings.xml` files.
- **Big and simple.** Large type, tall buttons with an icon and a word, tap to choose instead of typing.
- **No real customer or staff data in git.** Tests use made-up names and numbers.

## Making a change

- Branch from `main`, open a pull request, and add screenshots for screen changes.
- CI ([.github/workflows/android.yml](.github/workflows/android.yml)) runs lint, the unit tests
  and a debug build on every pull request.
- When a table changes: raise the version in `AppDatabase`, add a migration in `Migrations.kt`,
  and commit the new file Room writes to `app/schemas/`.
- Releasing a new APK: [docs/release-v1.md](docs/release-v1.md).

## Documents

| Document | What it covers |
|---|---|
| [HANDOVER.md](HANDOVER.md) | Everything someone taking over needs: accounts, files, how to release, what is unfinished |
| [docs/requirements.md](docs/requirements.md) | What ZMR asked for |
| [docs/architecture.md](docs/architecture.md) | Parts, diagram, phone database, troubleshooting |
| [docs/business-rules.md](docs/business-rules.md) | Rent, dues, deposits and payments |
| [docs/decisions.md](docs/decisions.md) | Why the app works the way it does |
| [docs/open-questions.md](docs/open-questions.md) | Questions still waiting for ZMR |
| [docs/release-v1.md](docs/release-v1.md) | Building, hosting and updating the APK |
| [docs/upper-management.md](docs/upper-management.md) | Adding or changing upper management accounts |
| [docs/two-versions-plan.md](docs/two-versions-plan.md) | The plan for Version 1 and Version 2 |
| [docs/server-requirements.md](docs/server-requirements.md) | Where Version 2's server requirements are |

## Version 2: the server app

Version 2 (ZMR Rent Cloud) keeps the data on a Supabase server in India. Each city sees only its
own customers, upper management sees every city, and phones still work offline and sync later.
It lives in its own private repository, `ZMR-rent-cloud`.
