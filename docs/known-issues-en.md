# Known Issues

**Read this before reporting a bug.** Everything below is already known — no need to report it as a new finding.

Sorted by "will it cause immediate damage", not by when it was found.

---

## 1. Unresolved (affects real usage)

### 1.1 In-app update fails on some phones

**Symptom**: Tap "Check for updates" → download succeeds → system installer says "A newer version is already installed" → can't install.

**Ruled out**:

- Version code: `900081304` is numerically and lexicographically greater than `900081301`
- Signature: both APKs use the same certificate (`3fd2fa96...271d50`)
- Package name: both are `com.ainiang.chat.share`
- Digit count: both 9 digits, no string-comparison edge case

**Root cause partially identified.** It only happens on the in-app path; installing the exact same file from a file manager always works.

**Current mitigation**: after download, the dialog offers "Open Downloads folder", which jumps straight to the `Download` directory where the APK sits at the top.

**Not solved**: it is not fully automatic / zero-touch.

### 1.2 Keys survive offline extraction, not in-page execution

`api_key` is encrypted with Android Keystore + AES-GCM 256. Stealing the storage file, `adb backup`, or losing the phone — all useless to an attacker.

**But** `Vault.encrypt` / `Vault.decrypt` are exposed to the page. Anything that can run JS in the WebView can get the plaintext in two lines:

```js
var cipher = localStorage.getItem("api_key");   // ciphertext
var plain  = Vault.decrypt(cipher.slice(2));    // native decrypt
```

**This is an architectural limit, not a patchable hole.** Closing it would require all network calls to live in native code, so the key never enters the JS scope. Not done.

**Threat model, stated precisely**: offline extraction solved; in-page attacks unchanged.

### 1.3 Content filter is a single frontend layer

**Current**: `moderate()` runs before rendering; on a hit it replaces the text.

**Known weaknesses**:

1. **Repacking defeats it** — the filter logic and word list are frontend constants; unpack the APK, edit one string, done
2. **No native check** — nothing on the Java side inspects content
3. **Streaming edge case** — `callAIStream` renders token by token; the filter runs after assembly, so the raw text flashes on screen briefly
4. **Word list is in plaintext** — effectively a test set for anyone trying to bypass it

**Why not fixed**: the fix involves product decisions (reject vs. replace), not just code.

---

## 2. Deliberately not changing

| Item | Why |
|---|---|
| No certificate pinning | A cert rotation would permanently break updates for every user |
| `targetSdk 33` | Upgrading to 34/35 brings storage, notification, and background restrictions — regression cost outweighs benefit |
| `http` allowed for user endpoints | Needed for LAN self-hosted setups; update downloads are https-only |
| 1.8 MB single-file frontend | No build step; `codecheck.py` watches the size |
| Personal build keeps 3 storage permissions | It has a `SaveBox` bridge that reads/writes public directories by design |

---

## 3. Listed by audits, not yet fixed

| ID | Item | Status |
|---|---|---|
| M7 | Every bridge call spawns a raw thread — no pool, no lifecycle binding | Unfixed. A page loop can cause thread bloat |
| M9 | TTS writes one mp3 per synthesis, never deleted | Unfixed. Accumulates over long use |
| M10 | Multipart audio filename not escaped | Unfixed. Only affects filenames containing quotes |

---

## 4. About the personal build

**`com.ainiang.chat` was never in scope of the security work.**

Same signature, same codebase, but:

- one extra `SaveBox` bridge
- three extra storage permissions (including `MANAGE_EXTERNAL_STORAGE`)
- can read/write public directories

**So "the three builds are independent" needs a caveat**: data directories are independent, **permission surfaces are not**. The personal build can do considerably more.

It is not distributed.

---

## 5. Known weak spots in the code

Found by code review, listed honestly:

| Location | Issue |
|---|---|
| `installVerified()` | Copies a 3 MB file and verifies signature on a background thread; `installSys()` waits on a `CountDownLatch` for 20 s |
| `starPaint2()` | Rebuilds `canvasStars` every frame — 60 objects per frame at 60 memories, relies on GC |
| `recallMem()` | Runs `memNorm` over the whole table each retrieval; fine under 40 entries, slow beyond |
| `splitReply()` | Splits on punctuation — a long sentence with no punctuation never splits |
| `humanDelay()` | `Math.random()` jitter, no unit test; feel can only be judged by a human |
| `maybeProact()` | "Once a day" relies on a date string in `localStorage`; may fire twice across timezones |
| `checkSignature()` | Verifies only the current APK; no cross-check against the keystore's public key |
| Font subset | Only 3894 characters. Rare characters fall back to the system font (no mojibake, just a different glyph) |

---

## 6. How to verify these claims

```bash
# 1. 29-point self check
bash tools/selfcheck.sh

# 2. code size
python3 tools/codecheck.py app/assets/index.html

# 3. version code scheme: 900000000 + major*10000 + minor*100 + patch
#    8.13.4 → 900081304

# 4. certificate fingerprint
#    should be 3fd2fa96512f4fb4e5d550fd22307b37fd51930f8711314e3dd7136c97271d50
```

---

## 7. Reporting something not on this list

Please use this format:

```
What you did → what you expected → what actually happened
File + function name (or line number)
Does it reproduce every time
```

**"It's broken" alone is not actionable.**
