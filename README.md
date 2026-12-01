# WordTalk

一台把背单词做成掌机体验的 Android 离线 App。

不是词书，也不是课程表：首页是一圈功能转盘，选一个进去，学完就退出来。当前版本 `0.10.0`，还在开发中。

![第一次启动](docs/screenshots/01-first-run.png)

## 现在能做什么

- **首页六格**：待复习 / 学新词、默写、构词、阅读、热词、我的。转盘左右选，中心键进入，`MENU` 返回。
- **学新词**：先看词，再做选择题；答对自动下一词，答错停下看答案；答过的词按 `▼` 回去不重做。
- **阅读**：10 篇短文，点正文里的任意单词弹出释义、音标和例句；支持整篇朗读、显示中文、读后 3 题。
- **热词**：翻卡片看网络热词和“老美怎么说”。
- **我的**：发音自检、联网状态、震动反馈、待复习、关于、致谢。
- **复习**：按 FSRS 记忆曲线把到期的词排到首页；点过的生词会进入复习队列。
- **第一次启动**：一张单页说明，告诉用户转盘怎么用、点词是什么、数据存在哪；只出现一次。

| 首页 | 阅读 | 致谢 |
| --- | --- | --- |
| ![首页](docs/screenshots/02-home.png) | ![阅读](docs/screenshots/03-reading.png) | ![致谢](docs/screenshots/04-thanks.png) |

## 技术栈

- Kotlin + Jetpack Compose（Material 3）
- 单模块 `:app`，包名 `com.wordtalk.app`
- `minSdk 26` / `compileSdk 35` / `targetSdk 35`
- 数据层是手写 `SQLiteOpenHelper`（`data/Db.kt`），没有 Room
- 导航是手写返回栈（`ui/AppNav.kt`），没有 navigation-compose
- 发音用系统 TTS；跟读识别走本机识别引擎，联网只做兜底
- 复习调度是本地 FSRS 纯函数实现
- 界面只有一套“夜航”深色配色

## 构建

需要 JDK 17 和 Android SDK 35。

```bash
# 1. 在 local.properties 里写 SDK 路径（这个文件不进版本库）
sdk.dir=/path/to/Android/Sdk

# 2. 编译调试包
./gradlew :app:assembleDebug
```

Windows：

```bat
gradlew.bat :app:assembleDebug
```

Release 签名从根目录的 `keystore.properties` 读取；这个文件和 `keystore/` 都不进版本库。没有签名文件时仍可编译 debug 包。

## 目录

```
app/src/main/java/com/wordtalk/app/
├─ MainActivity.kt          入口；全屏沉浸 + 固定夜航配色
├─ AppNav.kt                单页栈 + 常驻转盘
├─ data/                    手写 SQLite、词库、Prefs
├─ domain/                  FSRS、判分等纯逻辑
├─ speech/                  TTS、录音、识别引擎
└─ ui/
   ├─ home/                 六格首页
   ├─ learn/                学新词：REVEAL → QUIZ → DONE
   ├─ reading/              阅读列表 + 正文 + 点词 + 读后题
   ├─ slang/                热词卡片
   ├─ mine/                 设置 / 关于 / 致谢
   ├─ welcome/              第一次启动说明
   └─ components/           转盘、图标、按键等手绘组件
```

## 数据与许可

- 单词释义与音标：**ECDICT**，MIT License。
- 例句：**Tatoeba**，CC-BY 2.0 FR。
- 应用内的短文、读后题与故事为项目原创内容；引用公开语料时保留上述署名。
- 代码许可：**待定**（上传 GitHub 前请选择 MIT / Apache-2.0 / 其他，并补 `LICENSE`）。

## 致谢

- **豆包 / Doubao**：从界面结构、代码实现到内容整理，持续参与这个项目。
- **Kotlin、Jetpack Compose、AndroidX**：界面、构建与运行时的基础。
- **ECDICT、Tatoeba**：单词释义、音标与例句。
- **GitHub 开源社区**：以及所有给这个项目提过意见、试过这盘掌机的人。

## 状态

这是一个可运行的个人项目，不是完整商业产品。

- 默写、构词仍是占位页，点进去会说明“还在做”。
- 阅读目前 10 篇；没有云同步、没有登录、没有推送。
- 学习记录只存在本机 SQLite / SharedPreferences，卸载即清空。
- 目前只在 Android 模拟器和本地设备上验证过，未上架应用商店。
