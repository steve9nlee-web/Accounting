# AR Ledger — Accounts Receivable Android App

A complete Accounts Receivable (AR) app for Android that stores every record
row-by-row in a Google Sheet in your Google Drive, with totals at the bottom
of every sheet.

## Features

| # | Module | What it does |
|---|--------|--------------|
| 1 | **Customer Database** | Customer code, contact details, credit terms (days), credit limit, live outstanding balance (over-limit shown in red) |
| 2 | **Quotation** | Numbered quotations (QT-YYYY-0001) with line items, tax, validity date and status (Draft / Sent / Accepted / Declined) |
| 3 | **Invoice** | Convert a quotation to an invoice in one tap, or issue a fresh invoice. Due date auto-calculated from the customer's credit terms. Status: Open / Partial / Paid / Overdue |
| 4 | **Customer Payment** | Record payments against a specific invoice or on account, with method and reference number |
| 5 | **Credit & Debit Notes** | Credit notes reduce what a customer owes, debit notes increase it — against an invoice or on account |
| 6 | **Monthly Aging & Statement** | Aging report (Current / 1–30 / 31–60 / 61–90 / 90+) as of any date, and a monthly customer statement with opening balance, running balance and closing balance |

Every list in the app and every sheet in Google Drive shows a **TOTAL row at
the bottom** that adds up the money columns.

## How the data is stored

- All data is saved on the phone (works fully offline).
- When a Google Apps Script URL is configured, the app syncs automatically a
  few seconds after every change (and on demand via **Sync Now**).
- The sync writes a Google Spreadsheet named **"AR Ledger Data"** in your
  Google Drive with one tab per module: `Customers`, `Quotations`,
  `Invoices`, `Payments`, `Credit Notes`, `Debit Notes`, `Aging`,
  `Statements` — each record on its own row, each sheet ending with a bold
  `TOTAL` row containing live `=SUM(...)` formulas.
- Need a real `.xlsx` file? In Google Sheets: **File → Download → Microsoft
  Excel (.xlsx)** — formulas and totals are preserved.

## Getting the APK

The APK is built automatically by GitHub Actions on every push:

1. Open this repository on GitHub → **Actions** tab.
2. Open the latest **Build APK** run.
3. Download the **AR-Ledger-APK** artifact (contains `app-debug.apk`).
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

The spreadsheet **AR Ledger Data** appears in *My Drive* after the first
sync. Only someone with this URL can write to it, and it only ever writes to
that one spreadsheet in your own Drive.

> If you later change the script, use **Deploy → Manage deployments → Edit →
> New version** so the same URL keeps working.

## Using the app

1. **Settings** — set your company name, currency symbol, and default tax rate.
2. **Customers** — add customers with credit terms and limits.
3. **Quotations** — create a quotation; when the customer accepts, tap
   **→ Invoice** to convert it (the quotation is marked *Converted*).
4. **Invoices** — or issue a fresh invoice directly.
5. **Payments** — record receipts against invoices; balances and statuses
   update automatically.
6. **Credit / Debit Notes** — issue adjustments against invoices or on account.
7. **Aging** — pick an "as of" date for the monthly aging run. On-account
   credits are applied to the oldest invoices first.
8. **Statement** — pick a customer and month to generate their statement of
   account with opening/closing balances.

Backups: **Settings → Backup / Restore** exports and imports the full
dataset as JSON.

## Project layout

```
app/src/main/assets/index.html      The complete AR application (offline, no external libraries)
app/src/main/java/.../MainActivity.java   WebView host + native HTTP bridge for Drive sync
google-apps-script/Code.gs          Google Drive / Sheets backend
.github/workflows/build-apk.yml     CI workflow that builds the APK
```
