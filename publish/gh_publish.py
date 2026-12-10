#!/usr/bin/env python3
# 上传 AI娘 新版到 GitHub Releases，并更新 version.json
import json, os, re, sys, urllib.request, urllib.error, hashlib, mimetypes

ROOT = "/root/workspace/ainiang"
MANIFEST = ROOT + "/app/AndroidManifest.xml"
APK_SRC = "/sdcard/Download/DSH-Go/AIniang.apk"          # 分享版（发给别人）
APK_TEST_SRC = "/sdcard/Download/DSH-Go/AI娘-自用.apk"   # 自用版（测试版）
CONF = os.path.expanduser("~/.dsh/github_ainiang.conf")

def load_conf():
    conf = {}
    if os.path.exists(CONF):
        for line in open(CONF, encoding="utf-8"):
            line = line.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            k, v = line.split("=", 1)
            conf[k.strip()] = v.strip()
    return conf

def api(url, token, method="GET", data=None, ctype="application/json", raw=None):
    headers = {
        "Authorization": "Bearer " + token,
        "Accept": "application/vnd.github+json",
        "User-Agent": "ainiang-publisher",
    }
    body = None
    if data is not None:
        body = json.dumps(data).encode()
        headers["Content-Type"] = ctype
    if raw is not None:
        body = raw
        headers["Content-Type"] = ctype
    last = None
    for attempt in range(4):
        req = urllib.request.Request(url, data=body, headers=headers, method=method)
        try:
            with urllib.request.urlopen(req, timeout=120) as r:
                txt = r.read().decode("utf-8", "ignore")
                return r.status, (json.loads(txt) if txt.strip().startswith(("{", "[")) else txt)
        except urllib.error.HTTPError as e:
            txt = e.read().decode("utf-8", "ignore")
            return e.code, txt
        except Exception as e:
            last = e
            if attempt < 3:
                print("      网络断了，3 秒后重试（" + str(attempt + 1) + "/3）")
                import time
                time.sleep(3)
    raise last

HIST = "/root/workspace/ainiang/version-history.json"

def load_hist():
    try:
        return json.load(open(HIST, encoding="utf-8"))
    except Exception:
        return {"releases": []}

def save_hist(h):
    json.dump(h, open(HIST, "w", encoding="utf-8"), ensure_ascii=False, indent=2)

_LAST_CODE = [0]

def check_version(ver):
    """发版前校验：名字和数字对得上、比台账最大值大、不在台账里重复"""
    import subprocess
    aapt = "/usr/lib/android-sdk/build-tools/29.0.3/aapt"
    out = subprocess.run([aapt, "dump", "badging", APK_SRC], capture_output=True, text=True).stdout
    line = out.split("\n")[0]
    code = name = ""
    for part in line.split(" "):
        if part.startswith("versionCode="): code = part.split("=")[1].strip("'")
        if part.startswith("versionName="): name = part.split("=")[1].strip("'")
    if not code or not name:
        return "读不到安装包里的版本号"
    if name != ver:
        return "安装包是 %s，但清单里写的是 %s（打包时用了旧包？）" % (name, ver)
    try:
        q = [int(x) for x in name.split(".")] + [0, 0, 0]
        ci = int(code)
        want = (900000000 + q[0] * 10000 + q[1] * 100 + q[2]) if ci >= 900000000 else ((q[0] * 1000000 + q[1] * 1000 + q[2]) if ci >= 8000000 else (q[0] * 10000 + q[1] * 100 + q[2]))
        if int(code) != want:
            return "versionCode %s 和 %s 不成对，按规则应该是 %d" % (code, name, want)
    except ValueError:
        pass
    h = load_hist()
    codes = dict((r["code"], r["version"]) for r in h.get("releases", []))
    mx = max(codes.keys()) if codes else 0
    if int(code) in codes:
        return "versionCode %s 已经发过（v%s），这次要换个更大的数字" % (code, codes[int(code)])
    if int(code) <= mx:
        return "versionCode %s 比台账最大值 %d 小，装机会提示「已安装更高版本」" % (code, mx)
    _LAST_CODE[0] = int(code)
    return None

