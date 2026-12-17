package io.github.shitianyaa.classflow;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// 合并了 courses 与 schedules 字段的单条上课安排，供列表、详情弹窗和编辑页使用。
public class ScheduleEntry {

    private static final String[] DAY_NAMES = {
            "", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日"
    };

    // 柳林校区 12 节默认作息（每节 45 分钟，课间 10 分钟）。
    private static final String[] SECTION_START_TIMES = {
            "",
            "08:30", "09:25", "10:20", "11:15",
            "13:00", "13:55", "14:50", "15:45", "16:40",
            "18:30", "19:25", "20:20"
    };
    private static final String[] SECTION_END_TIMES = {
            "",
            "09:15", "10:10", "11:05", "12:00",
            "13:45", "14:40", "15:35", "16:30", "17:25",
            "19:15", "20:10", "21:05"
    };

    private long scheduleId;       // schedules.id（新增时 <= 0）
    private long courseId;         // courses.id（新增时 <= 0）
    private String courseName;     // courses.name
    private String credits;        // courses.credits（可空）
    private String courseNature;   // courses.course_nature（可空）
    private String examMode;       // courses.exam_mode（可空）
    private String studentCount;   // courses.student_count（可空，对应 xkrs）
    private int dayOfWeek;         // schedules.day_of_week（1..7）
    private int startSection;      // schedules.start_section（1..12）
    private int endSection;        // schedules.end_section（1..12）
    private String weeks;          // schedules.weeks（如 "1,2,3,...,17"）
    private String teacher;        // schedules.teacher（可空）
    private String campus;         // schedules.campus（可空）
    private String location;       // schedules.location（可空）

    public ScheduleEntry() {
    }

    public long getScheduleId() {
        return scheduleId;
    }

    public void setScheduleId(long scheduleId) {
        this.scheduleId = scheduleId;
    }

    public long getCourseId() {
        return courseId;
    }

    public void setCourseId(long courseId) {
        this.courseId = courseId;
    }

    public String getCourseName() {
        return courseName == null ? "" : courseName;
    }

    public void setCourseName(String courseName) {
        this.courseName = courseName;
    }

    public String getCredits() {
        return credits == null ? "" : credits;
    }

    public void setCredits(String credits) {
        this.credits = credits;
    }

    public String getCourseNature() {
        return courseNature == null ? "" : courseNature;
    }

    public void setCourseNature(String courseNature) {
        this.courseNature = courseNature;
    }

    public String getExamMode() {
        return examMode == null ? "" : examMode;
    }

    public void setExamMode(String examMode) {
        this.examMode = examMode;
    }

    public String getStudentCount() {
        return studentCount == null ? "" : studentCount;
    }

    public void setStudentCount(String studentCount) {
        this.studentCount = studentCount;
    }

    public int getDayOfWeek() {
        return dayOfWeek;
    }

    public void setDayOfWeek(int dayOfWeek) {
        this.dayOfWeek = dayOfWeek;
    }

    public int getStartSection() {
        return startSection;
    }

    public void setStartSection(int startSection) {
        this.startSection = startSection;
    }

    public int getEndSection() {
        return endSection;
    }

    public void setEndSection(int endSection) {
        this.endSection = endSection;
    }

    public String getWeeks() {
        return weeks == null ? "" : weeks;
    }

    public void setWeeks(String weeks) {
        this.weeks = weeks;
    }

    public String getTeacher() {
        return teacher == null ? "" : teacher;
    }

    public void setTeacher(String teacher) {
        this.teacher = teacher;
    }

    public String getCampus() {
        return campus == null ? "" : campus;
    }

    public void setCampus(String campus) {
        this.campus = campus;
    }

    public String getLocation() {
        return location == null ? "" : location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getDayText() {
        if (dayOfWeek >= 1 && dayOfWeek <= 7) {
            return DAY_NAMES[dayOfWeek];
        }
        return "星期?";
    }

    public String getTimeText() {
        String sectionPart = startSection == endSection
                ? "第" + startSection + "节"
                : "第" + startSection + "-" + endSection + "节";
        if (startSection >= 1 && startSection <= 12
                && endSection >= 1 && endSection <= 12) {
            return sectionPart + "（" + SECTION_START_TIMES[startSection]
                    + "–" + SECTION_END_TIMES[endSection] + "）";
        }
        return sectionPart;
    }

    public String getPlaceText() {
        String c = getCampus().trim();
        String l = getLocation().trim();
        if (!c.isEmpty() && !l.isEmpty()) {
            return c + " · " + l;
        }
        return !c.isEmpty() ? c : l;
    }

    // 判断这条上课安排在指定教学周（1..N）是否有课。
    public boolean hasWeek(int week) {
        String target = String.valueOf(week);
        String raw = getWeeks();
        if (raw.isEmpty()) {
            return false;
        }
        String[] parts = raw.split(",");
        for (String part : parts) {
            if (target.equals(part.trim())) {
                return true;
            }
        }
        return false;
    }

    public static String getSectionStartTime(int section) {
        if (section >= 1 && section <= 12) {
            return SECTION_START_TIMES[section];
        }
        return "";
    }

    public static String getSectionEndTime(int section) {
        if (section >= 1 && section <= 12) {
            return SECTION_END_TIMES[section];
        }
        return "";
    }

    // 按第 1 周开学日期（YYYY-MM-DD）和今天本地日期计算当前教学周，限制在 1..weekCount 内。
    public static int calculateCurrentWeek(String startDate, int weekCount) {
        int safeCount = weekCount > 0 ? weekCount : DBHelper.DEFAULT_WEEK_COUNT;
        if (startDate == null || startDate.trim().isEmpty()) {
            return 1;
        }
        try {
            LocalDate start = LocalDate.parse(startDate.trim());
            long diffDays = ChronoUnit.DAYS.between(start, LocalDate.now());
            if (diffDays < 0) {
                return 1;
            }
            int week = (int) (diffDays / 7L) + 1;
            return Math.min(week, safeCount);
        } catch (DateTimeParseException e) {
            return 1;
        }
    }

    // 把数据库里的 "1,2,3,5,6" 合并成 "1-3,5-6周"；单个 "1" 显示为 "第1周"。
    public static String formatWeeksText(String weeksCsv) {
        if (weeksCsv == null || weeksCsv.trim().isEmpty()) {
            return "";
        }
        String[] parts = weeksCsv.split(",");
        List<Integer> nums = new ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                nums.add(Integer.parseInt(trimmed));
            } catch (NumberFormatException e) {
                return weeksCsv;
            }
        }
        if (nums.isEmpty()) {
            return "";
        }
        Collections.sort(nums);
        if (nums.size() == 1) {
            return "第" + nums.get(0) + "周";
        }
        StringBuilder sb = new StringBuilder();
        int start = nums.get(0);
        int prev = start;
        for (int i = 1; i < nums.size(); i++) {
            int cur = nums.get(i);
            if (cur == prev) {
                continue;
            }
            if (cur == prev + 1) {
                prev = cur;
            } else {
                appendRange(sb, start, prev);
                start = cur;
                prev = cur;
            }
        }
        appendRange(sb, start, prev);
        sb.append("周");
        return sb.toString();
    }

    private static void appendRange(StringBuilder sb, int start, int end) {
        if (sb.length() > 0) {
            sb.append(",");
        }
        if (start == end) {
            sb.append(start);
        } else {
            sb.append(start).append("-").append(end);
        }
    }
}
