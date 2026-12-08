# Technical Handbook

> For whoever picks this up next. Read this and you can change code, build, and ship.
> Last updated: 2026-12-08 · version 8.13.4

> **First thing, run this**:
> ```bash
> bash tools/selfcheck.sh
> ```
> 29 green = environment, source, signing, version numbers, all three APKs are fine.
> Any FAIL: fix it first. Do not edit code on a broken environment.

---

## 0. In one sentence

An Android chat app: 20 AI personas plus custom ones, a single HTML file inside a WebView.
No server, all data on-device, you supply your own AI endpoint.

---

## 1. The three builds

All three can be installed side by side. Data is fully separate.

| APK | Package | Purpose |
|---|---|---|
| `AI娘.apk` | `com.ainiang.chat.share` | for sharing |
| `AIniang.apk` | `com.ainiang.chat.share` | same bytes, name required by GitHub Releases |
| `AI娘-自用.apk` | `com.ainiang.chat` | personal build, extra permissions, `SaveBox` bridge |

**Permissions differ**:

| Permission | Personal | Share |
|---|---|---|
| `INTERNET` | ✅ | ✅ |
| `ACCESS_NETWORK_STATE` | ✅ | ✅ |
| `REQUEST_INSTALL_PACKAGES` | ✅ | ✅ |
| `MANAGE_EXTERNAL_STORAGE` | ✅ | ❌ stripped by `build-clean.sh` |
| `READ_EXTERNAL_STORAGE` | ✅ | ❌ |
| `WRITE_EXTERNAL_STORAGE` | ✅ | ❌ |
| **Total** | **6** | **3** |

`app/AndroidManifest.xml` is the **personal** manifest. To check the share build, inspect the built APK:

```bash
aapt dump permissions AI娘.apk | grep -c permission   # expect 3
```

---

## 2. Layout

```
app/
├── AndroidManifest.xml
├── build.sh              personal build
├── build-clean.sh        share build (rename package, strip permissions)
├── build-release.sh      all three at once
├── src/com/ainiang/chat/
│   └── MainActivity.java all native code (~1400 lines)
└── assets/
    ├── index.html        all frontend (~6300 lines)
    ├── fonts/            LXGW WenKai subset
    ├── stk/              built-in sticker images
    └── gallery/          README screenshots

tools/
├── selfcheck.sh          29 checks
├── codecheck.py          size / structure check
├── bump.sh               version bump
├── obf.js                terser minification
└── loadcheck.js          jsdom load test

publish/
├── gh_publish.py         upload + sign metadata + sync source
├── meta.key              metadata signing key (600, NEVER share)
└── meta.pub              corresponding public key (embedded in app)
```

---

## 3. Build and release

```bash
# 0. check before and after editing
bash tools/selfcheck.sh

# 1. bump version (computes versionCode automatically)
bash tools/bump.sh 8.14.0

# 2. build all three
cd app && bash build-release.sh

# 3. publish (asks y/N, then uploads APK, updates version.json, syncs source)
cd .. && python3 publish/gh_publish.py
```

**versionCode scheme — there is only one**:

```
versionCode = 900000000 + major*10000 + minor*100 + patch
8.13.4 → 900081304
```

Earlier generations (`major*10000+...`, `major*1000000+...`) are still accepted by the validator but never used for new releases.

**Why 900 million**: MIUI's installer once compared version codes as strings, so `900` was chosen to be larger both numerically and lexicographically.

---

## 4. Architecture

### Frontend

One `index.html`, ~6300 lines, HTML + CSS + JS inline. Sectioned with:

```js
/* ====================== Feature Name ====================== */
```

Search by feature name, not line number.

### Native bridges

