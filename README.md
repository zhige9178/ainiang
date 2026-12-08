# AI娘

一个安卓端的 AI 聊天应用：本地 WebView 包一个单文件 HTML，20 位 AI 拟人角色 + 自建角色。

没有服务端，没有账号系统，不上传任何数据。聊天内容由你自己配置的 AI 接口生成。

---

## 界面

| 角色 | | |
|---|---|---|
| <img src="app/assets/gallery/char-claude.jpg" width="160"><br><sub>Claude</sub> | <img src="app/assets/gallery/char-deepseek.jpg" width="160"><br><sub>DeepSeek</sub> | <img src="app/assets/gallery/char-wenxin.jpg" width="160"><br><sub>文心一言</sub> |
| <img src="app/assets/gallery/char-github.jpg" width="160"><br><sub>GitHub</sub> | | |

**记忆星图** —— 把聊天里记住的事画成一片银河，能缩放、能拖动、点一颗就展开那条记忆。

<img src="app/assets/gallery/memory-map.jpg" width="300">

---

## 它是什么

- **20 位内置角色**：每位有独立的性格、说话风格、喜好、病娇类型
- **自建角色**：写人设就能造一个，支持角色卡导入导出
- **好感度系统**：从 10 分开始，靠聊天往上走，解锁她藏着的喜好
- **长期记忆**：会记你说过的事，聊到相关话题会翻出来；久不聊的会淡忘
- **记忆星图**：把记忆画成星系，能缩放、能拖动、能点开看
- **恋爱游戏风面板**：十级称号、精力、关系热度
- **拟人化**：回话有延迟、长回复拆成几条、隔久了会主动开口
- **可以关的边界**：默认不越线；血腥模式要两次确认；色情只到脖子以上

## 它不是什么

- 不是云端服务，**换手机要自己导数据**
- 不内置任何 AI 模型，**要自己填接口**（支持 OpenAI 兼容格式、Claude、Gemini 等）
- 不保证内容安全到可以商用，**娱乐用途，自己负责**

---

## 快速开始

### 用现成的 APK

去 [Releases](../../releases) 下最新版，装到安卓手机上。

小米/红米用户需要先关掉「纯净模式」，否则装不了非商店应用。

### 自己编译

不需要 Gradle，只用 Android SDK 的命令行工具：

```bash
# 需要有 aapt / javac / d8 / apksigner / zipalign
cd app
bash build.sh            # 出测试版
bash build-clean.sh      # 出分享版（换包名、去存档桥）
bash build-release.sh    # 一次出三个包
```

签名需要自己准备 keystore，改 `build.sh` 里的路径和密码来源。

### 需要什么

| 依赖 | 版本 |
|---|---|
| JDK | 8 或以上 |
| Android SDK Build-Tools | 29.0.3 或以上 |
| Node.js | 只用于混淆和测试，可以不装 |

---

## 目录结构

```
app/
├── AndroidManifest.xml        自用版清单（6 条权限）
├── build.sh                   自用版构建
├── build-clean.sh             分享版构建（删权限、换包名）
├── build-release.sh           一次出三个包
├── src/com/ainiang/chat/
│   └── MainActivity.java      全部原生代码：8 个 JS 桥、密钥箱、更新流程
└── assets/
    ├── index.html             全部前端，6200+ 行，按功能分段注释
    ├── fonts/                 霞鹜文楷子集（3894 字，884KB）
    └── stk/                   内置表情图

tools/
├── selfcheck.sh               29 项自检：环境、源码、签名、版本号
├── codecheck.py               代码规模体检
├── bump.sh                    改版本号（自动算 versionCode）
├── obf.js                     terser 混淆
└── loadcheck.js               jsdom 加载测试

docs/
├── 交接手册.md                完整技术文档
└── 已知问题.md                还没解决的问题，诚实清单
```

---

## 几个设计决定

**为什么前端是一个 1.8MB 的单文件 HTML**

免构建工具。改一个字符串不用等 webpack 跑完，手机上也能改。代价是文件大，所以有 `codecheck.py` 盯着规模。

**为什么不用 androidx / Gradle**

整个 App 只用到系统的 WebView、Keystore、DownloadManager，没有第三方依赖。手打 APK 比配 Gradle 快。

**为什么内容过滤在前端**

没有服务端，只能在客户端做。这意味着改包就能改规则——**这是个已知缺陷，不是疏忽**，写在了 `docs/已知问题.md` 里。

**为什么密钥加密还是挡不住高级攻击**

`api_key` 用 Android Keystore + AES-GCM 加密，能挡住「拿到存储文件」「adb backup」这类离线攻击。但加解密方法挂在页面上，页面里执行代码仍然能拿到明文。要彻底解决得让密钥不进 JavaScript 作用域，是另一个量级的改造。

---

## 内容分级

### 默认

- 不写血腥、虐待、肢解的过程
- 不写露骨性描写，**尺度线在脖子以上**
- 不碰现实政治

### 血腥模式（需要两次确认）

放开虚构的血腥描写，但**法律红线不放开**：

- 不写可操作的伤害方法（配药、剂量、步骤）
- 不教违法犯罪方法
- 不教唆自伤
- 不涉未成年人

### 人设审核

自建角色的人设会过一遍检查，踩线的用红色波浪线标出来并拦住保存。可以点「AI 帮我改」让模型改写。

---

## 免责声明

**这个项目是我个人写着玩的，不是什么正经产品。**

- 代码、提示词、角色设定都是个人创作，**按 AGPL-3.0 协议开源**
- 聊天内容由**你自己配置的第三方 AI 接口**生成，我不控制也不存储
- 使用者用这个项目（或它的衍生版本）做了什么、说了什么，**由使用者自己负责，与原作者无关**
- 角色名借用了真实 AI 产品的名字（Claude、ChatGPT 等），仅是玩梗，**与这些公司没有任何关系**
- 角色立绘是 AI 生成的图
- 不提供任何形式的担保，用坏了、数据丢了、被封号了，我不负责

**如果你不能接受上面任何一条，请不要使用。**

---

## 协议

[AGPL-3.0](LICENSE)

简单说：你可以随便用、随便改、随便分发，但**改了之后也必须开源**，包括把它做成网络服务的情况。
