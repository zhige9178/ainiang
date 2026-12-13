#!/usr/bin/env python3
# 结构分层体检：找出"既碰存储又碰 DOM"的函数。
# 理想的分层是——领域逻辑不碰 DOM，视图不碰存储，两者只在接线层见面。
# 混在一起的函数一次加功能就要改四个地方，是"加功能变难"的根。
# 用法：python3 tools/structcheck.py [index.html]
import io, re, sys

P = sys.argv[1] if len(sys.argv) > 1 else "/root/workspace/ainiang/app/assets/index.html"
s = io.open(P, encoding="utf-8").read()

# 只扫第二块 script（主程序）
blocks = re.findall(r"<script[^>]*>(.*?)</script>", s, re.S)
code = max(blocks, key=len) if blocks else ""
lines = code.split("\n")

def func_spans(lines):
    """粗粒度切函数：从 function xxx( 开始，按大括号配平找结束"""
    out = []
    for i, ln in enumerate(lines):
        m = re.match(r"\s*(?:async\s+)?function\s+([A-Za-z_$][\w$]*)\s*\(", ln)
        if not m:
            continue
        name = m.group(1)
        depth = 0
        started = False
        for j in range(i, min(i + 600, len(lines))):
            for ch in lines[j]:
                if ch == "{":
                    depth += 1; started = True
                elif ch == "}":
                    depth -= 1
            if started and depth <= 0:
                out.append((name, i, j))
                break
    return out

spans = func_spans(lines)
STORAGE = re.compile(r"localStorage\.|KEY\.[a-z_]", re.I)
DOM = re.compile(r"document\.|\$\(|innerHTML|classList|querySelector")

mixed, pure_logic, pure_view, plain = [], 0, 0, 0
for name, a, b in spans:
    body = "\n".join(lines[a:b+1])
    has_s = bool(STORAGE.search(body))
    has_d = bool(DOM.search(body))
    n = b - a + 1
    if has_s and has_d:
        mixed.append((name, n))
    elif has_s:
        pure_logic += 1
    elif has_d:
        pure_view += 1
    else:
        plain += 1

total = len(spans)
print("  函数总数 %d" % total)
print("  纯逻辑（只碰存储/数据）  %d" % pure_logic)
print("  纯视图（只碰 DOM）      %d" % pure_view)
print("  都不碰（工具/常量）      %d" % plain)
print("  混在一起（存储+DOM）     %d  %.0f%%" % (len(mixed), len(mixed)*100.0/max(1,total)))

mixed.sort(key=lambda x: -x[1])
if mixed:
    print("")
    print("  混合最多的十个（这些是重构目标）：")
    for name, n in mixed[:10]:
        print("    %-26s %3d 行" % (name, n))

# 判据：混合比例超过 25% 说明分层是坏的
ratio = len(mixed)*100.0/max(1,total)
if ratio > 25:
    print("")
    print("  \033[33mWARN\033[0m 混合函数占 %.0f%%，加功能会越来越难" % ratio)
    sys.exit(0)   # 警告不阻断
print("  \033[32mOK\033[0m   分层没有明显塌陷")
sys.exit(0)