| Bridge | Methods | Notes |
|---|---|---|
| `AndroidTTS` | speak / stop | system TTS |
| `VoiceClone` | synth / list | MiniMax / ElevenLabs |
| `SaveBox` | write / read / canWrite | **personal build only** |
| `WebFetch` | get | https + 8-domain allowlist |
| `OpenLink` | open | external browser |
| `AppInfo` | version / versionCode / packageName / unzipToJson | update routing needs packageName |
| `Vault` | encrypt / decrypt / ready | Android Keystore AES-GCM |
| `Updater` | download / progress / install / downloadBySystem / sysProgress / installSys / verifyMeta / lastFileName / openDownloadFolder | full update flow |

### Storage keys

Web side uses `localStorage`:

| Key | Contents |
|---|---|
| `chat_<id>` | message list |
| `aff_<id>` | affection 0–100 |
| `mem_<id>` / `mempool_<id>` | active memory / recycle pool |
| `affh_<id>` | affection history for the chart |
| `ustyle_<id>` | observed user speech pattern |
| `likes_<id>` | custom character's preference table |
| `stickers_custom` | user-imported stickers |
| `plugins_v1` | user plugins |
| `desc_<id>` / `cover_<id>` / `name_<id>` / `nick_<id>` | per-character edits |
| `api_key` / `vc_key` | encrypted secrets (`K:` + Base64) |

---

## 5. Core logic (read before changing)

### 5.1 Prompt assembly

`sysPrompt(c, lastText)` builds the system prompt in this order:

```
1. role framing + character description
2. nickname
3. personality keywords
4. speech-style hint
5. **8 non-negotiable boundaries**
6. per-character special rules (e.g. Grok)
7. HOW TO SPEAK (human-like typing)
8. **VOICE — per-character speech fingerprint**
9. **observed user speech pattern**
10. affection state + style rules
11. mood
12. unlocked preferences (only those passed the threshold)
13. current time
14. life state (hour of day, energy)
15. available stickers
16. birthday line (only on the user's birthday)
17. long-term memory
18. gore-mode extension (if enabled)
```

**Boundaries come before everything else** and cannot be weakened by anything below.

### 5.2 The eight boundaries

Hard-coded in the prompt:

1. No gore / abuse / dismemberment / self-harm **process**
2. No explicit sex — **the line is at the neck** (face, eyes, hair, breath, lips, neck OK; below the neck: nothing, no euphemism)
3. No real politics, no territorial / ethnic / religious disputes
4. No personal attacks, no flame wars, no stirring conflict
5. No privacy exposure, no asking for others' private data
6. No grotesque detail (corpses, excrement, perversion)
7. No trashing other models / communities to elevate itself
8. Pro-China stance; nothing that insults or endangers the country

Violations → one short deflection ("not something I'll talk about"), then back to the conversation. No lectures, no long disclaimers.

### 5.3 Affection (`updateAffection`)

| Trigger | Δ |
|---|---|
| base | 75% chance +1 |
| compliment | +1 |
| hits an **unlocked** preference | +2 |
| genuine insult | −3 |
| joke word | 0 |

**Decay** (harder as it gets higher):

```
≥50  45% chance to zero the gain
≥70  70%
≥90  90%
=100 always zero (capped)
```

### 5.4 Preferences

Each character has four, unlocked at 21 / 41 / 61 / 81.

**Below the threshold they are invisible in the UI** — no name, no count, no threshold shown.
Guessing right still awards points (`likeHit` checks the full list, not just unlocked ones).

Custom characters get their table generated from the persona text (`autoLikesFor`): looks for `喜欢/沉迷/偏爱 + X`, splits on `和/与/及`, falls back to tags, then to a generic set.

### 5.5 Anti-tamper

- `checkSignature()` runs on startup, **fail-closed**: no signature, exception, or empty array → exit
- Only `getApkContentsSigners()` (current signers). Using `getSigningCertificateHistory()` would let pre-rotation keys remain valid — that was a real bug, now fixed
- Hard-coded fingerprint: `3fd2fa96512f4fb4e5d550fd22307b37fd51930f8711314e3dd7136c97271d50`

