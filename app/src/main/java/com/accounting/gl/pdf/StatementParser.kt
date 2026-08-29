package com.accounting.gl.pdf

import android.content.Context
import android.net.Uri
import com.accounting.gl.db.BankTxn
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper

/**
 * Extracts transactions from an uploaded bank statement PDF.
 *
 * Bank statement layouts vary widely, so this uses a tolerant line-based
 * heuristic: any line that starts with a recognizable date and ends with a
 * money amount is treated as one transaction row. Supported date shapes:
 * 01/02/2026, 01-02-2026, 2026-02-01, 01 Feb 2026, Feb 01 2026.
 * Amounts may use comma thousands separators, a minus sign, parentheses
 * for negatives, or a trailing DR/CR marker.
 */
object StatementParser {

    private val datePatterns = listOf(
        Regex("""^\d{1,2}[/-]\d{1,2}[/-]\d{2,4}"""),
        Regex("""^\d{4}-\d{2}-\d{2}"""),
        Regex("""^\d{1,2}\s+[A-Za-z]{3,9}\.?\s+\d{2,4}"""),
        Regex("""^[A-Za-z]{3,9}\.?\s+\d{1,2},?\s+\d{2,4}""")
    )

    // Amount at end of line, e.g. "1,234.56", "-500.00", "(45.00)", "120.00 DR"
    private val amountAtEnd =
        Regex("""\(?-?\$?\s?\d{1,3}(?:,\d{3})*(?:\.\d{1,2})?\)?\s*(?:DR|CR|Dr|Cr)?\s*$""")

    fun parse(context: Context, uri: Uri, statementName: String): List<BankTxn> {
        PDFBoxResourceLoader.init(context.applicationContext)
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            PDDocument.load(input).use { doc -> PDFTextStripper().getText(doc) }
        } ?: return emptyList()

        val txns = mutableListOf<BankTxn>()
        for (raw in text.lines()) {
            val line = raw.trim()
            if (line.length < 8) continue
            val dateMatch = datePatterns.firstNotNullOfOrNull { it.find(line) } ?: continue
            val amountMatch = amountAtEnd.find(line) ?: continue
            val amount = parseAmount(amountMatch.value) ?: continue

            val desc = line
                .removePrefix(dateMatch.value)
                .removeSuffix(amountMatch.value)
                .trim()
                .trim('-', '|')
                .trim()
            if (desc.isEmpty()) continue

            txns.add(BankTxn(0, statementName, dateMatch.value.trim(), desc, amount, 0))
        }
        return txns
    }

    private fun parseAmount(s: String): Double? {
        var t = s.trim()
        var negative = false
        if (t.endsWith("DR", ignoreCase = true)) { negative = true; t = t.dropLast(2).trim() }
        else if (t.endsWith("CR", ignoreCase = true)) { t = t.dropLast(2).trim() }
        if (t.startsWith("(") && t.endsWith(")")) { negative = true; t = t.substring(1, t.length - 1) }
        t = t.replace(",", "").replace("$", "").trim()
        val v = t.toDoubleOrNull() ?: return null
        return if (negative) -kotlin.math.abs(v) else v
    }
}
