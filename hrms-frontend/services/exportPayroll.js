// S-27  Export payroll rows as CSV, Excel (.xlsx) or PDF.
//   rows    : [{ ...any fields }]
//   columns : [{ key: "gross", label: "Gross" }]   (only these columns are written, in this order)
// "xlsx" is loaded only when needed. PDF opens the browser print window: choose "Save as PDF".

const cell = (row, col) => {
  const v = row[col.key];
  return v === null || v === undefined ? "" : v;
};

const download = (blob, fileName) => {
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = fileName;
  document.body.appendChild(a);
  a.click();
  a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 10000);
};

const csvEscape = (v) => {
  const s = String(v);
  return /[",\n\r]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
};

const escapeHtml = (v) =>
  String(v).replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));

export async function exportPayroll({ format, rows, columns, fileName = "payroll", title = "Payroll report" }) {
  if (!columns.length) throw new Error("Select at least one column.");

  if (format === "csv") {
    const lines = [columns.map((c) => csvEscape(c.label)).join(",")];
    rows.forEach((r) => lines.push(columns.map((c) => csvEscape(cell(r, c))).join(",")));
    // BOM so Excel shows the rupee sign and other characters correctly
    download(new Blob(["﻿" + lines.join("\r\n")], { type: "text/csv;charset=utf-8" }), `${fileName}.csv`);
    return;
  }

  if (format === "excel") {
    const mod = await import("xlsx");
    const XLSX = mod.default ?? mod;
    const data = rows.map((r) => Object.fromEntries(columns.map((c) => [c.label, cell(r, c)])));
    const sheet = XLSX.utils.json_to_sheet(data);
    sheet["!cols"] = columns.map((c) => ({ wch: Math.max(12, c.label.length + 2) }));
    const book = XLSX.utils.book_new();
    XLSX.utils.book_append_sheet(book, sheet, "Payroll");
    XLSX.writeFile(book, `${fileName}.xlsx`);
    return;
  }

  if (format === "pdf") {
    const win = window.open("", "_blank");
    if (!win) throw new Error("The browser blocked the pop-up. Allow pop-ups for this site and try again.");
    const head = columns.map((c) => `<th>${escapeHtml(c.label)}</th>`).join("");
    const body = rows
      .map((r) => `<tr>${columns.map((c) => `<td>${escapeHtml(cell(r, c))}</td>`).join("")}</tr>`)
      .join("");
    win.document.write(`<!doctype html><html><head><title>${escapeHtml(title)}</title><style>
      body{font-family:Arial,sans-serif;padding:24px;color:#111}
      h1{font-size:18px;margin:0 0 12px}
      table{border-collapse:collapse;width:100%;font-size:12px}
      th,td{border:1px solid #bbb;padding:6px 8px;text-align:left}
      th{background:#eee}
    </style></head><body><h1>${escapeHtml(title)}</h1><table><thead><tr>${head}</tr></thead><tbody>${body}</tbody></table>
    <script>window.onload=function(){window.print();}</script></body></html>`);
    win.document.close();
    return;
  }

  throw new Error("Unknown export format.");
}
