package com.yihanhui.topic.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AgentTextRequest {
    @NotBlank(message = "请先输入描述")
    @Size(max = 1000, message = "描述不超过 1000 字")
    private String text;

    /** 文本是否来自截图 OCR。不影响长度校验，只用于补充核对说明，不会改变写库路径。 */
    private Boolean fromOcr;
}
