# Architecture (Version 1)

Version 1 has **no server, no backend and no API**. Each phone keeps its own database, and data
moves between people as files through WhatsApp or email. The code layout is in the
[README](../README.md#how-the-code-is-organised); business rules are in
[business-rules.md](business-rules.md). Version 2's server design is in the `ZMR-rent-cloud`
repository, `docs/architecture.md`.

## Parts

```mermaid
flowchart LR
    subgraph Phone["Each Android phone (app com.zmr.rent)"]
        UI["Screens<br/>(Jetpack Compose)"] --> Repo["Repositories"]
        Repo --> Room[("Room database")]
        Repo --> Files[("Document files<br/>app storage")]
    end
    Page["Invite page<br/>GitHub Pages, static"] -- "zmrrent://invite link" --> UI
    Drive["APK on Google Drive"] -. "download and install" .-> Phone
    Repo -- "Excel + documents zip<br/>through WhatsApp or email" --> Manager["Manager's phone"]
    Manager -- "combined Excel" --> Upper["Upper management's phone"]
```

- **Accounts** are made by invite: a manager fills in a person's details, and the app makes a
  link to the invite page holding them after `#` (browsers never send that part to the web
  server). The person installs the app, opens the link and chooses a PIN. PINs are stored only as
  salted hashes (PBKDF2).
- **Upper management** are listed in `app/src/main/assets/upper_management.txt`, built into the
  APK and kept out of git ([upper-management.md](upper-management.md)).
- **Reports** are Excel files written by the app's own small xlsx code (`domain/xlsx`).

## Phone database

Room (SQLite), version 7. Every version's layout is in `app/schemas/`; upgrades are in
`data/Migrations.kt`. Money is whole paise (`Long`).

| Table | Holds |
|---|---|
| `renters` | Customers: name, phone, type, start and end dates, rent day, weekly rent, status, pending amounts, who added them |
| `vehicles` | Vehicle number (unique), RC number, model, city, and the renter (unique: one vehicle per renter) |
| `payments` | Deposit, advance and rent payments. Triggers refuse any change or delete |
| `renter_documents` | The six document slots and the file saved for each |
| `users` | Accounts set up on this phone, with PIN hashes |
| `team_members` | People this person has invited |
| `report_submissions` | Excel files received from the team, for Weekly report status |
| `rental_history` | Finished rentals: renter, vehicle, from and to dates, who recorded the return |
| `settings` | UPI ID, bank details, first payment amounts, cities, download link |

## Settings

The only build settings are the release key's: copy `keystore.properties.example` to
`keystore.properties` and fill it in. Company settings (UPI ID, bank details, amounts, download
link) are entered in the app and travel inside invites.

## Services

| Service | Used for | If it stops |
|---|---|---|
| Google Drive | Hosting the APK download | New people cannot install until a new link is set in Company settings |
| GitHub Pages (`zmr-rent` repository) | The invite page | Invites still work by copying the code into the app |
| The phone's WhatsApp and email apps | Sending invites and reports | Use the other one |
| A UPI app on the renter's phone | Paying by QR code | Bank transfer or cash |

## Troubleshooting

| Problem | Check first |
|---|---|
| "App not installed" when updating | The APK was signed with a different key. Always build with the key in `keystore.properties` |
| Invite link does not open the app | The app is not installed yet, or the browser blocked it. Paste the code under **Log in → I have an invite code** |
| Nobody can set up as upper management | The APK was built without `upper_management.txt` |
| A combined report is missing someone | Their file was not added on **Send manager data**; see **Weekly report status** |
| Anything else | Android Studio → Logcat, filter `com.zmr.rent` |
