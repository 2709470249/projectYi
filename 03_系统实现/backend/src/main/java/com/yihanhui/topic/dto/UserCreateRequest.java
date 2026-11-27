package com.yihanhui.topic.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UserCreateRequest {
    @NotBlank(message = "请填写登录名")
    @Pattern(regexp = "^[a-zA-Z0-9_]{3,32}$", message = "登录名需为 3–32 位字母、数字或下划线")
    private String username;

    @NotBlank(message = "请填写显示名")
    @Size(max = 32, message = "显示名不超过 32 字")
    private String displayName;

    @Size(min = 6, max = 32, message = "密码长度为 6–32 位")
    private String password;

    private String role = "MERCHANT";
}