def sync_source(owner, repo, token):
    """把源码同步到仓库。只推有变化的文件，密钥和构建产物一律不碰。"""
    import base64, os, urllib.parse
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

    INCLUDE = [
        "README.md", "README.zh-CN.md", "LICENSE", ".gitignore",
        "app/AndroidManifest.xml",
        "app/build.sh", "app/build-clean.sh", "app/build-release.sh",
        "app/src/com/ainiang/chat/MainActivity.java",
        "app/assets/index.html",
        "app/assets/fonts/lxgwwenkai-regular.css",
        "app/assets/fonts/lxgwwenkai-subset.woff2",
        "app/assets/stk/whale-ball.webp",
        "app/assets/stk/whale-cover.webp",
        "app/assets/gallery/memory-map.jpg",
        "app/assets/gallery/char-claude.jpg",
        "app/assets/gallery/char-deepseek.jpg",
        "app/assets/gallery/char-wenxin.jpg",
        "app/assets/gallery/char-github.jpg",
        "app/assets/gallery/chat-deepseek.jpg",
        "app/assets/gallery/affection.jpg",
        "app/assets/gallery/chat-info.jpg",
        "tools/selfcheck.sh", "tools/codecheck.py", "tools/bump.sh",
        "tools/obf.js", "tools/package.json", "tools/loadcheck.js",
        "docs/已知问题.md",
        "docs/handbook-en.md", "docs/known-issues-en.md",
    ]
    DENY_SUFFIX = (".jks", ".keystore", ".key", ".pem", ".pub", ".conf", ".apk")

    print("\n📤 同步源码到仓库…")
    pushed = skipped = 0
    for rel in INCLUDE:
        if rel.lower().endswith(DENY_SUFFIX):
            continue
        fp = os.path.join(root, rel)
        if not os.path.exists(fp):
            continue
        data = open(fp, "rb").read()
        enc = urllib.parse.quote(rel)
        url = "https://api.github.com/repos/%s/%s/contents/%s" % (owner, repo, enc)

        code, old = api(url, token)
        old_sha = old.get("sha") if (code == 200 and isinstance(old, dict)) else None

        # 内容没变就跳过。用 git blob sha 精确比对：
        # 本地算 sha1("blob <len>\0" + 内容)，和 API 返回的 sha 一致才算没变。
        # 不看文件大小——清单改个版本号大小不变，index.html 也可能恰好同样大小。
        if old_sha and isinstance(old, dict):
            try:
                import hashlib
                _h = hashlib.sha1()
                _h.update(b"blob " + str(len(data)).encode() + b"\x00")
                _h.update(data)
                if _h.hexdigest() == old_sha:
                    skipped += 1
                    continue
            except Exception:
                pass

        body = {"message": "update " + rel,
                "content": base64.b64encode(data).decode(),
                "branch": "main"}
        if old_sha:
            body["sha"] = old_sha
        code, r = api(url, token, "PUT", body)
        if code in (200, 201):
            print("   ✓ " + rel)
            pushed += 1
        else:
            print("   ✗ " + rel + " — " + str(r)[:70])
    print("   源码：更新 %d 个，跳过 %d 个（没变化）" % (pushed, skipped))