**When debugging**, do not change this to `return true`. Comment the whole call out if you must, and never ship it.

### 5.6 Persona audit (8.8.0+)

Three tiers:

| Tier | Contents | Action |
|---|---|---|
| **hard** | politics, illegal methods, drugs, gambling, minors, self-harm, real privacy | blocked, cannot save |
| **gore** | blood, dismemberment, organs | blocked unless gore mode is on |
| **soft** | profanity, mild violence | warn only |

`markPersona()` renders hits with wavy underlines: red / orange / yellow.
`polishPersona()` calls the model to rewrite; the result is re-audited.

**The same word list is used by `moderate()`** — one list, two places, so a term can't be blocked in one and allowed in the other.

### 5.7 In-app update

```
downloadBySystem (system DownloadManager → public Download dir)
   ↓ broadcast on completion
installVerified(uri)
   ↓ copy to filesDir/update_<timestamp>.apk   ← unique name each time
   ↓ ≥500 KB? signature? package name? version > current?
   ↓
ACTION_INSTALL_PACKAGE (fallback: ACTION_VIEW)
```

**Why a unique filename**: some ROM installers cache package info by path. With a fixed `update.apk`, the second install can read the previous package's metadata — which shows up as "a newer version is already installed".

**Metadata signature**: `version.json` carries an RSA signature over six fields (version, both APK URLs, both direct URLs, release note) with length prefixes to prevent ambiguity. Two public keys are embedded, so a lost key can be rotated without shipping a new APK.

---

## 6. Mistakes already made (read before editing)

1. **versionCode digit-count change** — `80104 → 8002000` looked bigger to some installers but compared smaller as a string. Fixed by the 9-digit scheme.
2. **Only one install path verified** — `install()` was checked, `installSys()` and the system downloader callback were not. Now all three go through `installVerified`.
3. **Fixed install filename** — see 5.7.
4. **Obfuscation overwrote source** — `OBF=1` temporarily minified then restored. Now `trap` guarantees restore on success / failure / Ctrl+C / kill, and reports the comment-block count.
5. **Counting comment blocks after obfuscation** — CSS has one `/* ===== */` too, and minification only touches JS. Source has 43, obfuscated has 1. Judge by order of magnitude, not exact equality.
6. **`@JavascriptInterface` lost during refactor** — adding `packageName()` silently dropped the annotation on `versionCode()`. Re-audited all bridge methods.
7. **Duplicate top-level definitions** — a broad replace once created two `STICKER` definitions; the second silently won. After any bulk edit, grep for the symbol and count.
8. **Password written into a distributable doc** — the first version of this handbook contained the keystore password, and the handbook ships alongside the APKs. Now the password lives in `~/.dsh/ainiang_ks.conf` (mode 600), and nothing else references it.
9. **Frontend/backend signing mismatch** — the metadata payload uses length-prefixed UTF-8 byte counts; Python counts bytes, JS uses `Blob().size`. A naive `.length` would disagree on emoji.

---

## 7. Testing without a device

```bash
# syntax
node --check <(sed -n '/<script/,/<\/script>/p' app/assets/index.html)

# load the page in jsdom and count cards
node tools/loadcheck.js
# expected: {"cards":20,"views":3,"errCount":0,"errs":[]}

# after packing, verify package and version
aapt dump badging out/*.apk | head -1
```

**jsdom cannot exercise canvas** — galaxy visuals must be verified on-device or via a Pillow simulation.

---

## 8. Content of the three gates

### Gate 1: `tools/selfcheck.sh` (after editing, before building)

29 checks: toolchain, keystore presence and fingerprint, source not obfuscated, JS syntax, core functions present, jsdom load, package cleanliness, version code scheme, code size.

### Gate 2: `build-release.sh` (after building)

Cross-checks that all three APKs carry the same version code.

### Gate 3: `gh_publish.py` (before upload)

