package com.yihanhui.topic.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UserUpdateRequest {
    @Size(max = 32, message = "显示名不超过 32 字")
    private String displayName;
    private String role;
    private String status;
}
