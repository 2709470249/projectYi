# 版本日志

本文件记录选题库工作副本（[projectYi](https://github.com/2709470249/projectYi)）的可见改动，按时间倒序。不记录密钥、本机路径、对照表内容或数据库。

## 2026-11-27（上海时间）— 字段对齐与确认入库

在副本上补了服务端草稿后处理：只把明确别名映射到词表（例如「痛点开场」→「痛点」、「服装配饰」→「服饰」）；模型输出若与原文对不上或词表中没有对应项，则留空待确认，不再误写成其他词表项（例如把「通勤穿搭」写成「场景种草」）。智能助手里对空字段提示「已留空，请在登记页确认」。配置增加可选的本机覆盖文件导入，盒上路径写在已忽略的 `application-local.yml`，不进入仓库。新增 `DictFieldAligner` 单测 8 项。

本轮未改正式系统，也未把开题演示数据写入试录。自动试录工作流与 5 篇待审核样本仍在进行，完成后另记一条。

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
