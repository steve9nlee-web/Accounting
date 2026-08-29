package com.accounting.gl.db

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Account(
    val id: Long = 0, val code: String, val name: String,
    val type: String, val description: String
)

data class CashEntry(
    val id: Long = 0, val date: String, val refNo: String, val payee: String,
    val description: String, val accountCode: String, val method: String, val amount: Double
)

data class JournalLine(
    val id: Long = 0, val date: String, val refNo: String, val description: String,
    val accountCode: String, val debit: Double, val credit: Double
)

data class ApArEntry(
    val id: Long = 0, val date: String, val type: String, val party: String,
    val invoiceNo: String, val description: String, val dueDate: String,
    val status: String, val amount: Double
)

data class BankTxn(
    val id: Long = 0, val statement: String, val date: String,
    val description: String, val amount: Double, val matched: Int
)

class Db(context: Context) : SQLiteOpenHelper(context, "gl.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE accounts (id INTEGER PRIMARY KEY AUTOINCREMENT, code TEXT, name TEXT, type TEXT, description TEXT)"
        )
        db.execSQL(
            "CREATE TABLE cashbook (id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT, refNo TEXT, payee TEXT, description TEXT, accountCode TEXT, method TEXT, amount REAL)"
        )
        db.execSQL(
            "CREATE TABLE journal (id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT, refNo TEXT, description TEXT, accountCode TEXT, debit REAL, credit REAL)"
        )
        db.execSQL(
            "CREATE TABLE apar (id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT, type TEXT, party TEXT, invoiceNo TEXT, description TEXT, dueDate TEXT, status TEXT, amount REAL)"
        )
        db.execSQL(
            "CREATE TABLE banktxn (id INTEGER PRIMARY KEY AUTOINCREMENT, statement TEXT, date TEXT, description TEXT, amount REAL, matched INTEGER)"
        )
        // Seed a standard chart of accounts so the app is usable immediately.
        val seed = listOf(
            Account(0, "1000", "Cash at Bank", "Asset", "Main bank account"),
            Account(0, "1010", "Petty Cash", "Asset", "Cash on hand"),
            Account(0, "1100", "Accounts Receivable", "Asset", "Amounts owed by customers"),
            Account(0, "1500", "Fixed Assets", "Asset", "Property, plant and equipment"),
            Account(0, "2000", "Accounts Payable", "Liability", "Amounts owed to suppliers"),
            Account(0, "2100", "Taxes Payable", "Liability", "Tax obligations"),
            Account(0, "3000", "Owner's Equity", "Equity", "Capital contributed"),
            Account(0, "3100", "Retained Earnings", "Equity", "Accumulated profits"),
            Account(0, "4000", "Sales Revenue", "Income", "Income from sales"),
            Account(0, "4100", "Other Income", "Income", "Miscellaneous income"),
            Account(0, "5000", "Purchases", "Expense", "Cost of goods purchased"),
            Account(0, "5100", "Rent Expense", "Expense", "Office / shop rent"),
            Account(0, "5200", "Utilities Expense", "Expense", "Electricity, water, internet"),
            Account(0, "5300", "Salaries Expense", "Expense", "Staff wages and salaries"),
            Account(0, "5400", "Transport Expense", "Expense", "Travel and transport"),
            Account(0, "5900", "Miscellaneous Expense", "Expense", "Other expenses")
        )
        for (a in seed) {
            val cv = ContentValues().apply {
                put("code", a.code); put("name", a.name); put("type", a.type); put("description", a.description)
            }
            db.insert("accounts", null, cv)
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) {}

    // ---- Accounts ----
    fun addAccount(a: Account) = writableDatabase.insert("accounts", null, ContentValues().apply {
        put("code", a.code); put("name", a.name); put("type", a.type); put("description", a.description)
    })

    fun accounts(): List<Account> = readableDatabase.rawQuery(
        "SELECT * FROM accounts ORDER BY code", null
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(
                Account(c.l("id"), c.s("code"), c.s("name"), c.s("type"), c.s("description"))
            )
        }
    }

    // ---- Cash book ----
    fun addCash(e: CashEntry) = writableDatabase.insert("cashbook", null, ContentValues().apply {
        put("date", e.date); put("refNo", e.refNo); put("payee", e.payee); put("description", e.description)
        put("accountCode", e.accountCode); put("method", e.method); put("amount", e.amount)
    })

    fun cashEntries(): List<CashEntry> = readableDatabase.rawQuery(
        "SELECT * FROM cashbook ORDER BY date, id", null
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(
                CashEntry(c.l("id"), c.s("date"), c.s("refNo"), c.s("payee"), c.s("description"),
                    c.s("accountCode"), c.s("method"), c.d("amount"))
            )
        }
    }

    // ---- Journal ----
    fun addJournal(l: JournalLine) = writableDatabase.insert("journal", null, ContentValues().apply {
        put("date", l.date); put("refNo", l.refNo); put("description", l.description)
        put("accountCode", l.accountCode); put("debit", l.debit); put("credit", l.credit)
    })

    fun journalLines(): List<JournalLine> = readableDatabase.rawQuery(
        "SELECT * FROM journal ORDER BY date, refNo, id", null
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(
                JournalLine(c.l("id"), c.s("date"), c.s("refNo"), c.s("description"),
                    c.s("accountCode"), c.d("debit"), c.d("credit"))
            )
        }
    }

    // ---- AP / AR ----
    fun addApAr(e: ApArEntry) = writableDatabase.insert("apar", null, ContentValues().apply {
        put("date", e.date); put("type", e.type); put("party", e.party); put("invoiceNo", e.invoiceNo)
        put("description", e.description); put("dueDate", e.dueDate); put("status", e.status); put("amount", e.amount)
    })

    fun apar(): List<ApArEntry> = readableDatabase.rawQuery(
        "SELECT * FROM apar ORDER BY date, id", null
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(
                ApArEntry(c.l("id"), c.s("date"), c.s("type"), c.s("party"), c.s("invoiceNo"),
                    c.s("description"), c.s("dueDate"), c.s("status"), c.d("amount"))
            )
        }
    }

    // ---- Bank transactions (parsed from statement PDFs) ----
    fun addBankTxn(t: BankTxn) = writableDatabase.insert("banktxn", null, ContentValues().apply {
        put("statement", t.statement); put("date", t.date); put("description", t.description)
        put("amount", t.amount); put("matched", t.matched)
    })

    fun setMatched(id: Long, matched: Boolean) {
        writableDatabase.update("banktxn",
            ContentValues().apply { put("matched", if (matched) 1 else 0) },
            "id=?", arrayOf(id.toString()))
    }

    fun clearBankTxns() { writableDatabase.delete("banktxn", null, null) }

    fun bankTxns(): List<BankTxn> = readableDatabase.rawQuery(
        "SELECT * FROM banktxn ORDER BY date, id", null
    ).use { c ->
        buildList {
            while (c.moveToNext()) add(
                BankTxn(c.l("id"), c.s("statement"), c.s("date"), c.s("description"),
                    c.d("amount"), c.i("matched"))
            )
        }
    }

    private fun Cursor.s(col: String) = getString(getColumnIndexOrThrow(col)) ?: ""
    private fun Cursor.d(col: String) = getDouble(getColumnIndexOrThrow(col))
    private fun Cursor.l(col: String) = getLong(getColumnIndexOrThrow(col))
    private fun Cursor.i(col: String) = getInt(getColumnIndexOrThrow(col))
}