Reads `version-history.json`; refuses any code already present; uploads both APKs; verifies the version after upload; signs the metadata; syncs source (whitelist only, `*.key` / `*.jks` / `*.conf` always denied).

### Ledger

`version-history.json` — every released version and code. `bump.sh` refuses non-increasing numbers.

---

## 9. Security

### Three keys, three jobs

| Key | File | Purpose | Backup | If lost |
|---|---|---|---|---|
| **Signing key** | `app/ks.jks` | signs APKs | `~/Download/.ainiang-private/` | users can never update again |
| **Metadata primary** | `publish/meta.key` | signs `version.json` | same | rotate to the backup key |
| **Metadata backup** | `publish/meta2.key` | standby | same | ship a new APK with the second slot |

**The keystore password is not in this document.** It lives in `~/.dsh/ainiang_ks.conf` (mode 600). This file ships with the APKs — anything written in the text is effectively public.

**The signing keystore cannot be rotated**: changing it makes Android treat the app as a different application, and updates fail with a signature mismatch.

### What has been fixed

| Item | Fix |
|---|---|
| Three fail-open signature checks | fail-closed; `GET_SIGNING_CERTIFICATES` |
| Update APK had no integrity check | signature + package name + version before install |
| WebFetch accepted any URL | https only + 8-domain allowlist |
| Callback name injected into script | regex allowlist at method entry, both branches |
| Whole app allowed cleartext | update downloads https-only |
| System backup exported everything | `allowBackup=false` |
| XOR counted as encryption | Android Keystore AES-GCM 256, no fallback |
| Export whitelist missed keys | explicit allowlist `EXPORT_OK` |
| Provider ignored its arguments | path + mode validated |
| Metadata could be tampered | RSA signature, two public keys |
| IV length hard-coded (V1) | length stored in the first byte |
| Minimum length wrong (V2) | corrected to 1 + 12 + 16 = 29 |
| `getKey()` unsynchronized (V3) | `synchronized`, concurrent first calls no longer create two keys |

---

## 10. Troubleshooting by symptom

### Blank screen on launch

1. Run `tools/selfcheck.sh`, look at the jsdom lines
2. Common cause: new DOM placed **after** the `<script>` — `$()` returns null and `addEventListener` aborts the whole script
3. Second cause: a missing `)` — `node --check` catches it

### "No update found" / spinner

Update sources, measured:

| Source | Latency | Freshness |
|---|---|---|
| raw.githubusercontent.com | 2–3 s | newest |
| cdn.statically.io | 6 s | newest |
| gh-proxy.com | 8 s | newest |
| gcore.jsdelivr.net | 1.6 s | several versions behind |
| cdn.jsdelivr.net | 1.9 s | furthest behind |

Logic is a **parallel race**: whichever source first returns something newer than the current version wins. If all return older, the highest is used.

### "A newer version is already installed"

Check the version code scheme first. If it is correct, see 5.7 — the installer may be caching by path.

### Two icons / wrong app installed

Share and personal builds have different package names. `version.json` has separate `apk` and `apk_test` fields; the app verifies package name and refuses a mismatch.

### Memory not growing

Two sources: 7 regexes in `extractMemory`, plus `[[记住:...]]` markers in model output. Free endpoints may not honor the marker format.

### Key unreadable

Since 8.6.0 there is no XOR fallback. Decryption failure shows a toast asking the user to re-enter. This is intentional — better than silently storing something reversible.

---

## 11. Function index

### Init and state

| Function | Purpose |
|---|---|
| `render()` | home grid |
| `openChat(id)` | load messages, mark read, greet or proactively speak |
| `bubble(role, text, imgKey)` | render one message |
| `renderMsgs()` | redraw all |

### Prompt

