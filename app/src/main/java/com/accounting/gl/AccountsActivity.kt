package com.accounting.gl

import com.accounting.gl.db.Account
import com.accounting.gl.ui.BookActivity
import com.accounting.gl.ui.Form
import com.accounting.gl.ui.Row

class AccountsActivity : BookActivity() {
    override val screenTitle = "Accounts Structure"

    override fun loadRows(): Pair<List<Row>, String> {
        val accounts = db.accounts()
        val rows = accounts.map { Row("${it.code}  ${it.name}", it.description, it.type) }
        return rows to "Total accounts: ${accounts.size}"
    }

    override fun onAdd() {
        val f = Form(this)
        val code = f.text("Account code (e.g. 5150)")
        val name = f.text("Account name")
        val type = f.spinner("Type", listOf("Asset", "Liability", "Equity", "Income", "Expense"))
        val desc = f.text("Description")
        f.show("New Account") {
            if (code.text.isBlank() || name.text.isBlank()) {
                toast("Code and name are required"); return@show false
            }
            if (db.accounts().any { it.code == code.text.toString().trim() }) {
                toast("Account code already exists"); return@show false
            }
            db.addAccount(Account(0, code.text.toString().trim(), name.text.toString().trim(),
                type.selectedItem.toString(), desc.text.toString().trim()))
            refresh(); true
        }
    }
}
