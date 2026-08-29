package com.accounting.quote

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.accounting.quote.db.Db
import com.accounting.quote.db.QuoteRow
import com.accounting.quote.drive.DriveSync
import com.accounting.quote.excel.Book
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var db: Db
    private lateinit var status: TextView
    private lateinit var itemsBox: LinearLayout
    private lateinit var totalView: TextView
    private lateinit var signInClient: GoogleSignInClient

    /** Line items of the quotation being built (not yet saved). */
    private val pending = mutableListOf<QuoteRow>()

    private val signInLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) {
            val account = GoogleSignIn.getLastSignedInAccount(this)
            if (account?.account != null) startUpload() else setStatus("Google sign-in was cancelled.")
        }

    private val consentLauncher =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) {
            startUpload()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        db = Db(this)
        status = findViewById(R.id.status)
        itemsBox = findViewById(R.id.itemsBox)
        totalView = findViewById(R.id.totalView)

        signInClient = GoogleSignIn.getClient(this,
            GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .requestScopes(Scope("https://www.googleapis.com/auth/drive.file"))
                .build())

        fun spinner(id: Int, values: Array<String>): Spinner =
            findViewById<Spinner>(id).apply {
                adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, values)
            }
        spinner(R.id.spService, arrayOf("Run Locally", "n8n", "Web Hosting"))
        spinner(R.id.spBackup, arrayOf("No", "Yes"))
        spinner(R.id.spPlan, arrayOf("One-Off", "Yearly"))

        findViewById<Button>(R.id.btnAdd).setOnClickListener { addItem() }
        findViewById<Button>(R.id.btnSave).setOnClickListener { saveQuotation() }
        findViewById<Button>(R.id.btnSync).setOnClickListener { syncToDrive() }
        findViewById<Button>(R.id.btnHistory).setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }
    }

    private fun text(id: Int) = findViewById<EditText>(id).text.toString().trim()
    private fun num(id: Int, default: Double = 0.0) = text(id).toDoubleOrNull() ?: default

    private fun addItem() {
        val category = text(R.id.edCategory)
        val unitPrice = num(R.id.edUnitPrice)
        if (unitPrice <= 0.0) { setStatus("Enter a unit price for the item."); return }
        val qty = num(R.id.edQty, 1.0).let { if (it <= 0.0) 1.0 else it }
        val row = QuoteRow(
            id = 0,
            date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
            quoteNo = "",                                    // assigned on save
            customer = text(R.id.edCustomer),
            service = findViewById<Spinner>(R.id.spService).selectedItem.toString(),
            category = category,
            timeSpend = num(R.id.edTimeSpend),
            backup = findViewById<Spinner>(R.id.spBackup).selectedItem.toString(),
            plan = findViewById<Spinner>(R.id.spPlan).selectedItem.toString(),
            unitPrice = unitPrice,
            qty = qty,
            amount = unitPrice * qty,
        )
        pending.add(row)
        findViewById<EditText>(R.id.edCategory).setText("")
        findViewById<EditText>(R.id.edTimeSpend).setText("")
        findViewById<EditText>(R.id.edUnitPrice).setText("")
        findViewById<EditText>(R.id.edQty).setText("")
        renderPending()
    }

    @SuppressLint("SetTextI18n")
    private fun renderPending() {
        itemsBox.removeAllViews()
        pending.forEach { row ->
            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 8, 0, 8)
            }
            line.addView(TextView(this).apply {
                text = "${row.service} · ${row.category.ifEmpty { "-" }} · ${row.timeSpend} hrs · " +
                    "Backup: ${row.backup} · ${row.plan}\n" +
                    "${money(row.unitPrice)} × ${trim(row.qty)} = ${money(row.amount)}"
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            line.addView(Button(this).apply {
                text = "✕"
                minWidth = 0; minimumWidth = 0
                setOnClickListener { pending.remove(row); renderPending() }
            })
            itemsBox.addView(line)
        }
        totalView.text = "Quotation total: ${money(pending.sumOf { it.amount })}" +
            if (pending.isEmpty()) "" else "  (${pending.size} item${if (pending.size > 1) "s" else ""})"
        itemsBox.visibility = if (pending.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun saveQuotation() {
        if (pending.isEmpty()) { setStatus("Add at least one item first."); return }
        setStatus("Saving…")
        val rows = pending.toList()
        CoroutineScope(Dispatchers.IO).launch {
            val msg = try {
                val quoteNo = db.nextQuoteNo(SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()))
                rows.forEach { db.insert(it.copy(quoteNo = quoteNo)) }
                val file = Book.export(this@MainActivity, db)
                "Saved $quoteNo (${rows.size} rows) and updated:\n${file.absolutePath}\n" +
                    "Tap \"Sync to Google Drive\" to upload."
            } catch (e: Exception) {
                "Save failed: ${e.message}"
            }
            withContext(Dispatchers.Main) {
                pending.clear()
                renderPending()
                setStatus(msg)
            }
        }
    }

    private fun syncToDrive() {
        val account = GoogleSignIn.getLastSignedInAccount(this)
        if (account?.account == null) {
            setStatus("Signing in to Google…")
            signInLauncher.launch(signInClient.signInIntent)
        } else {
            startUpload()
        }
    }

    private fun startUpload() {
        val account = GoogleSignIn.getLastSignedInAccount(this)?.account
        if (account == null) { setStatus("Not signed in."); return }
        setStatus("Uploading ${Book.FILE_NAME} to Google Drive / Quotations…")
        CoroutineScope(Dispatchers.IO).launch {
            val msg = try {
                val file = Book.export(this@MainActivity, db)
                val results = DriveSync(this@MainActivity, account).uploadAll(listOf(file))
                "Google Drive sync (folder: Quotations)\n" + results.joinToString("\n") { "  • $it" }
            } catch (e: UserRecoverableAuthException) {
                withContext(Dispatchers.Main) { consentLauncher.launch(e.intent) }
                "Waiting for Google Drive permission…"
            } catch (e: Exception) {
                "Sync failed: ${e.message}"
            }
            withContext(Dispatchers.Main) { setStatus(msg) }
        }
    }

    private fun setStatus(msg: String) {
        status.text = msg
        Toast.makeText(this, msg.lineSequence().first(), Toast.LENGTH_SHORT).show()
    }

    companion object {
        fun money(v: Double): String = "%,.2f".format(v)
        fun trim(v: Double): String = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
    }
}