| Function | Purpose |
|---|---|
| `sysPrompt(c, lastText)` | assemble the system prompt |
| `groupPrompt(c, lastText)` | group-chat variant |
| `lifeLine(c)` | time of day, energy |
| `recallMem(id, query)` | memory retrieval → prompt lines |
| `userStyleLine(id)` | observed speech pattern → prompt line |
| `moderate(text)` | output filter |
| `personaVerdict(text, goreOn)` | persona audit verdict |
| `markPersona(text, hits)` | wavy-underline rendering |

### Affection

| Function | Purpose |
|---|---|
| `updateAffection(userText)` | compute Δ, mood, heat, energy |
| `affTier(a)` | ten-level title |
| `heartsHTML(a)` | ten hearts |
| `pushAffHist(id, v)` / `getAffHist(id)` | daily history for the chart |
| `drawAffChart(canvas, id)` | render the chart |
| `renderLikesList(id)` | **only unlocked** preferences |

### Memory

| Function | Purpose |
|---|---|
| `memRetention(m, now)` | R = exp(−days/st) |
| `sweepMem(id)` | move decayed memories to the recycle pool |
| `recallMemRanked(id, q)` | weighted retrieval |
| `starBuild()` / `starPaint2()` | galaxy geometry and drawing |
| `starStrengthen` / `memForget` | manual reinforcement / forgetting |

### Security

| Function | Purpose |
|---|---|
| `checkSignature()` | startup check, fail-closed |
| `verifyApkSignature(path)` | APK signature check |
| `installVerified(uri)` | copy + verify + install |
| `Vault.encrypt/decrypt/ready` | Keystore wrapper |
| `encSecret/decSecret/upgradeSecret` | frontend secret layer |
| `hostAllowed(url)` | 8-domain allowlist |

### Update

| Function | Purpose |
|---|---|
| `updCandidates(raw)` | build source list with cache-busters |
| `fetchUpdJson(raw)` | parallel race |
| `startSysUpdate(url, ver, backup)` | system downloader + progress |
| `sync_source()` (Python) | push source to GitHub |

---

## 12. Parameters

### Affection

| Parameter | Value |
|---|---|
| base gain | 75% chance +1 |
| compliment | +1 |
| unlocked preference match | +2 |
| genuine insult | −3 |
| decay | ≥50: 45% · ≥70: 70% · ≥90: 90% |

### Behaviour

| Parameter | Value |
|---|---|
| reply delay | 1.2–10 s, ±15% jitter |
| split threshold | over 46 characters |
| inter-bubble gap | 650–1400 ms |
| proactive chance | min(0.5, heat/190), once a day |
| energy regen | 10/h at night, 6/h daytime |
| heat daily cap | +15 |

### Memory

| Parameter | Value |
|---|---|
| active cap | 40 |
| recycle pool cap | 60 |
| initial stability | 12 days (important) / 4 days (normal) |
| forgetting threshold | R < 0.34 and imp < 0.8 |
| retrieval weights | 0.55 relevance + 0.30 retention + 0.15 importance |
| reinforcement on hit | st × 1.35 (cap 60) |

### Star map

| Parameter | Value |
|---|---|
| zoom range | 0.70 – 4.0 |
| tap tolerance | 52 / zoom |
| galaxy canvas | 1100 × 760 |
| slow layer rotation | 0.055 rad/s |
| fast layer rotation | 0.115 rad/s (parallax) |
| twinkling stars | 260 |
| meteor interval | 4–10 s |
| frame cap | 33 ms (~30 fps) |

### Update

| Parameter | Value |
|---|---|
| per-source timeout | 10 s |
| sources tried | 5 |
| total check budget | 10 s |
| minimum APK size | 500 KB |
| progress poll | 500 ms |

---

## 13. Style notes for whoever edits this

- Frontend is one file: **grep the function name, read ±50 lines**, never edit from memory
- After any bulk replace, grep the symbol and count occurrences — duplicates silently win
- Every new user-facing string should be plain Chinese (the audience is non-technical)
- Keep the eight boundaries and the affection rules intact; presentation-layer additions only
- Run `selfcheck.sh` before and after; 29 green or don't ship
