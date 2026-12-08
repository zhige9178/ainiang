// 页面加载测试：用 jsdom 真跑一遍 index.html，看有没有脚本错误、卡片渲染出来没有
// 用法：node tools/loadcheck.js <index.html>
const fs = require("fs");
const { JSDOM, VirtualConsole } = require("jsdom");

const file = process.argv[2];
const html = fs.readFileSync(file, "utf8");
const vc = new VirtualConsole();
const errs = [];
vc.on("jsdomError", (e) => errs.push(String(e.message).split("\n")[0]));

const dom = new JSDOM(html, {
  runScripts: "dangerously",
  pretendToBeVisual: true,
  virtualConsole: vc,
  url: "http://localhost/",
});

setTimeout(() => {
  let d;
  try { d = dom.window.document; } catch (e) { d = null; }
  const cards = d ? d.querySelectorAll(".card").length : -1;
  const views = d ? d.querySelectorAll(".view").length : -1;
  const out = { cards, views, errCount: errs.length, errs: errs.slice(0, 3) };
  console.log(JSON.stringify(out));
  process.exit(cards > 0 && errs.length === 0 ? 0 : 1);
}, 1200);
