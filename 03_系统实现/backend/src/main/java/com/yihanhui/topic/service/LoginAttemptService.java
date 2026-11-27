package com.yihanhui.topic.service;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoginAttemptService {
    private static final int MAX_FAILURES = 5;
    private static final long LOCK_MINUTES = 10;

    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    public boolean isLocked(String username) {
        Attempt attempt = attempts.get(username);
        if (attempt == null || attempt.lockUntil == null) {
            return false;
        }
        if (attempt.lockUntil.isAfter(LocalDateTime.now())) {
            return true;
        }
        attempts.remove(username);
        return false;
    }

    public void onFailure(String username) {
        Attempt attempt = attempts.computeIfAbsent(username, k -> new Attempt());
        attempt.failures++;
        if (attempt.failures >= MAX_FAILURES) {
            attempt.lockUntil = LocalDateTime.now().plusMinutes(LOCK_MINUTES);
            attempt.failures = 0;
        }
    }

    public void onSuccess(String username) {
        attempts.remove(username);
    }

    private static class Attempt {
        int failures;
        LocalDateTime lockUntil;
    }
}
