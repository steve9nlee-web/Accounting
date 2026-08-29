# AP Ledger — Accounts Payable Android App

A complete Accounts Payable (AP) app for Android that stores every record
row-by-row in the Google Sheet **"AP"** in your Google Drive, with totals at
the bottom of every sheet.

## Features

| # | Module | What it does |
|---|--------|--------------|
| 1 | **Supplier Database** | Supplier code, contact details, credit terms (days), credit limit, bank/payment details, live "we owe" balance (over-limit shown in red) |
| 2 | **Supplier Invoice** | Record every invoice received from a supplier (PINV-YYYY-0001) with the supplier's own invoice number, line items (item code, description, qty, unit cost), tax, and due date auto-calculated from the supplier's terms. Status: Open / Partial / Paid / Overdue |
| 3 | **Stock Control** | Every supplier invoice line item goes IN to stock automatically. Record stock OUT when goods are issued, sold or written off. Live balance per item: qty in, qty out, on hand, weighted-average cost and stock value, plus a full movement log |
| 4 | **Supplier Payment** | Record payments against a specific supplier invoice or on account, with method and reference number |
| 5 | **Credit & Debit Notes** | Credit notes reduce what you owe a supplier (returns, discounts), debit notes increase it (undercharges, freight) — against an invoice or on account |
| 6 | **Monthly Aging & Statement** | Payables aging report (Current / 1–30 / 31–60 / 61–90 / 90+) as of any date, and a monthly supplier statement with opening balance, running balance and closing balance |

Every list in the app and every sheet in Google Drive shows a **TOTAL row at
the bottom** that adds up the figure columns.

## How the data is stored

- All data is saved on the phone (works fully offline).
- When a Google Apps Script URL is configured, the app syncs automatically a
  few seconds after every change (and on demand via **Sync Now**).
- The sync writes a Google Spreadsheet named **"AP"** in your Google Drive
  with one tab per module: `Suppliers`, `Supplier Invoices`,
  `Stock Movements`, `Stock Balance`, `Payments`, `Credit Notes`,
  `Debit Notes`, `Aging`, `Statements` — each record on its own row, each
  sheet ending with a bold `TOTAL` row containing live `=SUM(...)` formulas.
- Need a real `.xlsx` file? In Google Sheets: **File → Download → Microsoft
  Excel (.xlsx)** — formulas and totals are preserved.

## Getting the APK

The APK is built automatically by GitHub Actions on every push:

1. Open this repository on GitHub → **Actions** tab.
2. Open the latest **Build APK** run.
3. Download the **AP-Ledger-APK** artifact (contains `app-debug.apk`).
4. Copy it to your phone and open it. Allow "Install unknown apps" when
   Android asks. Requires Android 7.0 (API 24) or newer.

To build locally instead: install Android Studio, open this project, and run
**Build → Build APK(s)**.

## Google Drive setup (one time, ~2 minutes)

1. Go to <https://script.google.com> while signed in to your Google account
   and create a **New project**.
2. Delete the default code, paste the contents of
   [`google-apps-script/Code.gs`](google-apps-script/Code.gs), and save.
3. Click **Deploy → New deployment**, choose type **Web app**:
   - *Execute as:* **Me**
   - *Who has access:* **Anyone**
4. Authorize when prompted, then copy the **Web app URL** (ends in `/exec`).
5. In the app: **Settings → Google Drive Sync**, paste the URL, tap
   **Sync Now**.

The spreadsheet **AP** appears in *My Drive* after the first sync. Only
someone with this URL can write to it, and it only ever writes to that one
spreadsheet in your own Drive.

> If you later change the script, use **Deploy → Manage deployments → Edit →
> New version** so the same URL keeps working.

## Using the app

1. **Settings** — set your company name, currency symbol, and default tax rate.
2. **Suppliers** — add suppliers with credit terms, limits and bank details.
3. **Supplier Invoices** — record each invoice you receive; line items with a
   quantity are added to stock automatically and the due date follows the
   supplier's terms.
4. **Stock Control** — watch the live stock balance; tap **− Stock Out /
   Issue** when goods leave stock (the app refuses to issue more than is on
   hand).
5. **Payments** — record payments to suppliers against invoices; balances and
   statuses update automatically.
6. **Credit / Debit Notes** — record supplier credit notes (returns,
   discounts) and debit notes (extra charges) against invoices or on account.
7. **Aging** — pick an "as of" date for the monthly payables aging run.
   On-account payments/credits are applied to the oldest invoices first.
8. **Statement** — pick a supplier and month to generate their statement of
   account with opening/closing balances (Credit = invoices/charges,
   Debit = your payments and credit notes).

Backups: **Settings → Backup / Restore** exports and imports the full
dataset as JSON.

## Project layout

```
app/src/main/assets/index.html      The complete AP application (offline, no external libraries)
app/src/main/java/.../MainActivity.java   WebView host + native HTTP bridge for Drive sync
google-apps-script/Code.gs          Google Drive / Sheets backend
.github/workflows/build-apk.yml     CI workflow that builds the APK
```
