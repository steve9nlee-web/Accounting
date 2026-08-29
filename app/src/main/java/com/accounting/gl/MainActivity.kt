package com.accounting.gl

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.accounting.gl.db.Db
import com.accounting.gl.drive.DriveSync
import com.accounting.gl.excel.Books
import com.google.android.gms.auth.UserRecoverableAuthException
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var db: Db
    private lateinit var status: TextView
    private lateinit var signInClient: GoogleSignInClient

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

        signInClient = GoogleSignIn.getClient(this,
            GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail()
                .requestScopes(Scope("https://www.googleapis.com/auth/drive.file"))
                .build())

        fun open(cls: Class<*>) = startActivity(Intent(this, cls))
        findViewById<Button>(R.id.btnAccounts).setOnClickListener { open(AccountsActivity::class.java) }
        findViewById<Button>(R.id.btnCashBook).setOnClickListener { open(CashBookActivity::class.java) }
        findViewById<Button>(R.id.btnJournal).setOnClickListener { open(JournalActivity::class.java) }
        findViewById<Button>(R.id.btnApAr).setOnClickListener { open(ApArActivity::class.java) }
        findViewById<Button>(R.id.btnBankRec).setOnClickListener { open(BankRecActivity::class.java) }

        findViewById<Button>(R.id.btnExport).setOnClickListener { exportBooks() }
        findViewById<Button>(R.id.btnSync).setOnClickListener { syncToDrive() }
    }

    private fun exportBooks() {
        setStatus("Exporting…")
        CoroutineScope(Dispatchers.IO).launch {
            val msg = try {
                val files = Books.exportAll(this@MainActivity, db)
                "Exported ${files.size} workbooks to:\n${Books.dir(this@MainActivity).absolutePath}\n" +
                    files.joinToString("\n") { "  • ${it.name}" }
            } catch (e: Exception) {
                "Export failed: ${e.message}"
            }
            withContext(Dispatchers.Main) { setStatus(msg) }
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
        setStatus("Exporting books and uploading to Google Drive / GL…")
        CoroutineScope(Dispatchers.IO).launch {
            val msg = try {
                val files = Books.exportAll(this@MainActivity, db)
                val results = DriveSync(this@MainActivity, account).uploadAll(files)
                "Google Drive sync (folder: GL)\n" + results.joinToString("\n") { "  • $it" }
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
}
