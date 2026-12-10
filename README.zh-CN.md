# AI娘 · AIniang

[English](README.md) | **简体中文**

> 一个安卓端的本地 AI 聊天应用。20 位有各自性格的 AI 拟人角色，加上你自己写的任何角色。
>
> 没有服务端，没有账号，不上传任何数据。聊天跑在你自己的 AI 接口上。

[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B-3DDC84.svg)]()
[![Size](https://img.shields.io/badge/APK-2.9%20MB-ff69b4.svg)]()
[![No Ads](https://img.shields.io/badge/Ads-none-brightgreen.svg)]()

---

> ⚠️ **需要 WebView / Chrome 80 以上。** 安卓 11 及更老的机器可能出现「页面出来了但点不动」——[看这里](#能不能用)。

## 界面

<table>
<tr>
<td align="center"><img src="app/assets/gallery/char-claude.jpg" width="150"><br><sub>Claude</sub></td>
<td align="center"><img src="app/assets/gallery/char-deepseek.jpg" width="150"><br><sub>DeepSeek</sub></td>
<td align="center"><img src="app/assets/gallery/char-wenxin.jpg" width="150"><br><sub>文心一言</sub></td>
<td align="center"><img src="app/assets/gallery/char-github.jpg" width="150"><br><sub>GitHub</sub></td>
</tr>
</table>

**记忆星图** —— 她记住的每件事变成一颗星。能缩放、能拖动，点一颗就展开。

<img src="app/assets/gallery/memory-map.jpg" width="300">

**好感度、心情，和一个聊天的全部记录** —— 0–100 的心形条越往后越难涨；
精力是条真曲线（晚上犯困、早上精神）；一个面板里收着她能发的红包额度、
你们共同的记忆、世界书，和所有导出。

<table>
<tr>
<td align="center"><img src="app/assets/gallery/affection.jpg" width="230"><br><sub>好感度 · 心情 · 最近走势</sub></td>
<td align="center"><img src="app/assets/gallery/chat-info.jpg" width="230"><br><sub>聊天信息：红包、记忆、导出</sub></td>
</tr>
</table>

**一段真实对话** —— 她有自己的说话方式、自己的动作、自己的节奏。
这是 DeepSeek，人设是「务实、穷、碗不离手」：

<table>
<tr><td>

> **你：**（发一张畸形的熊猫图）看看这个

> **DeepSeek：**（凑近看了眼）这熊猫，牙有点抽象 😑
>
> （歪头）大半夜让我看这个，你小子。

> **你：**这是通灵

> **DeepSeek：**（眨了眨眼）通灵啊。
>
> （端起碗，一脸镇定）通出来啥了，让它顺便给我变碗饭呗。

</td><td>
<img src="app/assets/gallery/chat-deepseek.jpg" width="240">
</td></tr>
</table>

**能看出「像人」在哪**：她先有反应再开口，不解释自己，不用总结收尾，
而且人设始终在线——那碗饭从头到尾都在手里。

---

## 能不能用

### ✅ 确认能用

| 设备 / 系统 | 结果 |
|---|---|
| 安卓 13 以上（内核 108+） | 验证通过 |
| **vivo Y35+ / OriginOS 3 / 安卓 13** | **实测正常** |
| 安卓 12 | 预期可用 |
| 任何 **Chrome / WebView 80 以上** 的机器 | 预期可用 |

### ⚠️ 可能用不了

| 设备 / 系统 | 状态 |
|---|---|
| **OPPO Reno2 / ColorOS 11.1 / 安卓 11** | **反馈打不开**（页面出来了但点什么都没反应） |
| 安卓 11 及以下 | 看内核版本，不一定 |
| 任何 **Chrome / WebView 低于 80** 的机器 | 跑不起来 |

### 为什么

这个 App 是一个 HTML 单文件，跑在安卓系统的 WebView 里。代码里用了
`?.`（可选链）和 `??`（空值合并），这两个要 **Chrome 80 以上**才认。

内核太旧的话，整个脚本解析失败——**页面能显示，但点哪里都没反应**。

国产系统（ColorOS、MIUI、EMUI）自带的内核往往是改过的，
语法支持比官方版落后一截。

### 怎么查自己的内核版本

用手机浏览器打开：

```
https://liulanmi.com/labs/core
```

- 显示 **80 以上** → 能用
- 显示 **80 以下** → 去应用商店更新「Android System WebView」和「Chrome」

OPPO 上这两个可能叫「WebView 浏览器」和「谷歌浏览器」，**两个都要更**。

### 最低要求

```
安卓 7.0 以上（API 24）
WebView / Chrome 80 以上
```

---

## 有什么

### 角色

- **20 位内置角色** —— 每人一套独立的性格、说话方式、藏起来的喜好。Claude 是规矩很多的文学少女，DeepSeek 说话短又爱哭穷，Grok 嘴欠，OpenCode 三个字回你。
- **自己写** —— 用大白话描述一个人，她就存在了。人设会过一遍检查，踩线的用波浪线标出来并拦住，可以让 AI 帮你改。
- **角色卡** —— 导成一个 `.json` 文件发给朋友，对方导入就能用。

### 关系

- **好感度 0–100** —— 从 10 开始（人设写了亲密关系会更高）。越往后越难涨。
- **藏起来的喜好** —— 每人四条，分别在 21 / 41 / 61 / 81 解锁。没到门槛你在界面上看不见，猜中了照样加分，但 App 不会告诉你是哪句话起的作用。
- **心情、精力、关系热度** —— 她晚上会困，早上精神好。
- **病娇模式** —— 按角色单独开，要两次确认。

### 记忆

- **长期记忆** —— 她记得你说过的事，聊到相关话题会翻出来。
- **遗忘曲线** —— 记忆会随时间淡掉（类似 FSRS 的可提取度模型），淡掉的进回收站而不是直接删。
- **记忆星图** —— 简约和银河两种画法。银河模式是分层旋转的螺旋星云，两层转速不同所以有视差。

### 对话

- **像真人打字** —— 回复有延迟，长回复拆成 2–3 条，有时候她自己先开口。
- **流式输出** —— 一个字一个字出来。
- **学你说话** —— 聊几十条之后她会摸清你怎么打字（短句？爱用省略号？带表情？），跟着你的节奏走。
- **表情包和颜文字** —— 8 个 emoji、12 个颜文字、2 张图片，还能自己加。

### 内容边界

不能改，也不能绕：

- 不碰现实政治、不聊领土争议
- 不教现实里的伤害方法——不写制毒、不写造武器、不写诈骗流程
- 不写脖子以下的性描写（脸、眼睛、头发、呼吸、嘴唇、颈侧可以）
- 不涉及未成年人的任何性内容或暴力内容
- 血腥模式可以开（两次确认），但上面这些一条都不放开

---

## 下载

去 [**Releases**](../../releases) 拿最新的 APK。

| 版本 | 包名 | 干什么用的 |
|---|---|---|
| `AIniang.apk` | `com.ainiang.chat.share` | 发给别人 |
| `AIniangTest.apk` | `com.ainiang.chat` | 自己用，权限多一些 |

> **小米 / 红米用户**：先去 设置 → 安全 → 纯净模式 关掉，不然系统不让装商店外的应用。

需要 Android 7.0 以上。

---

## 自己编译

不用 Gradle，只要 Android SDK 的命令行工具。

```bash
# 需要 JDK 8+、Android SDK Build-Tools 29+
cd app
bash build.sh            # 自用版
bash build-clean.sh      # 分享版（换包名、少几个权限）
bash build-release.sh    # 一次出三个包
```

签名要自己准备 keystore，改 `build.sh` 指向它。

**依赖**：没有。不用 androidx、不引第三方库，除了你自己配的接口，不发任何网络请求。

---

## 技术栈

| 层 | 用什么 |
|---|---|
| 界面 | 一个 `index.html`（HTML + CSS + JS 内联），塞进 WebView |
| 原生 | 约 1400 行 Java：8 个 JS 桥、密钥箱、更新流程 |
| 存储 | 网页侧 `localStorage`，原生侧 `SharedPreferences` |
| 加密 | Android Keystore + AES-GCM 256 存 API Key |
| 更新 | GitHub Releases + 带 RSA 签名的 `version.json` |

前端做成一个文件，是为了在手机上就能改，不用等构建。有 `codecheck.py` 盯着文件大小。

---

## 目录结构

```
app/
├── AndroidManifest.xml        自用版清单（6 条权限）
├── build.sh / build-clean.sh / build-release.sh
├── src/com/ainiang/chat/
│   └── MainActivity.java      全部原生代码
└── assets/
    ├── index.html             全部前端，约 10,800 行，按功能分段
    ├── fonts/                 霞鹜文楷子集（3894 字，864 KB）
    ├── stk/                   内置表情图
    └── gallery/               README 用的截图

tools/
├── selfcheck.sh               23 项自检
├── codecheck.py               代码规模体检
├── bump.sh                    改版本号（自动算 versionCode）
└── obf.js                     terser 混淆

docs/
├── 已知问题.md                还没解决的问题，诚实清单
├── handbook-en.md             英文版技术手册
└── known-issues-en.md         英文版已知问题
```

---

## 几个设计决定

**为什么前端是一个 2.8 MB 的单文件 HTML？** 免构建工具。改一个字符串不用等 webpack。代价是文件大，所以有脚本盯着规模。

**为什么不用 androidx？** 整个 App 只用到 WebView、Keystore、DownloadManager，都是系统 API。手打 APK 比配 Gradle 快。

**为什么内容过滤在前端？** 没有服务端，只能在客户端做。这意味着改包就能改规则——**这是个已知缺陷，不是疏忽**，写在 `docs/已知问题.md` 里了。

**为什么密钥加密还是挡不住高级攻击？** API Key 用 Android Keystore 加密，能挡住「拿到存储文件」「adb backup」这类离线攻击。但解密方法挂在页面上，页面里执行代码仍然能调用。要彻底解决得把网络请求全搬到原生层，是另一个量级的改造。

---

## 已知问题

见 [docs/已知问题.md](docs/已知问题.md)。简单说：

- 应用内更新在某些 ROM 上装不上，会退回「去文件管理」手动装
- 内容过滤是单层前端正则
- 没有证书固定（刻意的：证书轮换会让更新永久失联）
- `targetSdk 33`（还没升 34/35）

---

## 反馈

欢迎提 issue 和 PR。报 bug 请带上：

```
做了什么 → 期望什么 → 实际什么
文件名 + 函数名（或行号）
能不能每次都复现
```

前端是按 `/* ===== 功能名 ===== */` 分段的，搜功能名比搜行号好用。

---

## 协议

[AGPL-3.0](LICENSE)

随便用、随便改、随便分发，商用也行——但改了之后必须开源，**只做成网络服务不发布也要开源**。

---

## 免责声明

**这是我个人写着玩的，不是什么正经产品。**

- 代码、提示词、角色设定都是个人创作，按 AGPL-3.0 开源
- 聊天内容由**你自己配置的第三方 AI 接口**生成，我不控制也不存储
- 你或别人用这个项目（或它的衍生版本）做了什么、说了什么，**自己负责，与原作者无关**
- 角色名借用了真实 AI 产品的名字（Claude、ChatGPT 等），仅是玩梗，**与这些公司没有任何关系**
- 角色立绘是 AI 生成的图
- 不提供任何形式的担保，用坏了、数据丢了、被封号了，不负责

**如果接受不了上面任何一条，请不要使用。**
