package com.yihanhui.topic.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 截图 OCR 结果。只返回识别文本与核对提示，不写库。
 * usedText 才是可以交给 draftTopic 的文本；若发生截断，界面必须展示 truncationNote。
 */
@Data
@Builder
public class OcrResultVO {
    /** 完整识别原文 */
    private String text;
    /** 将交给模型的文本（可能被截到上限） */
    private String usedText;
    private boolean truncated;
    private int charCount;
    private int usedCharCount;
    private int maxInputChars;
    /** 发生截断时的说明，未截断为 null */
    private String truncationNote;
    private List<String> notes;
    /** 从原文里试着读出的互动数字，仅供核对；读不到则为 null，不会写成 0 */
    private Integer likesCandidate;
    private Integer favoritesCandidate;
    private Integer commentsCandidate;
    /** 互动数字的使用边界说明 */
    private String engagementNote;
    private String engine;
    private long tookMs;
}
