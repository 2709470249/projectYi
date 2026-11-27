package com.yihanhui.topic.agent;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 本机 OCR 配置。通过受控进程调用 ocr/ocr_extract.py，不走云端接口。
 */
@Data
@Component
@ConfigurationProperties(prefix = "app.ocr")
public class OcrProperties {
    /** 是否启用截图识别 */
    private boolean enabled = true;
    /** Python 可执行文件，可用环境变量 APP_OCR_PYTHON 覆盖 */
    private String python = "python";
    /** 识别脚本路径，相对进程工作目录（后端从 backend 目录启动时为 ../ocr/ocr_extract.py） */
    private String script = "../ocr/ocr_extract.py";
    /** 单次识别超时（毫秒） */
    private int timeoutMs = 30000;
    /** 允许的最大文件大小（MB），与 spring.servlet.multipart 对齐 */
    private int maxFileSizeMb = 6;
}
