# 公开笔记自动试录工作流

把已经拿到的公开笔记材料（公开页面 URL、已保存截图、或可见文本）交给本地 OCR 和 Ollama `qwen3:4b`，按试用第二版字段写出试录草稿，供人工审核。

本工作流只使用正常 HTTP 和当时可见的信息。不调用非公开接口，不伪造签名或设备参数，不使用他人 cookie，不绕过登录墙、验证码或反爬拦截。官方页面打不开时，如实记录失败原因；若已有公开搜索结果或本地截图/摘录中的可见文案，可继续出草稿。看不见的日期或互动数填「未见」或「未展示」，不要填 0，也不要估计。

## 入口

在仓库根目录或本目录执行（先加载本机 Ollama 环境）：

```bash
source /home/box/models/ollama-env.sh
python3 tools/auto-trial/run_trial.py \
  --input tools/auto-trial/inputs/example_item.json \
  --register 样本登记/公开笔记试录登记表_待审核_5篇.xlsx \
  --correspondence /workspace/样本登记/公开笔记试录对照表_待审核_5篇.xlsx
```

登记表必须是空表的工作副本，不要覆盖 `公开笔记试录登记表_空表.xlsx` 原件。对照表含账号名和链接，属于不入库、不提交材料，不要提交到 Git。

可选参数：

- `--skip-fetch`：不再请求 URL，只使用输入里的可见文本或截图
- `--out`：草稿 JSON 输出路径（默认写在本目录 `out/drafts.json`，该目录不提交）

## 输入格式

JSON 文件需包含 `header` 与 `items`。`header` 填写样本窗口、采集日和填写人；每条 `item` 可提供：

- `platform`：小红书 / 抖音 / 视频号
- `url`：公开笔记链接（可选；会先做一次普通 GET）
- `screenshot`：本地截图路径（可选；调用现有 RapidOCR）
- `visible_text`：已保存的可见文案或公开搜索结果摘录
- `visible_title`、`publish_date_text`：仅当这些信息已经在可见材料中出现时填写
- `account_label`：仅用于对照表，不要写入登记表

示例见 `inputs/example_item.json`。含真实链接或账号名的输入文件不要提交。

## 输出

- 登记表：编号、采集日期、平台、可见字段和模型草稿；账号名与链接不得出现在表正文。状态与备注标明「待审核」「自动草稿」。
- 对照表：记录编号、内部代号、账号标识和链接，仅供核对。
- `raw/`、`logs/`、`out/`：原始摘录与运行日志，默认不提交。

编号规则：小红书 `XHS-001` 起，抖音 `DY-001` 起，视频号 `WH-001` 起，按平台分表、不要跳号。同一账号最多 2 条。

## 环境

- Ollama：`127.0.0.1:11434`，模型 `qwen3:4b`，上下文保持 4096
- OCR：`/home/box/venvs/topic-ocr/bin/python` 与 `03_系统实现/ocr/ocr_extract.py`
- 词表对齐：明确别名可对齐（如「痛点开场」→「痛点」）；词表外用词留空备忘，不把「通勤穿搭」改写成「场景种草」。试录表允许据实保留看到的用词。
