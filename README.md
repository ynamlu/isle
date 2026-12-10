# 心屿（Isle）

> **一座会记住你的心灵小岛**
> 面向大学生的 AI 情绪支持应用

<img src="docs/封面.png" alt="心屿 · 封面" width="100%"/>

<img src="docs/心屿-新图标.png" alt="心屿 · 新图标" width="88"/>

---

## 怎么读这份文档

只想快速了解作品，看「这是什么」「核心能力」和「产品截图」就够了。

想运行或检查代码，直接跳到「10 分钟极速复现」和「测试与验证」。

关心安全边界，重点看「安全路由」「本地匿名账户」和「隐私与安全」。

这份 README 写给开发者和技术评委。语言尽量直白，但不省略必要的技术细节。

---

## 这是什么

心屿是一款原生 Android **情绪支持应用**。

竞赛进展：已获省赛二等奖，现进入国赛阶段。

它提供三种预设角色（闺蜜、家人、老师）和八个常见场景，也支持自建角色；配合自由聊、听我吐槽、帮我分析、陪我呼吸、场景引导五种模式，帮用户把情绪说出来、理清楚。记忆条目与向量保存在手机本地；记忆抽取会将本轮对话文本发送到配置的模型服务，数据处理边界见下方隐私说明。

心屿不是心理咨询或医疗诊断工具，也不提供恋人式陪聊：

- 不诊断、不治疗、不承诺疗效；
- 不提供恋人角色，不进行恋爱或暧昧角色扮演；
- 高危或危机表达会暂停角色扮演，优先引导联系真人；
- 不收集年龄、身份证、学籍信息。

> 如果你正经历强烈痛苦或危机，请优先联系真人帮助，而不是只依赖应用。

---

## 产品边界

| 项目 | 边界 |
| --- | --- |
| 角色 | 三种预设：闺蜜、家人、老师；可自建；关系类型限于闺蜜、老师、朋友、家人、自定义 |
| 适用人群 | 大学生及需要轻量情绪支持的成年人 |
| 不做 | 心理诊断、治疗、危机替代、恋爱陪伴 |
| 危机处理 | 固定话术 + 12356 / 120 / 110 / 学校心理中心 / 辅导员 |
| 数据 | 聊天、记忆、向量默认只在本机；账号只做本机身份识别 |

---

## 核心能力

### 1. 角色、场景与模式

| 能力 | 说明 |
| --- | --- |
| 三种预设角色 | 闺蜜「小屿」、家人「阿岚」、老师「林深」 |
| 自定义角色 | 名称、性格、背景、说话风格、开场白；不提供恋爱关系 |
| 八个预设场景 | 期末复习焦虑、面试失败、宿舍关系、家庭冲突、失眠、低动力、孤独、只想被听见 |
| AI 主动开场 | 选场景后由 AI 先开口，用户不用先组织语言 |
| 五种模式 | 自由聊、听我吐槽、帮我分析、陪我呼吸、场景引导 |

### 2. 四栏导航与启动体验

- 启动后按账户和资料加载状态进入登录、锁屏或首页；
- 底部四栏：**首页、场景、记忆、我的**；
- 聊天、角色编辑、账户等二级页面自动隐藏底部栏；
- 图标：深海渐变、心形对话空间、消息点、月牙与涟漪。

### 3. 规则优先的安全路由

| 机制 | 说明 |
| --- | --- |
| 情绪与风险检测 | `SafetyEngine` 本地规则优先，输出 NONE / WATCH / HIGH / CRISIS |
| 安全策略路由 | `ConversationOrchestrator` 按本地评估结果确定路由；高危与危机不调用模型 |
| 输出校验 | `ResponseValidator` 拦截 AI 身份暴露、危险方法、倾听模式给建议 |
| 危机支持 | 固定话术，角色扮演暂停；12356 / 120 / 110 / 学校心理中心 |
| 可解释 | 聊天页可查看“情绪、风险、路由、模式”的结构化说明 |

### 4. 本地长期记忆

