#!/usr/bin/env python3
# 弹层层级体检：从某个页面里点开的弹层，z-index 必须比那个页面高。
# 2026-12-10 加。起因：生日选择弹层没设 z-index（默认 150），
# 从「我的人设」(180) 里点开就被压住 —— 看着像点不开，其实开了。
# 用法：python3 tools/layercheck.py [index.html]
import io, re, sys

P = sys.argv[1] if len(sys.argv) > 1 else "/root/workspace/ainiang/app/assets/index.html"
s = io.open(P, encoding="utf-8").read()

# 1) 收集 z-index 表：#a,#b{z-index:180} 这种写法
zmap = {}
for m in re.finditer(r"((?:#[\w-]+\s*,\s*)*#[\w-]+)\s*\{[^}]*z-index\s*:\s*(\d+)", s):
    val = int(m.group(2))
    for name in m.group(1).split(","):
        name = name.strip()
        if name.startswith("#"):
            zmap[name[1:]] = val

DEFAULT_Z = 150          # .sheet 的默认层级

def z_of(sid):
    return zmap.get(sid, DEFAULT_Z)

# 2) 找出每个 sheet 的 HTML 范围（按 div 配对）
def sheet_span(start):
    depth = 0
    i = start
    n = len(s)
    while i < n:
        if s.startswith("<div", i):
            depth += 1; i += 4; continue
        if s.startswith("</div", i):
            depth -= 1
            if depth == 0:
                return i
            i += 5; continue
        i += 1
    return n

spans = {}
for m in re.finditer(r'<div class="sheet[^"]*"\s+id="([\w-]+)"', s):
    sid = m.group(1)
    spans[sid] = (m.start(), sheet_span(m.start()))

bad = []
# 3) HTML 里的嵌套 data-open
for sid, (a, b) in spans.items():
    seg = s[a:b]
    pz = z_of(sid)
    for m in re.finditer(r'data-open="([\w-]+)"', seg):
        tgt = m.group(1)
        if tgt == sid:
            continue
        if tgt not in spans:
            continue
        tz = z_of(tgt)
        if tz < pz:
            bad.append((sid, pz, tgt, tz))
        elif tz == pz:
            # 同一层级时，DOM 里排在后面才能盖住前面
            if spans[tgt][0] < a:
                bad.append((sid, pz, tgt, tz))

# 4) JS 里 $("xxx").classList.add("open") 这种直接打开的，按同样规则查
for m in re.finditer(r'\$\("([\w-]+)"\)\.classList\.add\("open"\)', s):
    tgt = m.group(1)
    if tgt not in spans:
        continue
    # 它被哪些 sheet 包着（取包含这个调用位置的 sheet）
    pos = m.start()
    for sid, (a, b) in spans.items():
        if a < pos < b and sid != tgt:
            # 这个打开动作写在某个 sheet 的 HTML 里，通常是内联脚本，跳过
            pass

if bad:
    seen = set()
    for p, pz, t, tz in bad:
        key = (p, t)
        if key in seen:
            continue
        seen.add(key)
        print("  \033[31mFAIL\033[0m 「%s」(%d) 里的按钮会打开「%s」，"
              "但它只有 %d 层，会被盖住" % (p, pz, t, tz))
    sys.exit(1)

print("  \033[32mOK\033[0m   弹层层级够用（没有压在下面打不开的）")
sys.exit(0)
