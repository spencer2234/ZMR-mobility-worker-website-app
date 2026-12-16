# Business rules

How the app handles customers, rent and money today. The same rules apply in Version 1 and
Version 2. Questions ZMR has not answered yet are in [open-questions.md](open-questions.md);
when one is answered, update this file and the code together.

## Customers and vehicles

- A customer is a **renter** (weekly rent) or a **lessee**. Each has one vehicle, and a vehicle
  has at most one customer. Vehicles without a customer are the city's inventory.
- Vehicle numbers are stored without spaces or dashes, in capitals, so `dl 1s-ab 1234` and
  `DL1SAB1234` are the same vehicle. Any 4 to 17 letters and digits are accepted (plates or
  fleet numbers).
- Phone numbers are 10-digit Indian mobile numbers starting with 6, 7, 8 or 9.
- Customers are **never deleted**. One who leaves is put **on hold** with a reason such as
  "Returned".
- **Returning a vehicle:** saving a customer as **On hold → Returned** gives their vehicle back
  to the inventory, free for another customer. The rental (vehicle, from and to dates, who
  recorded it) is kept in the customer's **Vehicle history**, and their rent stops on the return
  day: their end date if it has passed, otherwise the day it is saved. The customer stays in the
  Renters list, marked Returned, so rent they still owe can be collected.
- **Renting again:** a returned customer saved as Active with a free vehicle number rents again.
  After a long break, register them as a new customer instead, so rent starts fresh (rent is
  worked out from the start date).
- **Six documents**, all optional: photograph, driving licence, ID proof, address proof, and a
  parent's ID and address proof. ID and address proofs can be chosen from the official lists
  (PAN, voter ID, passport, utility bills and so on). Aadhaar is accepted **as a masked copy
  only**; the app does not verify any document (there is no KYC check).

## Rent schedule and dues

- **Rent is weekly.** The weekly rent is ₹1,400 by default and can be changed per customer.
- **The rent day is the weekday the rental started.** A rental that starts on a Tuesday is due
  every Tuesday.
- **Dates follow Indian time** (Asia/Kolkata) on every phone.
- **What a customer owes** (shown as "past due"):

  ```
  weeks paid    = (advance + all rent paid) ÷ weekly rent, whole weeks
  part paid     = what is left over toward the next week
  due date      = start date + weeks paid
  days late     = today − due date (0 if not late)
  past due      = (whole weeks late × weekly rent − part paid, not below 0) + Pending Paisa
  ```

  Example: weekly rent ₹1,400, started 1 Jan, advance ₹1,400 and one rent payment of ₹1,400.
  Two weeks are paid, so the next due date is 15 Jan. On 29 Jan the customer is 14 days (two
  weeks) late and owes ₹2,800.
- **Rent stops building up after the agreed end date**, if one was entered. It keeps building
  while the customer is on hold, until that date.
- **Pending Paisa** (money owed from before, typed in by staff) is added to what is owed.
  **Pending Challan** is kept as a count of traffic fines, not money.
- **Part-payments are accepted.** Any rent amount can be recorded; it counts toward the next
  week.
- **There are no late fees, reminders or notifications.** Staff see who is late on the Renters
  screen.

## Payments

- **The first payment** is a deposit (₹2,000) and a rent advance (₹1,400), recorded together as
  two payments, once per customer. Managers and upper management can change these amounts in
  Company settings.
- **Weekly rent** is recorded with the Rent payment screen.
- **Three ways to pay:**
  - **UPI:** the app shows a QR code for ZMR's UPI ID, made on the phone and working offline. The
    renter pays with any UPI app and staff type the UPI reference (UTR).
  - **Bank transfer:** the app shows ZMR's account name, number, IFSC and bank.
  - **Cash:** staff type a receipt number as the reference.
- **The app cannot see whether money arrived.** There is no payment gateway, so staff check the
  renter's payment screen or ZMR's bank account before saving.
- **Payments can never be changed or deleted**, on the phone or on the server.
- **Correcting a wrong payment.** On the Rent payment screen (and the First payment screen for
  the deposit and advance), each payment has a **Correct** button. Staff type the right amount
  (0 if no money was received) and why. The app adds a correction row for the difference, for
  example −₹100 when ₹1,500 was typed instead of ₹1,400:
  - the correction points at the wrong payment and keeps its type, method and reference;
  - past due, totals and reports use the corrected amount;
  - both rows stay in the history with who made them, when and why;
  - a payment can be corrected again; a correction itself cannot be corrected;
  - anyone who can record payments can correct them (in Version 1 each phone has only its own
    records). ZMR may want to limit this to managers later.
  - In the Excel report, a correction is a row in Payments with a negative or positive amount
    and a **Correction** column saying which payment it fixes and why. It does not change the
    renter's "Payment Received Date".
- **No receipts** are sent to renters.
- **Deposit refunds are not handled.** Whether and when the deposit is returned, and whether it
  can cover unpaid rent, is an open question.

## Company settings

Only managers and upper management can change where money goes: ZMR's UPI ID, bank details, the
deposit and advance amounts, and the app download link. An employee changing the UPI ID could
divert payments.

## Reports

- **Version 1:** each person sends an Excel file by WhatsApp or email. Managers combine their
  team's files and send one to upper management. The **Weekly report status** screen shows who has not
  sent one.
- **Version 2:** the data is on the server, so nobody needs to send files. **Export Excel** makes
  a file of everything the person can see (their city, or all cities for upper management).
- The Excel's first sheet follows the columns of ZMR's own rental sheet. Money is written as
  real numbers so Excel can add it up.