| 能力 | 说明 |
| --- | --- |
| 自动抽取 | 每轮对话后由模型提炼值得记住的事实 |
| 端侧向量化 | `bge-small-zh-v1.5` int8，512 维，在手机本地推理 |
| 语义召回 | 语义 0.8 + 关键词 0.2 + 重要度 0.1，Top-6 注入 |
| 角色隔离 | 每个角色独立记忆库 |
| 折叠管理 | 记忆页按角色折叠；展开查看，点“管理”进入该角色记忆管理 |
| 可编辑 | 搜索、编辑、删除（支持撤销）、清空 |
| 安全 | 高危或危机对话不写入长期记忆 |

### 5. 本地匿名账户

| 机制 | 说明 |
| --- | --- |
| 本地注册与登录 | 昵称加密码，不联网、不收集手机号、邮箱或实名 |
| 密码保护 | PBKDF2WithHmacSHA256，随机盐，210,000 次迭代 |
| 恢复码 | 只显示一次，可验证当前密码后重新生成 |
| 应用锁 | 后台超过 60 秒回到前台需要重新解锁；5 次失败锁定 |
| 删除账户 | 清除账户、角色、聊天、记忆、图片、模型配置与资料 |
| 能力边界 | 只做本机身份识别，不做学籍或实名核验 |

### 6. 对话体验

- SSE 流式回复采用增量节流与气泡级刷新，等待首字时展示动态思考提示；
- 长按消息气泡支持复制文本、删除单条消息，以及重新生成最新一条助手回复；
- 支持图片输入与全屏查看（双指缩放、双击放大/还原与限幅拖动）；
- 翻看历史消息时不打断滚动，右下角提供一键「回到底部」按钮；
- 失败重试不污染历史，未配置模型或鉴权失败时提供「去设置」直达模型服务页；
- 停止生成保留已收到内容，情绪手账生成支持随时取消；
- 聊天页顶栏收敛二级操作至右上角「更多」菜单，防误触清空会话，并保留 Agent Trace 与角色主题色；
- 输入框获得焦点后仅在键盘未弹出时温和重试，兼容懒加载或插件式第三方输入法。

### 7. 情绪手账

结束一段深度对话后，点聊天页右上角 ✨ 或“生成手账”：

- 模型从对话中提炼一句金句、标题和情绪；
- 生成 1080×1440 的品牌渐变手账图；
- 右下角自带渠道二维码，指向分享落地页；
- 点“保存图片”保存到 `Pictures/心屿/`，再分享至朋友圈或小红书。

二维码地址可通过 `local.properties` 的 `SHARE_QR_URL` 配置；当前落地页为 <https://isle.ynatech.xyz/>。

---

## 产品截图

| 启动封面 | 首页与四栏导航 |
| --- | --- |
| ![](docs/screenshots/01_splash.png) | ![](docs/screenshots/02_home.png) |

| 场景 | 聊天 |
| --- | --- |
| ![](docs/screenshots/03_scenarios.png) | ![](docs/screenshots/04_chat.png) |

| 记忆折叠 | 记忆展开 |
| --- | --- |
| ![](docs/screenshots/05_memory_collapsed.png) | ![](docs/screenshots/06_memory_expanded.png) |

| 我的 | 关于心屿 |
| --- | --- |
| ![](docs/screenshots/07_me.png) | ![](docs/screenshots/08_about.png) |

---

## 安装正式版

