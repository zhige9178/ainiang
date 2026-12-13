#!/usr/bin/env python3
# 代码体检：看看有没有往"屎山"方向走。selfcheck 会调它。
# 用法：python3 tools/codecheck.py [index.html]
import io, re, sys
from collections import Counter

P = sys.argv[1] if len(sys.argv) > 1 else "/root/workspace/ainiang/app/assets/index.html"
s = io.open(P, encoding="utf-8").read()
lines = s.count("\n") + 1
js = re.findall(r"<script[^>]*>(.*?)</script>", s, re.S)
code = max(js, key=len) if js else ""   # 页面上有多块 script，取最长那块才是主程序
jsl = code.split("\n")
fns = re.findall(r"\n(?:async )?function ([A-Za-z_$][\w$]*)\s*\(", code)

# 最长函数：从声明行到下一个顶层声明
tops = [i for i, l in enumerate(jsl) if re.match(r"(?:async )?function |^/\* =====|^var [A-Z_]+ =", l)]
longest = ("", 0)
for i, l in enumerate(jsl):
    m = re.match(r"(?:async )?function ([A-Za-z_$][\w$]*)", l)
    if not m:
        continue
    nxt = [t for t in tops if t > i]
    end = nxt[0] if nxt else len(jsl)
    if end - i > longest[1]:
        longest = (m.group(1), end - i)

# 重复 6 行块
sl = [x.strip() for x in jsl]
blocks = Counter()
for i in range(len(sl) - 6):
    chunk = "\n".join(sl[i:i + 6])
    if len(chunk) > 120 and (chunk.count(";") + chunk.count("{")) > 2:
        blocks[chunk] += 1
dups = [c for c, n in blocks.items() if n > 1]

# 字面量键
_lit = set(re.findall(r'localStorage\.(?:getItem|setItem|removeItem)\("([A-Za-z_][\w]*)', code))
# KEY 表里定义的键（2026-12-10 起所有键集中在那儿）
_kt = re.search(r"var KEY = \{([\s\S]*?)\n\};", code)
_keytab = set()
if _kt:
    _keytab = set(re.findall(r"^\s{2}([a-z_]+)\s*:", _kt.group(1), re.M))
keys = _lit | _keytab

# 预警线（超过就打 WARN，不是硬失败）
LIM = {
    "总行数":   (lines, 12000),
    "最长函数": (longest[1], 300),
    "重复块":   (len(dups), 20),
    "存储键":   (len(keys), 80),
    "体积KB":   (len(s.encode()) // 1024, 7168),
}
warn = []
print("  总行数     %-7d 预警线 %d" % (lines, LIM["总行数"][1]))
print("  JS 行数    %d" % len(jsl))
print("  函数个数   %d" % len(fns))
print("  最长函数   %s %d 行   预警线 %d" % (longest[0], longest[1], LIM["最长函数"][1]))
print("  重复块     %-7d 预警线 %d" % (len(dups), LIM["重复块"][1]))
print("  存储键     %-7d 预警线 %d" % (len(keys), LIM["存储键"][1]))
print("  体积       %d KB  预警线 %d" % (len(s.encode()) // 1024, LIM["体积KB"][1]))
for k, (v, lim) in LIM.items():
    if v > lim:
        warn.append("%s 到 %d，超过预警线 %d" % (k, v, lim))
for w in warn:
    print("  WARN " + w)
if not warn:
    print("  OK   规模正常，离屎山还远")
sys.exit(0)
