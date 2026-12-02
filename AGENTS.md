# AGENTS.md

> 项目交接说明。当前状态：国赛材料已整理完成。

## 项目

心屿（Isle）是原生 Android 情绪支持应用，包名 `com.isle.companion`，当前版本 `2.3.6 / versionCode 19`。

- 三种预设角色：小屿 / 阿岚 / 林深；支持自建角色；
- 八个情绪场景，五种对话模式；
- 本地匿名账户、端侧记忆、安全路由、情绪手账；
- 不提供恋人角色，不做诊断/治疗。

## 当前目录

```text
心屿isle/
├── Isle/                       # 当前仓库与会话目录
└── 心屿-v2.3.6-提交包/          # 比赛提交材料
```

## 模型与 Key

当前直连千问 MaaS，不再使用 Worker：

```properties
AI_BASE_URL=https://maas.qianwenaiapi.com/compatible-mode/v1
AI_MODEL=deepseek-v4.1-flash-1017
```

模型 Key 已从 `local.properties` 删除，构建产物不内置私人 Key。联网对话由用户在「我的 → 模型服务」配置。

`server/cloudflare-worker` 已删除。AI 记录里的代理内容已标记为历史。

## Windows

- 安装 JDK 17、Android SDK Platform 37 / Build-Tools 36、Git Bash；
- `local.properties` 的 `sdk.dir` 改成 Windows 路径；
- 构建用 `gradlew.bat :app:testDebugUnitTest` / `gradlew.bat :app:assembleDebug`；
- `scripts/*.sh` 用 Git Bash 运行；
- 生成 Word 文档时，`scripts/build_docs_docx.py` 里的 Chrome 和 WPS 路径要改成 Windows 路径；
- 提交包路径在 Windows 上需要自己复制。

## 关键文件

| 功能 | 路径 |
| --- | --- |
| 安全路由 | `app/src/main/java/com/isle/companion/domain/safety/SafetyEngine.kt` |
| 编排 | `domain/chat/ConversationOrchestrator.kt` |
| Prompt | `domain/prompt/PromptBuilder.kt` |
| 记忆 | `data/repository/MemoryRepository.kt` |
| 模型客户端 | `data/remote/OpenAiClient.kt` |
| 本地账户 | `data/auth/LocalAuthRepository.kt` |
| 演示数据 | `data/demo/DemoDataSeeder.kt` |

## 演示数据

三个角色各 6 条记忆、7 条示例对话。重置入口：

```text
设置 → 重置演示数据
```

## 验证

```bash
./scripts/verify-ai-connection.sh
./scripts/reproduce.sh --offline
```

当前结果：JVM 60 项（3 项联网用例跳过，57 项通过，0 失败），Instrumented 2 项通过 / 0 失败。

## 不要做

- 不要提交 `local.properties`；
- 不要把视频、`素材/`、APK 提交到 Git；
- 不要重新加回 Worker，除非用户明确要求；
- 不要清空用户账户/聊天数据；
- 不要删除 `docs/markdown`、`docs/word` 和 `docs/diagrams`。

## 文档

`docs/markdown/` 下 6 份文档：作品介绍、需求分析、技术文档、测试报告、用户使用说明书、开发与 AI 协同全记录。

`docs/word/` 是对应的 Word 交付件，由 `scripts/build_docs_docx.py` 从 Markdown 生成，包含封面、目录、页眉和页码。PDF 交付件已停用。
