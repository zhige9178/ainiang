# AIniang · AI娘

**English** | [简体中文](README.zh-CN.md)

> A local-first AI chat app for Android. 20 anime-style AI personas with their own personalities, plus whatever character you write yourself.
>
> No server. No account. Nothing uploaded. Chat runs on whatever AI endpoint you plug in.

[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B-3DDC84.svg)]()
[![Size](https://img.shields.io/badge/APK-2.9%20MB-ff69b4.svg)]()
[![No Ads](https://img.shields.io/badge/Ads-none-brightgreen.svg)]()

---

> ⚠️ **Requires WebView / Chrome 80 or newer.** On Android 11 and older the page may show but nothing responds — [see Compatibility](#compatibility).

## Screenshots

<table>
<tr>
<td align="center"><img src="app/assets/gallery/char-claude.jpg" width="150"><br><sub>Claude</sub></td>
<td align="center"><img src="app/assets/gallery/char-deepseek.jpg" width="150"><br><sub>DeepSeek</sub></td>
<td align="center"><img src="app/assets/gallery/char-wenxin.jpg" width="150"><br><sub>ERNIE Bot</sub></td>
<td align="center"><img src="app/assets/gallery/char-github.jpg" width="150"><br><sub>GitHub</sub></td>
</tr>
</table>

**Memory Galaxy** — every fact she remembers becomes a star. Zoom, pan, tap one to open it.

<img src="app/assets/gallery/memory-map.jpg" width="300">

**Affection, mood, and one chat's whole history** — a 0–100 meter that gets harder to
raise the higher it goes, a real energy curve (she's tired at night, chatty in the morning),
and a single panel that holds her red-packet budget, your shared memory, the world book,
and every export.

<table>
<tr>
<td align="center"><img src="app/assets/gallery/affection.jpg" width="230"><br><sub>Affection · mood · 7-day trend</sub></td>
<td align="center"><img src="app/assets/gallery/chat-info.jpg" width="230"><br><sub>Chat info: red packets, memory, exports</sub></td>
</tr>
</table>

**A real conversation** — she has her own way of talking, her own body language, her own timing.
This is DeepSeek, whose persona is "blunt, broke, always holding a bowl of rice":

<table>
<tr><td>

> **You:** *(sends a picture of a deformed panda)* look at this

> **DeepSeek:** *(leans in)* This panda. The teeth are a bit... abstract 😑
>
> *(tilts head)* Showing me this in the middle of the night, kid.

> **You:** it's called 通灵 (spirit channeling)

> **DeepSeek:** *(blinks)* Channeling, huh.
>
> *(picks up bowl, completely deadpan)* So what did it channel? Tell it to conjure me a bowl of rice while it's at it.

</td><td>
<img src="app/assets/gallery/chat-deepseek.jpg" width="240">
</td></tr>
</table>

Notice what makes it feel human: she reacts before she speaks, she doesn't explain herself,
she doesn't wrap things up with a summary, and she stays in character (the rice bowl never leaves her hands).

---

## Compatibility

### ✅ Works

| Device / System | Result |
|---|---|
| Android 13+ (WebView 108+) | Verified |
| vivo Y35+ / OriginOS 3 / Android 13 | **Verified working** |
| Android 12 | Expected to work |
| Any device with **Chrome / WebView 80 or newer** | Expected to work |

### ⚠️ May not work

| Device / System | Status |
|---|---|
| **OPPO Reno2 / ColorOS 11.1 / Android 11** | **Reported broken** — page renders but nothing responds |
| Android 11 and older | Depends on the WebView version |
| Any device with **Chrome / WebView below 80** | Will not run |

### Why

The app is a single HTML file running inside Android's WebView. It uses
`?.` (optional chaining) and `??` (nullish coalescing), which need
**Chrome 80+**. On older WebViews the whole script fails to parse — the page
shows up but every tap does nothing.

Some Chinese ROMs (ColorOS, MIUI, EMUI) ship a modified WebView whose syntax
support lags behind the official Chromium build.

### Check your WebView version

Open this in your phone's browser:

```
https://liulanmi.com/labs/core
```

- **80 or higher** → should work
- **below 80** → update **Android System WebView** and **Chrome** from your app store

On OPPO it may be listed as 「WebView 浏览器」or「谷歌浏览器」. Update both.

### Minimum requirements

```
Android 7.0+ (API 24)
WebView / Chrome 80+
```

---

## Features

### Characters

- **20 built-in personas** — each with a distinct personality, speech pattern, and set of hidden preferences. Claude is a well-mannered bookworm; DeepSeek is blunt and broke; Grok talks trash; OpenCode answers in three words.
- **Write your own** — describe a character in plain language and she exists. Persona text goes through a safety pass: anything that crosses the line gets underlined and blocked, with an AI rewrite option.
- **Character cards** — export a character to a `.json` file, send it to a friend, they import it.

### Relationship

- **Affection 0–100** — starts at 10 (or higher if your persona implies closeness). Rises with conversation, harder to gain as it gets higher.
- **Hidden preferences** — each character has four likes, unlocked at 21 / 41 / 61 / 81. Below the threshold they're invisible — guessing right still earns points, but the app never tells you which line landed.
- **Mood, energy, relationship heat** — she gets tired at night, perks up in the morning.
- **Yandere mode** — optional, per character, with a two-step confirmation.

### Memory

- **Long-term memory** — she remembers facts about you and brings them up when relevant.
- **Forgetting curve** — memories decay over time (FSRS-like retention model) and get recycled rather than deleted.
- **Memory galaxy** — two visual modes (minimal / galaxy). The galaxy mode renders layered spiral nebulae that rotate at different speeds for parallax.

### Conversation

- **Human-like pacing** — replies arrive after a delay, long replies get split into 2–3 bubbles, she sometimes opens a conversation on her own.
- **Streaming output** — token by token, like a real chat.
- **Speech-style learning** — after a few dozen messages she picks up *how* you type (short? lots of ellipses? emoji?) and matches your rhythm.
- **Stickers & kaomoji** — 8 emoji, 12 kaomoji, 2 images, plus anything you import.

### Content boundaries

Non-negotiable, non-configurable:

- No political commentary, no territorial disputes
- No instructions for real harm — no drug synthesis, no weapons, no fraud methods
- No sexual content below the neck (face, eyes, hair, breath, lips, neck are fine)
- No minors in any sexual or violent context
- Gore mode can be enabled (two confirmations) but never waives the above

---

## Download

Grab the latest APK from [**Releases**](../../releases).

| Build | Package | Purpose |
|---|---|---|
| `AIniang.apk` | `com.ainiang.chat.share` | For sharing |
| `AIniangTest.apk` | `com.ainiang.chat` | Personal build, extra permissions |

> **Xiaomi / Redmi users**: turn off "Pure Mode" in Settings → Security, otherwise the system blocks apps from outside the store.

Requires Android 7.0+.

---

## Build from source

No Gradle. Just the Android SDK command-line tools.

```bash
# Requires: JDK 8+, Android SDK Build-Tools 29+
cd app
bash build.sh            # personal build
bash build-clean.sh      # share build (different package, fewer permissions)
bash build-release.sh    # all three at once
```

You'll need your own keystore. Edit `build.sh` to point at it.

**Dependencies**: none. No androidx, no third-party libraries, no network calls except the ones you configure.

---

## Tech stack

| Layer | What |
|---|---|
| UI | Single `index.html` (HTML + CSS + JS inline), loaded in a WebView |
| Native | ~1400 lines of Java: 8 JS bridges, Keystore wrapper, update flow |
| Storage | `localStorage` on the web side, `SharedPreferences` for native |
| Crypto | Android Keystore + AES-GCM 256 for API keys |
| Updates | GitHub Releases + RSA-signed `version.json` |

The whole frontend is one file so you can edit it on a phone without a build step. There's a `codecheck.py` that watches the file size.

---

## Project structure

```
app/
├── AndroidManifest.xml        personal build (6 permissions)
├── build.sh / build-clean.sh / build-release.sh
├── src/com/ainiang/chat/
│   └── MainActivity.java      all native code
└── assets/
    ├── index.html             all frontend, ~10,800 lines, sectioned by feature
    ├── fonts/                 LXGW WenKai subset (3894 chars, 864 KB)
    ├── stk/                   built-in sticker images
    └── gallery/               screenshots for this README

tools/
├── selfcheck.sh               23-point pre-flight check
├── codecheck.py               code size / structure check
├── bump.sh                    version bump (auto-computes versionCode)
└── obf.js                     terser minification

docs/
├── handbook-en.md              full technical handbook (English)
├── known-issues-en.md          known issues, honest list (English)
└── 已知问题.md                 same issues (Chinese)
```

---

## Design decisions

**Why a 2.8 MB single HTML file?** No build tooling. Change one string, no webpack wait. The tradeoff is size, so there's a checker watching it.

**Why no androidx?** The app only uses WebView, Keystore, and DownloadManager — all system APIs. Hand-assembling the APK is faster than configuring Gradle for this.

**Why is content filtering in the frontend?** There's no server. It has to run client-side. That means repacking the APK defeats it — this is a **known limitation**, documented in `docs/已知问题.md`, not an oversight.

**Why doesn't Keystore protect everything?** API keys are encrypted with Android Keystore, which stops offline extraction (stolen files, adb backup). But the decrypt method is exposed to the page, so code running *inside* the page can still call it. Closing that gap would require moving all network calls to native code — a much bigger change.

---

## Known issues

See [docs/known-issues-en.md](docs/known-issues-en.md). The short version:

- In-app update fails on some ROMs — falls back to opening the Downloads folder
- Content filter is single-layer frontend regex
- No certificate pinning (deliberate: cert rotation would brick updates)
- `targetSdk 33` (not yet 34/35)

---

## Contributing

Issues and PRs are welcome. If you're reporting a bug, please include:

```
What you did → what you expected → what actually happened
File + function name (or line number)
Whether it reproduces every time
```

The frontend is sectioned with `/* ===== Feature Name ===== */` comments — search for the feature, not the line.

---

## License

[AGPL-3.0](LICENSE)

Use it, modify it, redistribute it, even commercially — but if you do, your version must also be open source, **including when you only run it as a web service**.

---

## Disclaimer

**This is a personal hobby project, not a product.**

- All code, prompts, and character designs are original work, released under AGPL-3.0
- Chat content is generated by **whatever third-party AI endpoint you configure** — I neither control nor store it
- What you or anyone else does with this software (or a fork of it) **is your own responsibility, not mine**
- Character names borrow from real AI products (Claude, ChatGPT, etc.) as parody. **No affiliation with those companies.**
- Character art is AI-generated
- No warranty of any kind. Broken installs, lost data, banned accounts — not my problem

**If you can't accept any of the above, please don't use it.**
