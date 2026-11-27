package com.yihanhui.topic.service;

import com.yihanhui.topic.common.BizException;
import com.yihanhui.topic.common.ErrorCode;
import com.yihanhui.topic.dto.ChangePasswordRequest;
import com.yihanhui.topic.dto.LoginRequest;
import com.yihanhui.topic.dto.LoginResponse;
import com.yihanhui.topic.dto.UserVO;
import com.yihanhui.topic.entity.SysUser;
import com.yihanhui.topic.mapper.SysUserMapper;
import com.yihanhui.topic.security.JwtService;
import com.yihanhui.topic.security.SecurityUtils;
import com.yihanhui.topic.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginAttemptService loginAttemptService;
    private final OperationLogService operationLogService;

    @Transactional
    public LoginResponse login(LoginRequest request) {
        String username = request.getUsername().trim();
        if (loginAttemptService.isLocked(username)) {
            throw new BizException(ErrorCode.TOO_MANY, "连续失败次数过多，请 10 分钟后再试");
        }
        SysUser user = userMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getUsername, username));
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            loginAttemptService.onFailure(username);
            throw new BizException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        if (!"ENABLED".equals(user.getStatus())) {
            throw new BizException(ErrorCode.FORBIDDEN, "账号已停用，请联系管理员");
        }
        loginAttemptService.onSuccess(username);
        user.setLastLoginAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        operationLogService.log(user.getId(), user.getUsername(), "LOGIN", "USER",
                String.valueOf(user.getId()), "登录成功");
        return LoginResponse.builder()
                .token(jwtService.generate(user))
                .expiresIn(jwtService.getExpireSeconds())
                .user(UserVO.builder()
                        .id(user.getId())
                        .username(user.getUsername())
                        .displayName(user.getDisplayName())
                        .role(user.getRole())
                        .status(user.getStatus())
                        .lastLoginAt(user.getLastLoginAt())
                        .createdAt(user.getCreatedAt())
                        .build())
                .build();
    }

    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        UserPrincipal principal = SecurityUtils.currentUser();
        SysUser user = userMapper.selectById(principal.id());
        if (user == null || !passwordEncoder.matches(request.getOldPassword(), user.getPasswordHash())) {
            throw BizException.badRequest("旧密码不正确");
        }
        if (request.getOldPassword().equals(request.getNewPassword())) {
            throw BizException.badRequest("新密码不能与旧密码相同");
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setUpdatedAt(LocalDateTime.now());
        userMapper.updateById(user);
        operationLogService.log("PASSWORD_CHANGE", "USER", String.valueOf(user.getId()), "修改密码");
    }

    public UserVO currentUser() {
        UserPrincipal principal = SecurityUtils.currentUser();
        SysUser user = userMapper.selectById(principal.id());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "账号不存在");
        }
        return UserVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .displayName(user.getDisplayName())
                .role(user.getRole())
                .status(user.getStatus())
                .lastLoginAt(user.getLastLoginAt())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