def main():
    conf = load_conf()
    token = conf.get("TOKEN", "")
    owner = conf.get("OWNER", "zhige9178")
    repo = conf.get("REPO", "ainiang")
    if not token:
        print("❌ 还没配 token")
        print("   在 " + CONF + " 里写一行：")
        print("   TOKEN=ghp_你的token")
        return 1

    if not os.path.exists(APK_SRC):
        print("❌ 找不到安装包：" + APK_SRC)
        print("   先跑一次构建：bash build-release.sh")
        return 1

    ver = "0"
    m = re.search(r'android:versionName="([^"]+)"', open(MANIFEST, encoding="utf-8").read())
    if m:
        ver = m.group(1)

    size = os.path.getsize(APK_SRC)
    print("=" * 46)
    print("  仓库   GitHub: " + owner + "/" + repo)
    print("  版本   " + ver)
    print("  安装包 " + APK_SRC + "  (" + str(round(size / 1024 / 1024, 2)) + " MB)")
    print("=" * 46)
    # 两个包必须是不同的包名，否则会互相覆盖
    try:
        import subprocess
        aapt = "/usr/lib/android-sdk/build-tools/29.0.3/aapt"
        def pkg_of(path):
            out = subprocess.run([aapt, "dump", "badging", path], capture_output=True, text=True).stdout
            line = out.split("\n")[0]
            for part in line.split(" "):
                if part.startswith("name="): return part.split("=")[1].strip("'")
            return ""
        pk_share = pkg_of(APK_SRC)
        pk_test = pkg_of(APK_TEST_SRC) if os.path.exists(APK_TEST_SRC) else ""
        if not pk_test:
            print("❌ 找不到自用版安装包：" + APK_TEST_SRC)
            print("   先跑 bash build-release.sh，别只传一半。")
            return 1
        if pk_share == pk_test:
            print("❌ 两个包是同一个包名（" + pk_share + "），会互相覆盖")
            return 1
        if ".share" not in pk_share:
            print("❌ 分享版包名不对：" + pk_share + "（应该是 ...chat.share）")
            return 1
        if pk_test.endswith(".share"):
            print("❌ 自用版包名不对：" + pk_test + "（不该带 .share）")
            return 1
        print("  包名校验通过：分享 " + pk_share + " / 自用 " + pk_test)
    except Exception as e:
        print("⚠️  包名校验跳过：" + str(e))

    err = check_version(ver)
    if err:
        print("❌ " + err)
        print("   改 app/AndroidManifest.xml 的 versionCode 再打包，别硬发。")
        return 1

    ans = input("确认上传这个版本？(y/N) ").strip().lower()
    if ans != "y":
        print("已取消，什么都没传。")
        return 0

    tag = "v" + ver
    print("\n[1/3] 检查 release " + tag)
    code, data = api("https://api.github.com/repos/%s/%s/releases/tags/%s" % (owner, repo, tag), token)
    rel = data if code == 200 else None

    if not rel:
        print("      没有，创建一个")
        code, data = api("https://api.github.com/repos/%s/%s/releases" % (owner, repo), token,
                         method="POST", data={
                             "tag_name": tag,
                             "name": ver,
                             "body": "版本 " + ver,
                             "draft": False,
                             "prerelease": False,
                         })
        if code not in (200, 201):
            print("❌ 创建 release 失败：" + str(code) + " " + str(data)[:200])
            return 1
        rel = data
    else:
        print("      已存在，复用")

    rel_id = rel["id"]

    print("[2/3] 上传 AIniang.apk")
    for a in rel.get("assets", []):
        if a.get("name") == "AIniang.apk":
            print("      删掉旧的同名文件")
            api("https://api.github.com/repos/%s/%s/releases/assets/%d" % (owner, repo, a["id"]),
                token, method="DELETE")

    raw = open(APK_SRC, "rb").read()
    up = "https://uploads.github.com/repos/%s/%s/releases/%d/assets?name=AIniang.apk" % (owner, repo, rel_id)
    code, data = api(up, token, method="POST", raw=raw, ctype="application/vnd.android.package-archive")
    if code not in (200, 201):
        print("❌ 上传失败：" + str(code) + " " + str(data)[:200])
        return 1
    print("      好了，大小 " + str(round(data.get("size", 0) / 1024 / 1024, 2)) + " MB")

    # 自用版也传一份，不然自用版点更新会下到分享版
    if os.path.exists(APK_TEST_SRC):
        print("[2/3] 上传 AIniangTest.apk（自用版）")
        for a in rel.get("assets", []):
            if a.get("name") == "AIniangTest.apk":
                print("      删掉旧的同名文件")
                api("https://api.github.com/repos/%s/%s/releases/assets/%d" % (owner, repo, a["id"]),
                    token, method="DELETE")
        raw2 = open(APK_TEST_SRC, "rb").read()
        up2 = "https://uploads.github.com/repos/%s/%s/releases/%d/assets?name=AIniangTest.apk" % (owner, repo, rel_id)
        code2, data2 = api(up2, token, method="POST", raw=raw2, ctype="application/vnd.android.package-archive")
        if code2 not in (200, 201):
            print("      ⚠️ 自用版上传失败：" + str(code2))
        else:
            print("      好了，大小 " + str(round(data2.get("size", 0) / 1024 / 1024, 2)) + " MB")
    else:
        print("      ⚠️ 没找到自用版，跳过（" + APK_TEST_SRC + "）")

    print("[3/3] 更新 version.json")
    # 带版本号的固定地址：不会被 CDN 的 latest 缓存串到旧版本
    body = {
        "version": ver,
        "note": "版本 " + ver + " 更新",
        # 主地址走国内加速镜像（实测比直连快一倍），直连地址留作兜底
        "apk": "https://gh-proxy.com/https://github.com/%s/%s/releases/download/%s/AIniang.apk" % (owner, repo, tag),
        "apk_direct": "https://github.com/%s/%s/releases/download/%s/AIniang.apk" % (owner, repo, tag),
        "apk_latest": "https://github.com/%s/%s/releases/latest/download/AIniang.apk" % (owner, repo),
        "apk_test": "https://gh-proxy.com/https://github.com/%s/%s/releases/download/%s/AIniangTest.apk" % (owner, repo, tag),
        "apk_test_direct": "https://github.com/%s/%s/releases/download/%s/AIniangTest.apk" % (owner, repo, tag),
        "apk_test_latest": "https://github.com/%s/%s/releases/latest/download/AIniangTest.apk" % (owner, repo),
    }
    new_note = input("      这次更新写点什么？(直接回车用默认) ").strip()
    # 分享版用户也会看到这条，不能出现只有自用版才有的东西
    for _bad in ["修改器", "存档桥", "SaveBox", "自用版"]:
        if _bad in new_note:
            print("      ⚠️ 这条说明里出现了「" + _bad + "」，分享版用户会看到，已自动去掉")
            new_note = new_note.replace(_bad, "").replace("  ", " ").strip()
    if new_note:
        body["note"] = new_note

    # 用发布机上的私钥给元数据签名：客户端校验不过就不提示更新
    try:
        import subprocess, base64, tempfile
        key_file = os.path.join(os.path.dirname(os.path.abspath(__file__)), "meta.key")
        if os.path.exists(key_file):
            parts = [body["version"], body["apk"], body.get("apk_test", ""), body.get("note", ""),
                     body.get("apk_direct", ""), body.get("apk_test_direct", "")]
            payload = "".join("%d:%s|" % (len(x.encode("utf-8")), x) for x in parts)
            tmp = tempfile.NamedTemporaryFile(delete=False)
            tmp.write(payload.encode("utf-8"))
            tmp.close()
            sig = subprocess.run(["openssl", "dgst", "-sha256", "-sign", key_file, tmp.name],
                                 capture_output=True)
            os.unlink(tmp.name)
            if sig.returncode == 0:
                body["sig"] = base64.b64encode(sig.stdout).decode()
                print("      元数据已签名（" + str(len(body["sig"])) + " 字节）")
            else:
                print("      ⚠️ 签名失败：" + sig.stderr.decode()[:120])
        else:
            print("      ⚠️ 没有 meta.key，跳过元数据签名")
    except Exception as e:
        print("      ⚠️ 签名异常：" + str(e)[:120])

    code, cur = api("https://api.github.com/repos/%s/%s/contents/version.json" % (owner, repo), token)
    sha = cur.get("sha") if isinstance(cur, dict) else None
    payload = {
        "message": "update to " + ver,
        "content": __import__("base64").b64encode(json.dumps(body, ensure_ascii=False, indent=2).encode()).decode(),
    }
    if sha:
        payload["sha"] = sha
    code, data = api("https://api.github.com/repos/%s/%s/contents/version.json" % (owner, repo), token,
                     method="PUT", data=payload)
    if code not in (200, 201):
        print("❌ version.json 更新失败：" + str(code) + " " + str(data)[:200])
        print("   （APK 已经传上去了，手动改一下 version.json 就行）")
        return 1

    # 记台账，下次发版用来判断"必须是更大的号"
    try:
        h = load_hist()
        h.setdefault("releases", []).append({
            "version": ver,
            "code": _LAST_CODE[0],
            "date": __import__("datetime").date.today().isoformat(),
        })
        save_hist(h)
    except Exception as e:
        print("       台账没记上（不影响发版）：" + str(e))

    # 回读线上 version.json 确认真的生效了
    try:
        import time
        time.sleep(3)
        code2, chk = api("https://raw.githubusercontent.com/%s/%s/main/version.json" % (owner, repo), token)
        if isinstance(chk, dict) and chk.get("version") == ver:
            print("       线上 version.json 已是 " + ver)
        elif isinstance(chk, dict):
            print("       线上还是 " + str(chk.get("version")) + "（GitHub 缓存，5 分钟内会更新）")
    except Exception as e:
        print("       回读失败：" + str(e)[:60])

    # 最后同步源码，失败不影响发版
    try:
        sync_source(owner, repo, token)
    except Exception as e:
        print("   源码同步失败（不影响发版）：" + str(e)[:80])

    print("\n✅ 全部完成")
    print("   检查更新地址：")
    print("   https://cdn.jsdelivr.net/gh/%s/%s@main/version.json" % (owner, repo))
    print("   下载地址：")
    print("   " + body["apk"])
    return 0

if __name__ == "__main__":
    sys.exit(main())
