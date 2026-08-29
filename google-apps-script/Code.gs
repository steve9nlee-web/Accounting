/**
 * AP Ledger — Google Drive sync backend (Google Apps Script)
 *
 * Receives data from the AP Ledger Android app and writes every record
 * row-by-row into the Google Spreadsheet "AP" in your Drive, one sheet (tab)
 * per module: Suppliers, Supplier Invoices, Stock Movements, Stock Balance,
 * Payments, Credit Notes, Debit Notes, Aging, Statements. Each sheet gets a
 * bold TOTAL row at the bottom that sums the numeric columns with live SUM
 * formulas.
 *
 * SETUP (one time, ~2 minutes):
 *  1. Go to https://script.google.com and create a New project.
 *  2. Delete the default code and paste this whole file. Save.
 *  3. Deploy > New deployment > type: Web app.
 *       - Execute as: Me
 *       - Who has access: Anyone
 *  4. Copy the Web app URL (ends with /exec) and paste it into the
 *     AP Ledger app under Settings > Google Drive Sync.
 *
 * The spreadsheet "AP" is created automatically in My Drive on the first
 * sync. You can download it any time as a real .xlsx file via
 * File > Download > Microsoft Excel in Google Sheets.
 */

var SPREADSHEET_NAME = 'AP';

function doGet() {
  return json_({ ok: true, status: 'AP Ledger sync endpoint is running', spreadsheet: getSpreadsheet_().getUrl() });
}

function doPost(e) {
  try {
    var body = JSON.parse(e.postData.contents);
    if (body.action !== 'sync' || !body.tables) {
      return json_({ ok: false, error: 'Unsupported request' });
    }
    var ss = getSpreadsheet_();
    var order = ['Suppliers', 'Supplier Invoices', 'Stock Movements', 'Stock Balance', 'Payments', 'Credit Notes', 'Debit Notes', 'Aging', 'Statements'];
    var names = order.filter(function (n) { return body.tables[n]; })
      .concat(Object.keys(body.tables).filter(function (n) { return order.indexOf(n) === -1; }));

    names.forEach(function (name) {
      writeTable_(ss, name, body.tables[name]);
    });

    // remove the default empty "Sheet1" if it is still around
    var s1 = ss.getSheetByName('Sheet1');
    if (s1 && ss.getSheets().length > 1 && s1.getLastRow() === 0) ss.deleteSheet(s1);

    return json_({ ok: true, spreadsheetUrl: ss.getUrl(), syncedAt: new Date().toISOString() });
  } catch (err) {
    return json_({ ok: false, error: String(err && err.message ? err.message : err) });
  }
}

function getSpreadsheet_() {
  var props = PropertiesService.getScriptProperties();
  var id = props.getProperty('SPREADSHEET_ID');
  if (id) {
    try { return SpreadsheetApp.openById(id); } catch (e) { /* deleted — recreate below */ }
  }
  var ss = SpreadsheetApp.create(SPREADSHEET_NAME);
  props.setProperty('SPREADSHEET_ID', ss.getId());
  return ss;
}

function writeTable_(ss, name, table) {
  var headers = table.headers || [];
  var rows = table.rows || [];
  var totals = table.totals || []; // zero-based column indexes to sum

  var sheet = ss.getSheetByName(name) || ss.insertSheet(name);
  sheet.clearContents();
  sheet.clearFormats();
  if (!headers.length) return;

  var width = headers.length;
  // header
  sheet.getRange(1, 1, 1, width).setValues([headers])
    .setFontWeight('bold').setBackground('#1f3d7a').setFontColor('#ffffff');
  sheet.setFrozenRows(1);

  // data rows, one record per row
  if (rows.length) {
    var norm = rows.map(function (r) {
      var out = r.slice(0, width);
      while (out.length < width) out.push('');
      return out;
    });
    sheet.getRange(2, 1, norm.length, width).setValues(norm);
  }

  // TOTAL row at the bottom with live SUM formulas over the numeric columns
  var totalRow = rows.length + 2;
  sheet.getRange(totalRow, 1).setValue('TOTAL');
  totals.forEach(function (colIdx) {
    var col = colIdx + 1;
    var letter = columnLetter_(col);
    var formula = rows.length
      ? '=SUM(' + letter + '2:' + letter + (totalRow - 1) + ')'
      : '=0';
    sheet.getRange(totalRow, col).setFormula(formula);
  });
  sheet.getRange(totalRow, 1, 1, width)
    .setFontWeight('bold').setBackground('#e8edf7').setBorder(true, null, null, null, null, null);

  // number formatting for totalled columns
  totals.forEach(function (colIdx) {
    if (rows.length) sheet.getRange(2, colIdx + 1, rows.length + 1, 1).setNumberFormat('#,##0.00');
    else sheet.getRange(totalRow, colIdx + 1).setNumberFormat('#,##0.00');
  });

  for (var c = 1; c <= width; c++) sheet.autoResizeColumn(c);
}

function columnLetter_(col) {
  var s = '';
  while (col > 0) {
    var m = (col - 1) % 26;
    s = String.fromCharCode(65 + m) + s;
    col = Math.floor((col - 1) / 26);
  }
  return s;
}

function json_(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj))
    .setMimeType(ContentService.MimeType.JSON);
}
