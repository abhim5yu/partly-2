package com.partspicker.app

/** Pulls the spreadsheet id out of any Google Sheets link. */
fun sheetIdOf(url: String): String? =
    Regex("/spreadsheets/(?:u/\\d+/)?d/([A-Za-z0-9_-]+)").find(url)?.groupValues?.get(1)

/** Accept only HTTPS links on the canonical Google Sheets host. */
fun isValidGoogleSheetsUrl(value: String): Boolean = try {
    val uri = java.net.URI(value.trim())
    uri.scheme.equals("https", ignoreCase = true) &&
        uri.host.equals("docs.google.com", ignoreCase = true) &&
        uri.userInfo == null &&
        (uri.port == -1 || uri.port == 443) &&
        sheetIdOf(uri.path) != null
} catch (_: Exception) {
    false
}

/** Pulls the tab id (gid) out of a Google Sheets link, if there is one. */
fun sheetGidOf(url: String): String? =
    Regex("[#&?]gid=(\\d+)").find(url)?.groupValues?.get(1)

/** 1 -> "A", 2 -> "B", 27 -> "AA". */
fun colLetter(n: Int): String {
    var x = n
    var s = ""
    while (x > 0) {
        val r = (x - 1) % 26
        s = ('A' + r) + s
        x = (x - 1) / 26
    }
    return s
}

/** "A" -> 1, "B" -> 2, "AA" -> 27. Anything that isn't letters -> 0. */
fun colIndex(letters: String): Int {
    var n = 0
    for (ch in letters.uppercase()) {
        if (ch !in 'A'..'Z') return 0
        n = n * 26 + (ch - 'A' + 1)
    }
    return n
}

/** The Google Apps Script the person pastes into script.google.com (with their private token filled in). */
fun appsScriptSource(token: String): String = APPS_SCRIPT.replace("__TOKEN__", token)

