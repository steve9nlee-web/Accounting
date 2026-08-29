package com.accounting.quote.excel

import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Minimal, dependency-free XLSX writer.
 *
 * Produces a valid Office Open XML workbook with one sheet: a header row,
 * one row per record, and a TOTAL row at the bottom that uses real SUM()
 * formulas over the numeric columns, so the totals stay live when the file
 * is opened in Excel or Google Sheets.
 */
class Xlsx(private val sheetName: String) {

    sealed class Cell {
        data class Text(val v: String) : Cell()
        data class Num(val v: Double) : Cell()
        data class Formula(val f: String, val cached: Double) : Cell()
        object Empty : Cell()
    }

    private val rows = mutableListOf<List<Cell>>()
    private var headerCols = 0

    fun header(vararg titles: String) {
        headerCols = titles.size
        rows.add(titles.map { Cell.Text(it) })
    }

    fun row(vararg cells: Any?) {
        rows.add(cells.map {
            when (it) {
                null -> Cell.Empty
                is Double -> Cell.Num(it)
                is Int -> Cell.Num(it.toDouble())
                is Long -> Cell.Num(it.toDouble())
                else -> Cell.Text(it.toString())
            }
        })
    }

    /** Adds a TOTAL row: [label] in the first column, SUM formulas in [numericCols] (0-based). */
    fun totalRow(label: String, numericCols: List<Int>) {
        val firstData = 2               // row 1 is the header
        val lastData = rows.size        // last data row (1-based)
        val cells = MutableList<Cell>(maxOf(headerCols, numericCols.max() + 1)) { Cell.Empty }
        cells[0] = Cell.Text(label)
        for (col in numericCols) {
            val letter = colLetter(col)
            var sum = 0.0
            for (r in 1 until rows.size) {
                (rows[r].getOrNull(col) as? Cell.Num)?.let { sum += it.v }
            }
            cells[col] = if (lastData >= firstData)
                Cell.Formula("SUM($letter$firstData:$letter$lastData)", sum)
            else Cell.Num(0.0)
        }
        rows.add(cells)
    }

    fun writeTo(file: File) {
        ZipOutputStream(FileOutputStream(file)).use { zip ->
            zip.put("[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>""")
            zip.put("_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>""")
            zip.put("xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets><sheet name="${esc(sheetName)}" sheetId="1" r:id="rId1"/></sheets>
</workbook>""")
            zip.put("xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>""")
            zip.put("xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts>
<fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>
<borders count="1"><border/></borders>
<cellStyleXfs count="1"><xf/></cellStyleXfs>
<cellXfs count="3"><xf/><xf fontId="1" applyFont="1"/><xf numFmtId="4" applyNumberFormat="1"/></cellXfs>
<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
</styleSheet>""")
            zip.put("xl/worksheets/sheet1.xml", sheetXml())
        }
    }

    private fun sheetXml(): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { i, row ->
            val r = i + 1
            val bold = i == 0 || i == rows.size - 1   // header + total row in bold
            sb.append("""<row r="$r">""")
            row.forEachIndexed { c, cell ->
                val ref = "${colLetter(c)}$r"
                when (cell) {
                    is Cell.Text -> if (cell.v.isNotEmpty())
                        sb.append("""<c r="$ref"${if (bold) """ s="1"""" else ""} t="inlineStr"><is><t xml:space="preserve">${esc(cell.v)}</t></is></c>""")
                    is Cell.Num ->
                        sb.append("""<c r="$ref" s="2"><v>${cell.v}</v></c>""")
                    is Cell.Formula ->
                        sb.append("""<c r="$ref" s="2"><f>${esc(cell.f)}</f><v>${cell.cached}</v></c>""")
                    Cell.Empty -> {}
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun ZipOutputStream.put(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    companion object {
        fun colLetter(index: Int): String {
            var i = index
            val sb = StringBuilder()
            while (i >= 0) {
                sb.insert(0, ('A' + i % 26))
                i = i / 26 - 1
            }
            return sb.toString()
        }

        fun esc(s: String) = s
            .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&apos;")
    }
}
