# Skill 草稿：公开笔记自动试录（供本地模型使用）

> 这是一份可交给后续整理为 skill 的草稿，尚未写入用户 skills 目录。

## 适用场景

用户要为选题库试录公开笔记（小红书、抖音、视频号），希望把「已拿到的公开材料」自动抽成试用第二版字段草稿，再人工审核后登记。材料可以是公开 URL、已保存截图或可见文本。

## 必须遵守

- 只使用正常 HTTP、公开页面和公开搜索结果中当时可见的信息。
- 禁止：非公开/内部接口、伪造签名或设备参数、盗用或拼接他人 cookie、专门绕过登录墙或反爬。验证码解不了就停下并记录。
- 禁止登录他人账号。
- 不要编造帖子或字段。看不见的日期或互动数留空或填「未见」「未展示」，不要填 0，不要按第 7 天回流改写。
- 登记表只写编号和内部代号，不要写账号名或主页/笔记链接；后者只写入单独对照表，对照表不入库、不提交。
- 不要修改正式系统、已提交开题或答辩冻结材料。

## 推荐步骤

1. 准备空登记表和对照表的工作副本（不要覆盖空表原件）。
2. 把 URL、截图路径或可见文案写入输入 JSON（格式见本目录 README 与 `inputs/example_item.json`）。
3. 加载 Ollama 环境后运行：

```bash
source /home/box/models/ollama-env.sh
python3 tools/auto-trial/run_trial.py \
  --input <输入JSON> \
  --register <登记表工作副本.xlsx> \
  --correspondence <对照表工作副本.xlsx>
```

4. 工作流会：对 URL 做一次普通 GET；若有截图则调用现有 OCR；将可见文案交给 `qwen3:4b`（`num_ctx=4096`）抽取；按平台编号写入待审核行。
5. 若官方页面被拦截，把 HTTP 状态和现象写入日志，使用已有可见摘录继续；没有可见文案则不要用假数据凑条。
6. 将登记表交给用户审核。对照表仅限核对，不要提交到 Git 或论文附件。

## 主要代码

- 入口：`tools/auto-trial/run_trial.py`
- 取页：`lib/fetch_public.py`
- OCR：`lib/ocr_input.py`（调用 `03_系统实现/ocr/ocr_extract.py`）
- 抽取：`lib/extract_fields.py`
- 对齐备忘：`lib/align_fields.py`
- 写表：`lib/write_workbook.py`

## 完成后

更新 `CHANGELOG.md`：日期（Asia/Shanghai）、做了什么、为什么、对应文件。运行日志、原始摘录和对照表不要提交。
