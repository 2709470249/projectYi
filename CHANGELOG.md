# 版本日志

本文件记录选题库工作副本（[projectYi](https://github.com/2709470249/projectYi)）的可见改动，按时间倒序。不记录密钥、本机路径、对照表内容或数据库。

## 2026-11-27（上海时间）— 平台登录确认页与试录流程说明

在选题库工作副本中新增「平台登录确认」页（`/platform-login`），供当前登录的商家用户确认是否已在小红书、抖音的官方页面或官方 App 中完成扫码登录。页面只打开官方公开首页，不嵌入官方页，不自制登录二维码，不调用非公开接口，也不保存平台账号名、密码、令牌或 cookie；仅在浏览器 localStorage 中按本系统用户记录确认状态与确认时间。「已确认」不表示系统已检测到平台会话。视频号目前没有可靠的官方网页扫码登录入口，页面如实说明需在微信内打开公开页，不提供虚假的「打开官方登录页」按钮。智能助手页增加入口提示；自动试录说明改为：试录前先完成该确认，取页应用真实浏览器会话打开当时可见页，而不是只做无 cookie 的 HTTP GET；官方仍拦截则停下并记录，不绕过。本改动是副本上的探索性完善，并不意味着已经能够绕过平台拦截或一定能取到可见正文。

涉及文件：

- `03_系统实现/frontend/src/views/PlatformLoginView.vue`（新增）
- `03_系统实现/frontend/src/router/index.js`
- `03_系统实现/frontend/src/layouts/AppLayout.vue`
- `03_系统实现/frontend/src/views/AssistantView.vue`
- `tools/auto-trial/README.md`

## 2026-11-27（上海时间）— 自动试录工作流与 5 篇待审核样本

在工作副本中增加可重复运行的自动试录工作流：输入公开笔记 URL、已保存截图或可见文本，先用普通 HTTP 取当时页面可见文案（有截图则调用现有 RapidOCR），再交给本机 Ollama `qwen3:4b`（上下文保持 4096）按试用第二版字段出草稿，写入登记表工作副本，状态为「待审核」「自动草稿」。工作流不调用非公开接口，不伪造签名或设备参数，不使用他人 cookie，不绕过登录墙或反爬；官方页面打不开就记录状态并改用已有的公开搜索结果可见文案，不编造字段，看不见的日期或互动数填「未见」或「未展示」。

本轮实际试录 5 篇真实公开笔记（小红书 2 篇：XHS-001、XHS-002；抖音 3 篇：DY-001 至 DY-003），同一账号至多 1 条，填写人易汉辉，采集日 2026-11-27，样本窗口 2025-08-01 至 2026-11-27。官方页面均未取到可见正文（小红书返回 error_code=300031「当前笔记暂时无法浏览」，抖音返回无正文脚本壳），未做绕过；可见标题与文案来自公开搜索结果。视频号未找到可打开的公开帖子页，该分表仅写下样本窗口、未编号。粉丝量均「未见」，点赞/收藏/评论均「未展示」。登记表不含账号名或链接；对照表留在仓库外并已加入 .gitignore。另附一份可交给后续整理为 skill 的草稿，尚未写入用户 skills。

涉及文件：

- `tools/auto-trial/run_trial.py`（新增）
- `tools/auto-trial/lib/`（新增：取页、OCR、抽取、对齐备忘、写表）
- `tools/auto-trial/README.md`、`tools/auto-trial/SKILL_DRAFT.md`、`tools/auto-trial/inputs/example_item.json`（新增）
- `样本登记/公开笔记试录登记表_待审核_5篇.xlsx`（新增，待审核工作副本）
- `样本登记/README.md`（新增）
- `.gitignore`（忽略对照表、运行日志、原始摘录和含链接的输入）

## 2026-11-27（上海时间）— 字段对齐与确认入库

在副本上补了服务端草稿后处理：只把明确别名映射到词表（例如「痛点开场」→「痛点」、「服装配饰」→「服饰」）；模型输出若与原文对不上或词表中没有对应项，则留空待确认，不再误写成其他词表项（例如把「通勤穿搭」写成「场景种草」）。智能助手里对空字段提示「已留空，请在登记页确认」。配置增加可选的本机覆盖文件导入，盒上路径写在已忽略的 `application-local.yml`，不进入仓库。新增 `DictFieldAligner` 单测 8 项。

本轮未改正式系统，也未把开题演示数据写入试录。自动试录工作流与 5 篇待审核样本见同日上一条。

涉及文件：

- `03_系统实现/backend/src/main/java/com/yihanhui/topic/agent/DictFieldAligner.java`（新增）
- `03_系统实现/backend/src/main/java/com/yihanhui/topic/agent/AgentService.java`
- `03_系统实现/backend/src/main/java/com/yihanhui/topic/agent/AgentPrompts.java`
- `03_系统实现/backend/src/test/java/com/yihanhui/topic/agent/DictFieldAlignerTest.java`（新增）
- `03_系统实现/backend/src/main/resources/application.yml`
- `03_系统实现/frontend/src/views/AssistantView.vue`

## 2026-11-27（上海时间）— 修正 README 课题名称

将 README 中的「电商内容选题推荐系统」更正为《电商营销内容选题管理系统的设计与实现》。对应提交 `e2043ab`。

## 2026-11-27（上海时间）— 工作副本首次入库

将选题库工作副本源码推入本仓库（不含数据库、密钥和依赖）。对应提交 `ae4af39`。初始提交为 `d64a194`。
