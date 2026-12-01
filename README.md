# WordTalk

**面向 Android 的离线英语词汇学习应用。**

WordTalk 采用掌机式转盘交互：通过转盘与中央按键完成主要操作，提供单词学习、间隔复习、阅读理解、热词浏览和本地学习记录管理。应用无需登录，核心功能可离线使用，学习进度仅保存在当前设备。

- 当前版本：`0.10.0`
- 平台：Android 8.0 及以上（minSdk 26）
- 开发状态：开发版，功能持续迭代

## 功能

- **转盘式主界面**：首页提供待复习 / 学新词、默写、构词、阅读、热词、我的六个入口。使用转盘切换，中央按键进入，`MENU` 返回。
- **单词学习**：每三个新词为一组。先浏览单词与释义，再完成一组释义选择题；答对后自动进入下一题，答错时停留显示正确答案。
- **间隔复习**：根据 FSRS 记忆曲线计算到期单词，并将其排入复习队列。学习过的单词会自动进入后续复习。
- **阅读理解**：内置 10 篇 A2–B1 难度的原创短文。支持点击正文单词查看释义、音标与例句，整篇朗读，中文对照，以及每篇 3 道读后题。
- **热词浏览**：以卡片形式浏览网络热词及对应英文表达。
- **发音与跟读**：使用系统 TTS 朗读单词；跟读识别优先使用本机识别引擎，联网仅作为兜底。
- **本地优先**：不要求账号，不上传词表与学习进度。数据保存在本机 SQLite 与 SharedPreferences 中。
- **首次启动引导**：首次打开时显示一页操作说明，介绍转盘、点词和本地存储方式；确认后不再重复出现。

默写与构词目前为占位入口，尚未提供完整功能。

## 界面

| 首次启动 | 首页 | 阅读 |
| --- | --- | --- |
| <img src="docs/screenshots/01-first-run.png" width="240" alt="首次启动"> | <img src="docs/screenshots/02-home.png" width="240" alt="首页"> | <img src="docs/screenshots/03-reading.png" width="240" alt="阅读"> |

应用采用统一的深色界面与单一配色方案，不提供主题切换。

## 技术栈

- Kotlin + Jetpack Compose（Material 3）
- 单模块 `:app`，`applicationId` 为 `com.wordtalk.app`
- `minSdk 26` / `compileSdk 35` / `targetSdk 35`
- 本地数据使用 SQLite（`SQLiteOpenHelper`），未引入 Room
- 单 Activity + 轻量自定义返回栈（`ui/AppNav.kt`），未引入 navigation-compose
- 发音使用系统 TTS；跟读识别使用本机识别引擎
- 复习调度为本地 FSRS 纯函数实现
- 界面仅保留一套深色主题

## 构建

需要 JDK 17 与 Android SDK 35。

```bash
# 1. 在 local.properties 中配置 Android SDK 路径（该文件不进入版本库）
sdk.dir=/path/to/Android/Sdk

# 2. 编译调试包
./gradlew :app:assembleDebug
```

Windows：

```bat
gradlew.bat :app:assembleDebug
```

Release 构建从根目录的 `keystore.properties` 读取签名信息，`keystore.properties` 与 `keystore/` 均不进入版本库。没有签名文件时仍可编译 debug 包。

## 目录结构

```text
app/src/main/java/com/wordtalk/app/
├─ MainActivity.kt          应用入口；沉浸式显示与主题设置
├─ AppNav.kt                单页栈导航与常驻转盘
├─ data/                    SQLite、词库导入、偏好设置
├─ domain/                  FSRS、判分等纯逻辑
├─ speech/                  TTS、录音与识别引擎
└─ ui/
   ├─ home/                 六格首页
   ├─ learn/                单词学习：浏览 → 选择题 → 完成
   ├─ reading/              阅读列表、正文、点词与读后题
   ├─ slang/                热词卡片
   ├─ mine/                 设置、发音自检与关于
   ├─ welcome/              首次启动引导
   └─ components/           转盘、图标、按键等通用组件
```

## 数据来源与许可

- 单词释义与音标：**ECDICT**，MIT License。
- 例句：**Tatoeba**，CC-BY 2.0 FR。
- 内置阅读短文、读后题与故事为项目原创内容；引用公开语料时保留上述署名。
- 本仓库暂未添加代码许可证（`LICENSE`）。在补充许可证前，代码默认保留所有权利，不应视为已采用开源许可。

## 当前状态

- 当前为 `0.10.0` 开发版，不是完整商业产品。
- 默写、构词仍为占位页面。
- 阅读内容目前为 10 篇；暂不提供账号、云同步和推送。
- 学习记录仅保存在本机，卸载应用后会清空。
- 目前仅在 Android 模拟器与本地设备上验证，尚未上架应用商店。

## 反馈

欢迎通过 [GitHub Issues](https://github.com/flahertyricks-hue/WordTalk/issues) 提交问题与建议。
