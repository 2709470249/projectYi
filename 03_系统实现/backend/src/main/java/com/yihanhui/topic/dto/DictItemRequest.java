package com.yihanhui.topic.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DictItemRequest {
    @NotBlank(message = "请选择字典类型")
    private String dictType;

    @NotBlank(message = "请填写编码")
    @Pattern(regexp = "^[A-Z0-9_]{1,32}$", message = "编码使用大写字母、数字或下划线")
    private String itemCode;

    @NotBlank(message = "请填写展示标签")
    @Size(max = 64, message = "展示标签不超过 64 字")
    private String itemLabel;

    private Integer sortNo = 0;
    @Size(max = 64, message = "附加信息不超过 64 字")
    private String extraValue;
    private Integer enabled = 1;
    @Size(max = 200, message = "备注不超过 200 字")
    private String remark;
}
