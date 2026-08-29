package com.accounting.gl.ui

import android.content.Context
import android.text.InputType
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.accounting.gl.R
import com.accounting.gl.db.Db
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun money(v: Double): String = String.format(Locale.US, "%,.2f", v)

/** Programmatic form dialog: labeled fields stacked vertically, OK / Cancel. */
class Form(private val ctx: Context) {
    private val container = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        val pad = (20 * ctx.resources.displayMetrics.density).toInt()
        setPadding(pad, pad / 2, pad, 0)
    }

    private fun label(text: String) {
        container.addView(TextView(ctx).apply {
            this.text = text
            textSize = 13f
            val top = (10 * ctx.resources.displayMetrics.density).toInt()
            setPadding(0, top, 0, 0)
        })
    }

    fun text(labelText: String, prefill: String = ""): EditText {
        label(labelText)
        val e = EditText(ctx).apply { setText(prefill) }
        container.addView(e)
        return e
    }

    fun number(labelText: String): EditText {
        label(labelText)
        val e = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or
                InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
        }
        container.addView(e)
        return e
    }

    fun spinner(labelText: String, options: List<String>): Spinner {
        label(labelText)
        val s = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item, options)
        }
        container.addView(s)
        return s
    }

    /** [onOk] returns true to close the dialog, false to keep it open (validation failed). */
    fun show(title: String, onOk: () -> Boolean) {
        val dialog = AlertDialog.Builder(ctx)
            .setTitle(title)
            .setView(ScrollView(ctx).apply { addView(container) })
            .setPositiveButton("Save", null)
            .setNegativeButton("Cancel", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                if (onOk()) dialog.dismiss()
            }
        }
        dialog.show()
    }
}

data class Row(val title: String, val subtitle: String, val amount: String)

class RowAdapter : RecyclerView.Adapter<RowAdapter.VH>() {
    var rows: List<Row> = emptyList()
        set(value) { field = value; notifyDataSetChanged() }
    var onClick: ((Int) -> Unit)? = null

    class VH(v: android.view.View) : RecyclerView.ViewHolder(v) {
        val title: TextView = v.findViewById(R.id.rowTitle)
        val subtitle: TextView = v.findViewById(R.id.rowSubtitle)
        val amount: TextView = v.findViewById(R.id.rowAmount)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_row, parent, false))

    override fun getItemCount() = rows.size

    override fun onBindViewHolder(h: VH, pos: Int) {
        val r = rows[pos]
        h.title.text = r.title
        h.subtitle.text = r.subtitle
        h.amount.text = r.amount
        h.itemView.setOnClickListener { onClick?.invoke(h.bindingAdapterPosition) }
    }
}

/** Base for the book screens: title + running total + list + FAB to add a record. */
abstract class BookActivity : AppCompatActivity() {
    protected lateinit var db: Db
    protected val adapter = RowAdapter()

    abstract val screenTitle: String
    abstract fun loadRows(): Pair<List<Row>, String>   // rows + total line
    abstract fun onAdd()

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_list)
        db = Db(this)
        findViewById<TextView>(R.id.listTitle).text = screenTitle
        findViewById<RecyclerView>(R.id.recycler).apply {
            layoutManager = LinearLayoutManager(this@BookActivity)
            adapter = this@BookActivity.adapter
        }
        findViewById<FloatingActionButton>(R.id.fab).setOnClickListener { onAdd() }
        refresh()
    }

    protected fun refresh() {
        val (rows, total) = loadRows()
        adapter.rows = rows
        findViewById<TextView>(R.id.listTotal).text = total
    }

    protected fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
