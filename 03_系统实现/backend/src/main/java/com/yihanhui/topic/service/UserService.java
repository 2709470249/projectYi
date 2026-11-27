package com.yihanhui.topic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yihanhui.topic.common.BizException;
import com.yihanhui.topic.common.PageResult;
import com.yihanhui.topic.dto.UserCreateRequest;
import com.yihanhui.topic.dto.UserUpdateRequest;
import com.yihanhui.topic.dto.UserVO;
import com.yihanhui.topic.entity.SysUser;
import com.yihanhui.topic.mapper.SysUserMapper;
import com.yihanhui.topic.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class UserService {
    private final SysUserMapper mapper;
    private final PasswordEncoder passwordEncoder;
    private final OperationLogService operationLogService;

    public SysUser findByUsername(String username) {
        return mapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, username));
    }

    public SysUser findById(Long id) {
        return mapper.selectById(id);
    }

    public PageResult<UserVO> page(String keyword, int page, int size) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(SysUser::getUsername, keyword)
                    .or().like(SysUser::getDisplayName, keyword));
        }
        wrapper.orderByAsc(SysUser::getId);
        Page<SysUser> result = mapper.selectPage(new Page<>(page, size), wrapper);
        return new PageResult<>(result.getCurrent(), result.getSize(), result.getTotal(),
                result.getRecords().stream().map(this::toVO).toList());
    }

    @Transactional
    public UserVO create(UserCreateRequest request) {
        if (findByUsername(request.getUsername()) != null) {
            throw BizException.conflict("登录名已存在");
        }
        String rawPassword = request.getPassword();
        if (rawPassword == null || rawPassword.isBlank()) {
            rawPassword = "Topic@2026";
        }
        SysUser user = new SysUser();
        user.setUsername(request.getUsername());
        user.setDisplayName(request.getDisplayName());
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole("ADMIN".equals(request.getRole()) ? "ADMIN" : "MERCHANT");
        user.setStatus("ENABLED");
        user.setCreatedAt(LocalDateTime.now());
        user.setUpdatedAt(LocalDateTime.now());
        mapper.insert(user);
        operationLogService.log("USER_CREATE", "USER", String.valueOf(user.getId()),
                "新建账号 " + user.getUsername());
        return toVO(user);
    }

    @Transactional
    public UserVO update(Long id, UserUpdateRequest request) {
        SysUser user = mapper.selectById(id);
        if (user == null) {
            throw BizException.notFound("账号不存在");
        }
        if (id.equals(SecurityUtils.currentUserId()) && "DISABLED".equals(request.getStatus())) {
            throw BizException.badRequest("不能停用当前登录账号");
        }
        if (request.getDisplayName() != null && !request.getDisplayName().isBlank()) {
            user.setDisplayName(request.getDisplayName());
        }
        if (request.getRole() != null && ("ADMIN".equals(request.getRole()) || "MERCHANT".equals(request.getRole()))) {
            user.setRole(request.getRole());
        }
        if (request.getStatus() != null && ("ENABLED".equals(request.getStatus()) || "DISABLED".equals(request.getStatus()))) {
            user.setStatus(request.getStatus());
        }
        user.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(user);
        operationLogService.log("USER_UPDATE", "USER", String.valueOf(id),
                "更新账号 " + user.getUsername());
        return toVO(user);
    }

    @Transactional
    public void resetPassword(Long id, String newPassword) {
        SysUser user = mapper.selectById(id);
        if (user == null) {
            throw BizException.notFound("账号不存在");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(user);
        operationLogService.log("USER_RESET_PASSWORD", "USER", String.valueOf(id),
                "重置账号 " + user.getUsername() + " 的密码");
    }

    public UserVO toVO(SysUser user) {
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
