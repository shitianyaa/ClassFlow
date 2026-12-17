package io.github.shitianyaa.classflow;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// 解析教务系统 xskbcx_cxXsgrkb.html 返回的 JSON（只读取 kbList 与 sjkList 是否非空，忽略 xsxx）。
public class EduScheduleParser {

    private static final int MIN_DAY = 1;
    private static final int MAX_DAY = 7;
    private static final int MIN_SECTION = 1;
    private static final int MAX_SECTION = 12;
    private static final int MAX_WEEK_BITS = 63;

    public static class ParseResult {
        public final List<ScheduleEntry> entries;
        public final int courseCount;
        public final boolean hasSjkList;
        public final String errorMessage;

        private ParseResult(List<ScheduleEntry> entries, int courseCount,
                            boolean hasSjkList, String errorMessage) {
            this.entries = entries;
            this.courseCount = courseCount;
            this.hasSjkList = hasSjkList;
            this.errorMessage = errorMessage;
        }

        public boolean isSuccess() {
            return errorMessage == null || errorMessage.isEmpty();
        }
    }

    public static ParseResult parse(String jsonBody) {
        if (jsonBody == null || jsonBody.trim().isEmpty()) {
            return error("接口返回内容为空");
        }
        String trimmed = jsonBody.trim();
        if (!trimmed.startsWith("{")) {
            return error("登录状态可能已过期，请重新登录后再试");
        }

        try {
            JSONObject root = new JSONObject(trimmed);
            JSONArray kbList = root.optJSONArray("kbList");
            if (kbList == null) {
                return error("未找到 kbList 字段，请确认已进入个人课表查询页面");
            }
            if (kbList.length() == 0) {
                return error("该学期暂无课程，未修改本地课表");
            }

            JSONArray sjkList = root.optJSONArray("sjkList");
            boolean hasSjk = sjkList != null && sjkList.length() > 0;

            List<ScheduleEntry> entries = new ArrayList<>();
            Set<String> courseNames = new HashSet<>();

            for (int i = 0; i < kbList.length(); i++) {
                JSONObject item = kbList.optJSONObject(i);
                if (item == null) {
                    return error("第 " + (i + 1) + " 条课程数据格式异常");
                }

                String name = safeString(item, "kcmc");
                if (name.isEmpty()) {
                    return error("第 " + (i + 1) + " 条课程缺少课程名称");
                }

                int day = parseIntInRange(safeString(item, "xqj"), MIN_DAY, MAX_DAY);
                if (day < 0) {
                    return error("课程「" + name + "」星期字段异常");
                }

                // 只能使用 jcs（单条安排真实节次），不能使用 jcor（网格合并跨度）。
                int[] sections = parseSections(safeString(item, "jcs"));
                if (sections == null) {
                    return error("课程「" + name + "」节次字段异常");
                }

                String weeksCsv = expandWeekMask(safeString(item, "oldzc"));
                if (weeksCsv.isEmpty()) {
                    return error("课程「" + name + "」周次位掩码异常");
                }

                String examMode = safeString(item, "ksfsmc");
                if (examMode.isEmpty()) {
                    examMode = safeString(item, "khfsmc");
                }

                ScheduleEntry entry = new ScheduleEntry();
                entry.setCourseName(name);
                entry.setTeacher(safeString(item, "xm"));
                entry.setCampus(safeString(item, "xqmc"));
                entry.setLocation(safeString(item, "cdmc"));
                entry.setDayOfWeek(day);
                entry.setStartSection(sections[0]);
                entry.setEndSection(sections[1]);
                entry.setWeeks(weeksCsv);
                entry.setCredits(safeString(item, "xf"));
                entry.setCourseNature(safeString(item, "kcxz"));
                entry.setExamMode(examMode);
                entry.setStudentCount(safeString(item, "xkrs"));

                entries.add(entry);
                courseNames.add(name);
            }

            return new ParseResult(entries, courseNames.size(), hasSjk, "");
        } catch (JSONException e) {
            return error("课表 JSON 解析失败，请确认登录未过期");
        }
    }

    private static int[] parseSections(String jcs) {
        if (jcs.isEmpty()) {
            return null;
        }
        String cleaned = jcs.replace("节", "").replace(" ", "");
        if (cleaned.contains("-")) {
            String[] parts = cleaned.split("-", -1);
            if (parts.length != 2) {
                return null;
            }
            int start = parseIntInRange(parts[0], MIN_SECTION, MAX_SECTION);
            int end = parseIntInRange(parts[1], MIN_SECTION, MAX_SECTION);
            if (start < 0 || end < 0 || end < start) {
                return null;
            }
            return new int[]{start, end};
        }
        int single = parseIntInRange(cleaned, MIN_SECTION, MAX_SECTION);
        if (single < 0) {
            return null;
        }
        return new int[]{single, single};
    }

    // 把 oldzc 十进制位掩码（如 "131071"）在本地展开为 "1,2,...,17"。
    private static String expandWeekMask(String oldzc) {
        if (oldzc.isEmpty()) {
            return "";
        }
        long mask;
        try {
            mask = Long.parseLong(oldzc);
        } catch (NumberFormatException e) {
            return "";
        }
        if (mask <= 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int week = 1; week <= MAX_WEEK_BITS; week++) {
            long shifted = mask >>> (week - 1);
            if (shifted == 0) {
                break;
            }
            if ((shifted & 1L) == 1L) {
                if (sb.length() > 0) {
                    sb.append(",");
                }
                sb.append(week);
            }
        }
        return sb.toString();
    }

    private static int parseIntInRange(String text, int min, int max) {
        try {
            int val = Integer.parseInt(text);
            return (val >= min && val <= max) ? val : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // Android org.json 的 optString 在值为 JSON null 时会返回字符串 "null"，这里统一转为空串。
    private static String safeString(JSONObject obj, String key) {
        if (obj.isNull(key)) {
            return "";
        }
        return obj.optString(key, "").trim();
    }

    private static ParseResult error(String message) {
        return new ParseResult(new ArrayList<>(), 0, false, message);
    }
}
