package com.yihanhui.topic.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yihanhui.topic.common.PageResult;
import com.yihanhui.topic.entity.OperationLog;
import com.yihanhui.topic.mapper.OperationLogMapper;
import com.yihanhui.topic.security.SecurityUtils;
import com.yihanhui.topic.security.UserPrincipal;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class OperationLogService {
    private final OperationLogMapper mapper;

    public void log(String action, String targetType, String targetId, String summary) {
        try {
            UserPrincipal principal = SecurityUtils.currentUser();
            log(principal.id(), principal.username(), action, targetType, targetId, summary);
        } catch (Exception ignored) {
            log(null, "system", action, targetType, targetId, summary);
        }
    }

    /** 登录等尚未建立安全上下文的场景，显式指定操作人 */
    public void log(Long userId, String username, String action, String targetType, String targetId, String summary) {
        OperationLog log = new OperationLog();
        log.setUserId(userId);
        log.setUsername(username);
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setSummary(summary);
        log.setIp(clientIp());
        log.setCreatedAt(LocalDateTime.now());
        mapper.insert(log);
    }

    public PageResult<OperationLog> page(String keyword, String action, int page, int size) {
        LambdaQueryWrapper<OperationLog> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            wrapper.and(w -> w.like(OperationLog::getUsername, keyword)
                    .or().like(OperationLog::getSummary, keyword)
                    .or().like(OperationLog::getTargetId, keyword));
        }
        if (action != null && !action.isBlank()) {
            wrapper.eq(OperationLog::getAction, action);
        }
        wrapper.orderByDesc(OperationLog::getId);
        Page<OperationLog> result = mapper.selectPage(new Page<>(page, size), wrapper);
        return new PageResult<>(result.getCurrent(), result.getSize(), result.getTotal(), result.getRecords());
    }

    private String clientIp() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return null;
        }
        HttpServletRequest request = attrs.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