private val APPS_SCRIPT = """
// Parts Picker - Google Sheets bridge.
// Paste this into script.google.com, then Deploy > New deployment > Web app
// (Execute as: Me, Who has access: Anyone).
// Requests use POST so the private token is not placed in the URL.
var TOKEN = '__TOKEN__';

function doGet(e) {
  return json_({ ok: false, error: 'This bridge now requires POST. Copy the latest script from the app and redeploy it.' });
}

function doPost(e) {
  var p = (e && e.parameter) || {};
  try {
    if (!p.token || p.token !== TOKEN) throw new Error('Wrong token - copy the script from the app again.');
    var action = p.action || 'read';
    var sh = getSheet_(p.id, p.gid);
    var res;

    if (action === 'read') {
      res = readAll_(sh);
    } else if (action === 'add') {
      res = withWriteLock_(function() {
        var requestId = String(p.requestId || '');
        if (!/^[A-Za-z0-9_-]{16,80}$/.test(requestId)) {
          throw new Error('Invalid or missing request id. Copy the latest script from the app and redeploy it.');
        }
        var properties = PropertiesService.getScriptProperties();
        var propertyKey = 'parts_picker_request_' + requestId;
        var previous = properties.getProperty(propertyKey);
        if (previous) {
          var cached = JSON.parse(previous);
          delete cached.savedAt;
          return cached;
        }

        var cols = parseArray_(p.cols, 'columns');
        var vals = parseArray_(p.vals, 'values');
        validateCells_(sh, cols, vals);
        var result = addRow_(sh, cols, vals);
        pruneRequestKeys_(properties);
        result.savedAt = Date.now();
        properties.setProperty(propertyKey, JSON.stringify(result));
        return result;
      });
    } else if (action === 'note') {
      res = withWriteLock_(function() {
        var col = Number(p.col);
        if (!Number.isInteger(col) || col < 1 || col > sh.getMaxColumns()) {
          throw new Error('Invalid column.');
        }
        return addNote_(sh, col, String(p.text || ''));
      });
    } else if (action === 'update') {
      res = withWriteLock_(function() {
        var row = Number(p.row);
        var cols = parseArray_(p.cols, 'columns');
        var vals = parseArray_(p.vals, 'values');
        if (!Number.isInteger(row) || row < 2 || row > sh.getMaxRows()) {
          throw new Error('Invalid row.');
        }
        validateCells_(sh, cols, vals);
        return updateRow_(sh, row, cols, vals);
      });
    } else {
      throw new Error('Unknown action.');
    }

    res.ok = true;
    return json_(res);
  } catch (err) {
    return json_({ ok: false, error: String(err && err.message ? err.message : err) });
  }
}

function json_(value) {
  return ContentService.createTextOutput(JSON.stringify(value))
    .setMimeType(ContentService.MimeType.JSON);
}

function withWriteLock_(callback) {
  var lock = LockService.getScriptLock();
  lock.waitLock(10000);
  try {
    return callback();
  } finally {
    lock.releaseLock();
  }
}

function parseArray_(raw, label) {
  var value;
  try {
    value = JSON.parse(raw || '');
  } catch (e) {
    throw new Error('Invalid ' + label + '.');
  }
  if (!Array.isArray(value)) throw new Error('Invalid ' + label + '.');
  return value;
}

function validateCells_(sh, cols, vals) {
  if (cols.length === 0 || cols.length !== vals.length) {
    throw new Error('Columns and values do not match.');
  }
  var seen = {};
  for (var i = 0; i < cols.length; i++) {
    if (!Number.isInteger(cols[i]) || cols[i] < 1 || cols[i] > sh.getMaxColumns()) {
      throw new Error('Invalid column.');
    }
    if (seen[cols[i]]) throw new Error('Duplicate columns are not allowed.');
    seen[cols[i]] = true;
    if (typeof vals[i] !== 'string' || vals[i].length > 5000) {
      throw new Error('Each value must be text no longer than 5000 characters.');
    }
  }
}

function pruneRequestKeys_(properties) {
  var all = properties.getProperties();
  var cutoff = Date.now() - 24 * 60 * 60 * 1000;
  var recent = [];
  Object.keys(all).forEach(function(key) {
    if (key.indexOf('parts_picker_request_') !== 0) return;
    try {
      var entry = JSON.parse(all[key]);
      if (!entry || !entry.savedAt || entry.savedAt < cutoff) {
        properties.deleteProperty(key);
      } else {
        recent.push({ key: key, savedAt: entry.savedAt });
      }
    } catch (e) {
      properties.deleteProperty(key);
    }
  });
  recent.sort(function(a, b) { return a.savedAt - b.savedAt; });
  while (recent.length > 249) {
    properties.deleteProperty(recent.shift().key);
  }
}

function getSheet_(id, gid) {
  if (!id) throw new Error('Missing spreadsheet id.');
  var ss;
  try {
    ss = SpreadsheetApp.openById(id);
  } catch (e) {
    throw new Error('Cannot open this file. If it is an Excel (.xlsx) file, open it in Google Sheets, use File > Save as Google Sheets, then add the new link in the app.');
  }
  var sheets = ss.getSheets();
  if (!sheets.length) throw new Error('This spreadsheet has no tabs.');
  if (gid) {
    for (var i = 0; i < sheets.length; i++) {
      if (String(sheets[i].getSheetId()) === String(gid)) return sheets[i];
    }
    throw new Error('The selected tab no longer exists. Check the Google Sheets link.');
  }
  return sheets[0];
}

function readAll_(sh) {
  var r = sh.getLastRow(), c = sh.getLastColumn();
  return {
    title: sh.getParent().getName(),
    tab: sh.getName(),
    values: (r > 0 && c > 0) ? sh.getRange(1, 1, r, c).getDisplayValues() : []
  };
}

// First row after the header that is blank across the sheet.
function firstBlankRow_(sh) {
  var n = sh.getMaxRows();
  if (n < 2) throw new Error('The sheet has no data rows.');
  var width = Math.min(sh.getMaxColumns(), Math.max(sh.getLastColumn(), 26));
  var rng = sh.getRange(2, 1, n - 1, width);
  var values = rng.getValues(), formulas = rng.getFormulas();
  for (var i = 0; i < values.length; i++) {
    var blank = true;
    for (var j = 0; j < values[i].length; j++) {
      if (values[i][j] !== '' || formulas[i][j] !== '') { blank = false; break; }
    }
    if (blank) return i + 2;
  }
  throw new Error('No empty row left in this sheet.');
}

function addRow_(sh, cols, vals) {
  var row = firstBlankRow_(sh);
  var written = 0;
  for (var k = 0; k < cols.length; k++) {
    var s = String(vals[k] === null || vals[k] === undefined ? '' : vals[k]).trim();
    if (s === '') continue;
    var cell = sh.getRange(row, cols[k]);
    if (cell.getFormula() !== '') continue;
    var colVals = sh.getRange(2, cols[k], sh.getMaxRows() - 1, 1).getValues();
    var asNum = null;
    for (var i = 0; i < colVals.length; i++) {
      if (colVals[i][0] !== '') { asNum = typeof colVals[i][0] === 'number'; break; }
    }
    if (asNum === null) asNum = /^[-+]?\d+(\.\d+)?${'$'}/.test(s) && !/^[-+]?0\d/.test(s);
    if (asNum && !isNaN(Number(s))) {
      cell.setValue(Number(s));
    } else {
      cell.setNumberFormat('@');
      cell.setValue(/^[\s]*[=+\-@]/.test(s) ? "'" + s : s);
    }
    written++;
  }
  if (written === 0) throw new Error('No values were written. Check the selected columns.');
  return { row: row, written: written };
}

function updateRow_(sh, row, cols, vals) {
  var written = 0;
  for (var k = 0; k < cols.length; k++) {
    var s = String(vals[k] === null || vals[k] === undefined ? '' : vals[k]).trim();
    var cell = sh.getRange(row, cols[k]);
    if (cell.getFormula() !== '') continue;
    if (s === '') { cell.clearContent(); written++; continue; }
    var colVals = sh.getRange(2, cols[k], sh.getMaxRows() - 1, 1).getValues();
    var asNum = null;
    for (var i = 0; i < colVals.length; i++) {
      if (colVals[i][0] !== '') { asNum = typeof colVals[i][0] === 'number'; break; }
    }
    if (asNum === null) asNum = /^[-+]?\d+(\.\d+)?${'$'}/.test(s) && !/^[-+]?0\d/.test(s);
    if (asNum && !isNaN(Number(s))) {
      cell.setValue(Number(s));
    } else {
      cell.setNumberFormat('@');
      cell.setValue(/^[\s]*[=+\-@]/.test(s) ? "'" + s : s);
    }
    written++;
  }
  return { row: row, written: written };
}

function addNote_(sh, col, text) {
  var row = firstBlankRow_(sh);
  var cell = sh.getRange(row, col);
  if (cell.getFormula() !== '') throw new Error('That cell holds a formula - pick another column.');
  cell.setNumberFormat('@');
  cell.setValue(/^[\s]*[=+\-@]/.test(text) ? "'" + text : text);
  return { row: row, written: 1 };
}
"""