从 [GitHub Release](https://github.com/ynamlu/isle/releases/tag/v2.3.8) 下载签名 APK。多数 Android 手机选 `arm64-v8a`，旧 32 位设备选 `armeabi-v7a`。首次打开可先体验本地功能，联网对话在“我的 → 模型服务”配置。

## 10 分钟极速复现

### 环境要求

| 依赖 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 17+ | 构建使用 JDK 17 字节码 |
| Android SDK | Platform 37 / Build-Tools 36 | `minSdk 26`、`compileSdk 37` |
| Gradle | 9.6.0 | 随仓库提供 Wrapper |
| 网络 | 可访问 Google Maven / Maven Central | 首次构建需拉取依赖 |

> 不需要 Android Studio，命令行即可构建、安装与测试。

### ① 克隆仓库

```bash
git clone https://github.com/ynamlu/isle.git
cd isle
```

### ② 配置 Android SDK

创建 `local.properties`（已被 `.gitignore` 排除）：

```properties
# macOS
sdk.dir=/Users/你的用户名/Library/Android/sdk
# Windows
# sdk.dir=C\:\\Users\\你的用户名\\AppData\\Local\\Android\\Sdk
# Linux
# sdk.dir=/home/你的用户名/Android/Sdk
```

### ③ 选择体验路径

- **无模型 Key**：安装提交包里的 APK，点“先体验”进入首页。可查看预设角色、场景和演示记忆，也可核对本地安全路由。
- **体验完整对话**：在“我的 → 模型服务”填写 OpenAI 兼容接口地址、模型 ID 和自己的 Key，点“测试连接”后保存。随后选“期末复习焦虑”及一个角色，完成对话、查看记忆并尝试保存手账。

首次拉取构建依赖的时间与网络有关。已有 Android 环境时，可按以下步骤从源码复现。

### ④ 构建

```bash
./gradlew assembleDebug          # macOS / Linux
gradlew.bat assembleDebug        # Windows
```

产物：

```text
app/build/outputs/apk/debug/app-arm64-v8a-debug.apk   # 现代手机
app/build/outputs/apk/debug/app-armeabi-v7a-debug.apk # 旧机型
```

### ⑤ 安装

```bash
adb install -r app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
```

首次启动：

```text
创建本地账户或点“先体验” → 首页
```

### ⑥ 测试

```bash
# 一键复现：检查 JDK / SDK → 单测 → 构建 → 输出 APK 校验值
./scripts/reproduce.sh

./gradlew :app:testDebugUnitTest
./gradlew connectedDebugAndroidTest
./gradlew :app:testDebugUnitTest --tests '*OpenAiClientE2eTest*' -Disle.e2e=1
./scripts/verify-ai-connection.sh
```

---

## 技术架构

![心屿端侧系统架构](docs/diagrams/heart-isle-architecture.svg)

UI 通过 ViewModel 发起操作；安全评估、Prompt 组装和数据访问在 Android 端协作完成。普通对话经 OpenAI 兼容接口访问模型服务；记忆向量化在设备端运行。

### 安全路由与模型调用

![消息安全路由与模型调用边界](docs/diagrams/safety-routing.svg)

NONE / WATCH 进入普通回复路径；HIGH / CRISIS 由本地逻辑返回固定话术，不发起模型请求。普通回复完成后才触发记忆抽取。

### 端侧记忆

- `bge-small-zh-v1.5` int8，512 维，23.9MB；
- WordPiece 分词 + CLS 池化 + L2 归一化；
- Room BLOB 存储向量；
- 召回：语义 0.8 + 关键词 0.2 + 重要度 0.1；
- 向量不可用时自动降级为关键词匹配。

记忆候选由配置的模型服务根据本轮用户输入和助手回复抽取；候选向量化、去重与持久化在设备端完成。保存后的记忆条目和向量不会自动上传。

### 本地账户

- PBKDF2WithHmacSHA256 + 随机盐 + 210,000 次迭代；
- Android Keystore 加密账户数据；
- 恢复码只存哈希；
- 应用锁 60 秒；
- 删除账户清空本地数据。

### 模型接入与本地配置

应用直连配置的 OpenAI 兼容服务。地址、模型 ID 和 Key 均可在“我的 → 模型服务”修改，无需重新构建。构建可以提供默认地址和模型 ID，不内置模型 Key。

---

## 技术栈

| 层次 | 选型 | 版本 |
| --- | --- | --- |
| 语言 | Kotlin | 2.3.21 |
| 构建 | AGP / Gradle | 9.4.1 / 9.6.0 |
| 界面 | Jetpack Compose + Material 3 | BOM 2026.09.00 |
| 导航 | Navigation Compose | 2.10.2 |
| 视觉 | Haze | 2.0.1 |
| 本地数据库 | Room | 2.8.5 |
| 键值配置 | DataStore Preferences | 1.2.1 |
| 网络 | Retrofit / OkHttp / okhttp-sse | 3.0.0 / 5.5.0 |
| 模型协议 | OpenAI 兼容 | — |
| 序列化 | kotlinx.serialization | 1.11.0 |
| 端侧推理 | ONNX Runtime Android | 1.31.0 |
| 端侧模型 | bge-small-zh-v1.5 int8 | 512 维 / 23.9MB |
| 手账二维码 | ZXing core | 3.5.3 |
| 图片 | Coil | 3.4.0 |

---

## 项目结构

```text
Isle/
├── app/src/main/
│   ├── java/com/isle/companion/
│   │   ├── MainActivity.kt                  # 封面 / 账户锁 / 主界面
│   │   ├── di/AppContainer.kt               # 手写依赖容器
│   │   ├── data/
│   │   │   ├── auth/                        # 本地账户 / PBKDF2 / 恢复码
│   │   │   ├── local/                       # Room：实体 / DAO / 数据库
│   │   │   ├── prefs/                       # DataStore：配置 / 资料
│   │   │   ├── remote/                      # OpenAI 兼容客户端 / SSE
│   │   │   ├── repository/                  # 角色 / 会话 / 记忆
│   │   │   └── demo/                        # 演示数据
│   │   ├── domain/
│   │   │   ├── chat/                        # 对话路由编排
│   │   │   ├── safety/                      # 风险检测 / 输出校验
│   │   │   ├── scenario/                    # 场景库
│   │   │   ├── memory/                      # 分词 / 向量 / 抽取
│   │   │   └── prompt/                      # 提示词组装
│   │   ├── ui/
│   │   │   ├── navigation/                  # 四栏导航
│   │   │   ├── screen/splash/               # 品牌封面
│   │   │   ├── screen/auth/                 # 登录 / 锁屏
│   │   │   ├── screen/character/            # 角色
│   │   │   ├── screen/scenario/             # 场景
│   │   │   ├── screen/chat/                 # 聊天
│   │   │   ├── screen/memory/               # 记忆
│   │   │   ├── screen/settings/             # 我的 / 设置
│   │   │   └── theme/                       # 设计系统 / 玻璃
│   │   └── util/                            # 图片存储
│   ├── assets/embedding/                    # 端侧向量模型
│   └── res/                                 # 图标 / 主题 / 资源
├── app/src/test/                            # JVM 单测
├── app/src/androidTest/                     # 仪器化测试
├── docs/markdown/                           # 可编辑文档源
├── docs/word/                               # 交付 Word 文档
├── docs/screenshots/                        # 界面截图
├── share/                                   # 情绪手账二维码落地页
└── gradle/                                  # 版本目录 / Wrapper
```

---

## 测试与验证

正式 Release 安装包为 `v2.3.8`（构建提交 `602ad10`）；下表包含 v2.3.7 历史真机记录，以及 2026-12-11 主干前端优化后的最新构建与单测结果。

| 维度 | 手段 | 结果 |
| --- | --- | --- |
| 最新源码编译 | `:app:assembleDebug` | BUILD SUCCESSFUL |
| 最新 JVM 单测 | 安全路由、输出校验、密码、场景、URL、SSE、DTO | 60 项，其中 3 项联网用例跳过；57 项通过，0 项失败 |
| 仪器（历史真机） | 记忆隔离 + 端侧向量 | 2 tests，0 failures（一加 15 / Android 17） |
| 真机 | 一加 15 / Android 17 | v2.3.8 正式包已由开发者完成真机测试 |
| 公测 | 20 名同学安装使用 | v2.3.5–v2.3.6 期间，仅说明使用范围 |
| 分享落地页 | `https://isle.ynatech.xyz/` | 7 个静态文件（含 WebP 预览图）线上 SHA-256 核验一致 |
| 正式 APK | Release 构建与签名验证（`v2.3.8`） | ARM64 约 61 MiB，ARMv7 约 51 MiB |

---

## 交付文档

```text
docs/
├── markdown/      # 文档源文件（Markdown）
├── word/          # 导出的 Word 文档
├── screenshots/   # 界面截图
├── diagrams/      # 架构图与流程图
├── 封面.png
└── 心屿-新图标.png
```

| 文档 | 内容 |
| --- | --- |
| `docs/markdown/技术文档.md` · `docs/word/技术文档-心屿.docx` | 意图控制、架构、记忆、安全路由、本地账户、模型配置与可复现性 |
| `docs/markdown/用户使用说明书.md` · `docs/word/用户使用说明书.docx` | 面向用户的操作指南 |
| `docs/markdown/作品介绍.md` · `docs/word/作品介绍.docx` | 项目详情、使用方式、亮点、测试、关键技术、界面与原创性说明 |
| `docs/markdown/需求分析.md` · `docs/word/需求分析.docx` | 背景、用户场景、功能与非功能需求、验收标准与需求追踪 |
| `docs/markdown/开发与AI协同全记录.md` · `docs/word/开发与AI协同全记录.docx` | 开发过程、完整 AI 对话与 Prompt 历史 |
| `docs/markdown/测试报告.md` · `docs/word/测试报告.docx` | 自动化测试、真机回归、安全专项、缺陷记录 |

文档统一由 `scripts/build_docs_docx.py` 从 Markdown 生成 Word，包含封面、目录、页眉和页码。

---

## 隐私与安全

- 聊天、记忆条目和向量在本机保存；生成回复时发送用户消息，抽取记忆时发送本轮用户消息与助手回复；
- 模型 Key 在应用内配置，APK 构建不读取私人 Key；
- 本地账户不收集手机号、邮箱、实名信息；
- 删除账户会清除本地数据；
- 危机内容不写入长期记忆。

---

## 已知限制

- 无语音输入或 TTS；
- 无生物识别解锁；
- 无跨设备同步或云备份；
- 本地风险规则可能有误判；
- 本地账户无法做学籍或实名核验；
- 模型回复依赖所配置的外部服务。

---

## 仓库

- GitHub：<https://github.com/ynamlu/isle>
- 版本：`v2.3.8`（versionCode 21）

## v2.3.8 后续前端体验优化（主干源码与分享页）

- 对话页：输入栏独立重组隔离、SSE 36ms 增量节流与独立气泡刷新、首字思考动画、长按复制/重生成/删除、防打断滚动与「回到底部」、未配置 Key 直达「去设置」、手账生成可取消、顶栏二级操作收进「更多」菜单；
- 记忆页：修复搜索无结果隐藏搜索框的问题，补充清空搜索、单条删除撤销 Snackbar 与周统计缓存；
- 视觉与组件：液态玻璃样式缓存并在 Android 12 以下及低内存设备自动降级，修复圆角波纹越界，头像移除主线程文件检查，图片查看器支持双击缩放与限幅拖动，恢复码复制在 Android 13+ 标记敏感内容，冷启动封面等待缩短至 350ms；
- 账户与设置：表单改用本地草稿防抖（避免中文输入法跳光标）、API Key 一键粘贴/清空与实时校验、求助热线支持一键拨打 `12356`/`120`、密码框统一补显隐切换；
- 分享落地页（`isle.ynatech.xyz`）：预览图转 35 KB WebP（较原 PNG 缩小 97%）、新增微信/QQ 内置浏览器打开引导、深色模式与绝对路径分享卡片元标签。
- 注：正式签名 APK 仍保持 `v2.3.8` Release 产物（提交 `602ad10`），未重新签发。

## v2.3.8 更新

- 桌面及系统主题图标改用心形小岛；参赛文档封面与分享页同步更新为糖果色。

## v2.3.7 更新

- 恢复冷启动品牌封面：至少展示 0.9 秒后再进入登录、锁屏或首页。

## v2.3.6 更新

- App 关于页和分享页移除开发者身份信息；
- 更新静态分享页的移动端排版、使用说明和安装入口；
- 取消固定启动等待，聊天列表保持底部锚点，减少流式更新时的重复滚动；
- 更新场景选择卡和恢复码保存卡，取消聊天返回时的默认缩放；
- 文档改为 Markdown 与 Word 双格式，统一由脚本生成。
