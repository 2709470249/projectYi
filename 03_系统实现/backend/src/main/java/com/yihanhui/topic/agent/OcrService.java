package com.yihanhui.topic.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yihanhui.topic.common.BizException;
import com.yihanhui.topic.dto.OcrResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 本机截图识别服务：把用户上传的图片交给 ocr_extract.py，
 * 再把原文按已有上限截成可送入 draftTopic 的文本。
 * 不写库、不评分、不把赞藏评当作第 7 天回流。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OcrService {
    private static final Set<String> ALLOWED_EXT = Set.of("png", "jpg", "jpeg", "webp", "bmp");

    private static final Pattern LIKES_PATTERN = Pattern.compile(
            "(?:点赞|获赞|赞)\\s*[:：]?\\s*(未展示|暂无|--|—|－|[-–—]{2}|\\d+)");
    private static final Pattern FAV_PATTERN = Pattern.compile(
            "(?:收藏|收藏数|藏)\\s*[:：]?\\s*(未展示|暂无|--|—|－|[-–—]{2}|\\d+)");
    private static final Pattern CMT_PATTERN = Pattern.compile(
            "(?:评论|评论数|评)\\s*[:：]?\\s*(未展示|暂无|--|—|－|[-–—]{2}|\\d+)");

    private final OcrProperties properties;
    private final AgentProperties agentProperties;
    private final ObjectMapper objectMapper;

    public OcrResultVO recognize(MultipartFile file) {
        if (!properties.isEnabled()) {
            throw BizException.badRequest("截图识别未启用");
        }
        validate(file);

        Path tempFile = null;
        long start = System.currentTimeMillis();
        try {
            String ext = extensionOf(file.getOriginalFilename());
            tempFile = Files.createTempFile("topic-ocr-", "." + ext);
            file.transferTo(tempFile.toFile());
            JsonNode payload = runScript(tempFile);
            if (!payload.path("ok").asBoolean(false)) {
                String error = textOr(payload, "error", "截图识别失败");
                throw BizException.badRequest(error);
            }
            String text = payload.path("text").asText("");
            if (text == null) {
                text = "";
            }
            int maxChars = agentProperties.getMaxInputChars();
            boolean truncated = text.length() > maxChars;
            String usedText = truncated ? text.substring(0, maxChars) : text;
            String truncationNote = null;
            List<String> notes = new ArrayList<>();
            if (text.isBlank()) {
                notes.add("没有识别出文字。请换一张更清晰的截图，或改用左侧文本框粘贴原文。");
            } else if (truncated) {
                truncationNote = "识别出的文字共 " + text.length() + " 字，已超出本地模型单次上限 "
                        + maxChars + " 字。系统只把前 " + maxChars
                        + " 字交给模型生成草稿，后面的文字没有参与解析；完整原文仍显示在上方供你核对。"
                        + "如需解析后半段，请从完整原文中自行摘取后再点「解析为草稿」。";
                notes.add(truncationNote);
            }

            Integer likes = readCount(text, LIKES_PATTERN);
            Integer favorites = readCount(text, FAV_PATTERN);
            Integer comments = readCount(text, CMT_PATTERN);
            String engagementNote = null;
            if (likes != null || favorites != null || comments != null) {
                engagementNote = "截图中读到的点赞、收藏、评论只是候选数字，仅供核对，不会写入回流，也不能当作发布后第 7 天的互动量。";
                notes.add(engagementNote);
            } else if (!text.isBlank()) {
                engagementNote = "截图上的点赞、收藏、评论即使能看见，也不会自动写入回流，不能当作发布后第 7 天的互动量。";
            }

            return OcrResultVO.builder()
                    .text(text)
                    .usedText(usedText)
                    .truncated(truncated)
                    .charCount(text.length())
                    .usedCharCount(usedText.length())
                    .maxInputChars(maxChars)
                    .truncationNote(truncationNote)
                    .notes(notes)
                    .likesCandidate(likes)
                    .favoritesCandidate(favorites)
                    .commentsCandidate(comments)
                    .engagementNote(engagementNote)
                    .engine(textOr(payload, "engine", "rapidocr_onnxruntime"))
                    .tookMs(System.currentTimeMillis() - start)
                    .build();
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.warn("截图识别失败: {}", e.getMessage());
            throw BizException.badRequest(userFacingError(e));
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (Exception e) {
                    log.debug("清理临时截图失败: {}", e.getMessage());
                }
            }
        }
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw BizException.badRequest("请先选择要识别的截图");
        }
        long maxBytes = (long) properties.getMaxFileSizeMb() * 1024 * 1024;
        if (file.getSize() > maxBytes) {
            throw BizException.badRequest("截图不能超过 " + properties.getMaxFileSizeMb() + " MB");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = extensionOf(name);
        if (!ALLOWED_EXT.contains(ext)) {
            throw BizException.badRequest("只接受 PNG、JPG、JPEG、WEBP、BMP 截图");
        }
        try {
            if (!magicOk(file.getBytes(), ext)) {
                throw BizException.badRequest("文件内容不是可识别的图片，请换一张截图");
            }
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw BizException.badRequest("无法读取上传的截图");
        }
    }

    private JsonNode runScript(Path image) throws Exception {
        Path script = resolveScript();
        if (!Files.isRegularFile(script)) {
            throw BizException.badRequest("找不到识别脚本：" + script
                    + "。请确认副本里的 ocr/ocr_extract.py 还在，并从 03_系统实现 目录启动后端。");
        }
        ProcessBuilder builder = new ProcessBuilder(
                properties.getPython(),
                script.toAbsolutePath().toString(),
                image.toAbsolutePath().toString());
        builder.directory(script.getParent() == null ? null : script.getParent().toFile());
        builder.redirectErrorStream(true);
        builder.environment().put("PYTHONIOENCODING", "utf-8");
        builder.environment().put("PYTHONUTF8", "1");

        Process process = builder.start();
        CompletableFuture<String> outputFuture = CompletableFuture.supplyAsync(() -> {
            try (var out = process.getInputStream()) {
                return new String(out.readAllBytes(), StandardCharsets.UTF_8);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        boolean finished = process.waitFor(properties.getTimeoutMs(), TimeUnit.MILLISECONDS);
        if (!finished) {
            process.destroyForcibly();
            throw BizException.badRequest("截图识别超时，请换一张更小的图片后重试");
        }
        String combined = outputFuture.get(2, TimeUnit.SECONDS);
        int exit = process.exitValue();
        String stderr = combined;
        String jsonLine = lastJsonLine(combined);
        if (jsonLine.isBlank()) {
            log.warn("OCR 脚本无 JSON 输出, exit={}, output={}", exit, combined);
            throw BizException.badRequest(scriptMissingHint(stderr, "识别脚本没有返回结果，请确认本机 Python 已安装 rapidocr_onnxruntime"));
        }
        JsonNode payload;
        try {
            payload = objectMapper.readTree(jsonLine);
        } catch (Exception e) {
            log.warn("OCR 脚本输出无法解析: {}", jsonLine);
            throw BizException.badRequest("识别脚本输出无法解析");
        }
        if (exit != 0 && !payload.path("ok").asBoolean(false)) {
            return payload;
        }
        if (exit != 0) {
            throw BizException.badRequest(scriptMissingHint(stderr, textOr(payload, "error", "截图识别失败")));
        }
        return payload;
    }

    private Path resolveScript() {
        Path configured = Path.of(properties.getScript());
        if (configured.isAbsolute()) {
            return configured.normalize();
        }
        Path fromWorkDir = Path.of(System.getProperty("user.dir"), properties.getScript()).normalize();
        if (Files.isRegularFile(fromWorkDir)) {
            return fromWorkDir;
        }
        Path fromParent = Path.of(System.getProperty("user.dir"), "..", "ocr", "ocr_extract.py").normalize();
        if (Files.isRegularFile(fromParent)) {
            return fromParent;
        }
        return fromWorkDir;
    }

    private static String lastJsonLine(String stdout) {
        if (stdout == null) {
            return "";
        }
        String[] lines = stdout.strip().split("\\R");
        for (int i = lines.length - 1; i >= 0; i--) {
            String line = lines[i].strip();
            if (line.startsWith("{") && line.endsWith("}")) {
                return line;
            }
        }
        return stdout.strip();
    }

    private static String scriptMissingHint(String stderr, String fallback) {
        if (stderr != null) {
            String lower = stderr.toLowerCase(Locale.ROOT);
            if (lower.contains("rapidocr") || lower.contains("modulenotfounderror")) {
                return "未能调用本机 rapidocr_onnxruntime。请确认当前 Python 已安装该包，并在启动脚本里设置 APP_OCR_PYTHON。";
            }
            if (lower.contains("can't open file") || lower.contains("no such file")) {
                return "找不到识别脚本，请确认 ocr/ocr_extract.py 在副本目录中。";
            }
        }
        return fallback;
    }

    private static String userFacingError(Exception e) {
        String message = e.getMessage() == null ? "" : e.getMessage();
        if (message.contains("Cannot run program") || message.toLowerCase(Locale.ROOT).contains("error=2")) {
            return "找不到 Python 可执行文件。请在启动副本时设置 APP_OCR_PYTHON，指向已安装 rapidocr_onnxruntime 的解释器。";
        }
        return "截图识别失败：" + (message.isBlank() ? e.getClass().getSimpleName() : message);
    }

    /**
     * 只接受明确的非负整数；「未展示」等占位一律视为没有读到，绝不改写成 0。
     */
    static Integer readCount(String text, Pattern pattern) {
        if (text == null || text.isBlank()) {
            return null;
        }
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            String raw = matcher.group(1);
            if (raw == null) {
                continue;
            }
            String value = raw.strip();
            if (value.isEmpty() || value.contains("未展示") || value.contains("暂无")
                    || value.startsWith("-") || value.startsWith("—") || value.startsWith("－")
                    || value.startsWith("–")) {
                continue;
            }
            if (value.chars().allMatch(Character::isDigit)) {
                try {
                    return Integer.parseInt(value);
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    private static String extensionOf(String name) {
        if (name == null) {
            return "";
        }
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) {
            return "";
        }
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static boolean magicOk(byte[] data, String ext) {
        if (data == null || data.length < 12) {
            return false;
        }
        return switch (ext) {
            case "png" -> data[0] == (byte) 0x89 && data[1] == 0x50 && data[2] == 0x4E && data[3] == 0x47;
            case "jpg", "jpeg" -> data[0] == (byte) 0xFF && data[1] == (byte) 0xD8;
            case "bmp" -> data[0] == 0x42 && data[1] == 0x4D;
            case "webp" -> data[0] == 'R' && data[1] == 'I' && data[2] == 'F' && data[3] == 'F'
                    && data[8] == 'W' && data[9] == 'E' && data[10] == 'B' && data[11] == 'P';
            default -> false;
        };
    }

    private static String textOr(JsonNode node, String field, String fallback) {
        String value = node.path(field).asText("");
        return value == null || value.isBlank() ? fallback : value;
    }
}
