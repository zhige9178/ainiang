const fs = require("fs");
const { minify } = require("terser");
const file = process.argv[2];
let html = fs.readFileSync(file, "utf8");
const m = html.match(/<script>([\s\S]*?)<\/script>/);
if (!m) { console.error("找不到 script"); process.exit(1); }
const code = m[1];
minify(code, {
  compress: { passes: 2, drop_console: true, dead_code: true },
  mangle: { toplevel: true },
  format: { comments: false }
}).then(res => {
  if (!res.code) { console.error("混淆失败"); process.exit(1); }
  html = html.replace(m[0], "<script>" + res.code + "</script>");
  fs.writeFileSync(file, html, "utf8");
  console.log("混淆完成：", code.length, "→", res.code.length);
}).catch(e => { console.error("混淆异常:", e.message); process.exit(1); });
