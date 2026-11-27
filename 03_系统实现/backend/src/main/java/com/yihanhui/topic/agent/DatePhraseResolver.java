package com.yihanhui.topic.agent;

import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 把"下周三""11月25日""三天后"这类中文时间说法换算成具体日期。
 * 大模型算日期并不可靠（实测把"下周三"算成 11-23），所以日期一律交给确定性规则。
 */
@Component
public class DatePhraseResolver {
    private static final Pattern ISO = Pattern.compile("(20\\d{2})[-/年](\\d{1,2})[-/月](\\d{1,2})[日号]?");
    private static final Pattern MONTH_DAY = Pattern.compile("(\\d{1,2})月(\\d{1,2})[日号]?");
    private static final Pattern DAYS_LATER = Pattern.compile("(\\d{1,2})\\s*天后");
    private static final Pattern WEEK = Pattern.compile("(下下|下|本|这)?(?:周|星期|礼拜)([一二三四五六日天1-7])");

    public LocalDate resolve(String phrase, LocalDate today) {
        if (phrase == null || phrase.isBlank()) {
            return null;
        }
        String text = phrase.replace(" ", "").replace("　", "");

        Matcher iso = ISO.matcher(text);
        if (iso.find()) {
            return safeDate(Integer.parseInt(iso.group(1)), Integer.parseInt(iso.group(2)),
                    Integer.parseInt(iso.group(3)));
        }
        Matcher monthDay = MONTH_DAY.matcher(text);
        if (monthDay.find()) {
            return safeDate(today.getYear(), Integer.parseInt(monthDay.group(1)),
                    Integer.parseInt(monthDay.group(2)));
        }
        Matcher daysLater = DAYS_LATER.matcher(text);
        if (daysLater.find()) {
            return today.plusDays(Integer.parseInt(daysLater.group(1)));
        }
        if (text.contains("大后天")) {
            return today.plusDays(3);
        }
        if (text.contains("后天")) {
            return today.plusDays(2);
        }
        if (text.contains("明天") || text.contains("明日")) {
            return today.plusDays(1);
        }
        if (text.contains("今天") || text.contains("今日")) {
            return today;
        }
        Matcher week = WEEK.matcher(text);
        if (week.find()) {
            int weekday = weekdayOf(week.group(2));
            if (weekday > 0) {
                LocalDate monday = today.minusDays(today.getDayOfWeek().getValue() - 1L);
                int offset = switch (week.group(1) == null ? "" : week.group(1)) {
                    case "下下" -> 14;
                    case "下" -> 7;
                    default -> 0;
                };
                return monday.plusDays(offset + weekday - 1L);
            }
        }
        return null;
    }

    private int weekdayOf(String token) {
        return switch (token) {
            case "一", "1" -> 1;
            case "二", "2" -> 2;
            case "三", "3" -> 3;
            case "四", "4" -> 4;
            case "五", "5" -> 5;
            case "六", "6" -> 6;
            case "日", "天", "7" -> 7;
            default -> -1;
        };
    }

    private LocalDate safeDate(int year, int month, int day) {
        try {
            return LocalDate.of(year, month, day);
        } catch (Exception e) {
            return null;
        }
    }

    /** 供规则解析直接使用：从整段文字里找时间说法 */
    public LocalDate resolveFromText(String text, LocalDate today) {
        if (text == null) {
            return null;
        }
        Matcher iso = ISO.matcher(text);
        if (iso.find()) {
            return safeDate(Integer.parseInt(iso.group(1)), Integer.parseInt(iso.group(2)),
                    Integer.parseInt(iso.group(3)));
        }
        Matcher monthDay = MONTH_DAY.matcher(text);
        if (monthDay.find()) {
            return safeDate(today.getYear(), Integer.parseInt(monthDay.group(1)),
                    Integer.parseInt(monthDay.group(2)));
        }
        Matcher week = WEEK.matcher(text);
        if (week.find()) {
            int weekday = weekdayOf(week.group(2));
            if (weekday > 0) {
                LocalDate monday = today.minusDays(today.getDayOfWeek().getValue() - 1L);
                int offset = switch (week.group(1) == null ? "" : week.group(1)) {
                    case "下下" -> 14;
                    case "下" -> 7;
                    default -> 0;
                };
                return monday.plusDays(offset + weekday - 1L);
            }
        }
        return resolve(text, today);
    }

    static DayOfWeek dayOf(LocalDate date) {
        return date == null ? null : date.getDayOfWeek();
    }
}
