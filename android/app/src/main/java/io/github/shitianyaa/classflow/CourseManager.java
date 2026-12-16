package io.github.shitianyaa.classflow;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class CourseManager {

    public static class SemesterInfo {
        public final long id;
        public final String name;
        public final String startDate;
        public final int weekCount;

        public SemesterInfo(long id, String name, String startDate, int weekCount) {
            this.id = id;
            this.name = name == null ? "" : name;
            this.startDate = startDate == null ? "" : startDate;
            this.weekCount = weekCount > 0 ? weekCount : DBHelper.DEFAULT_WEEK_COUNT;
        }
    }

    private final DBHelper dbHelper;

    public CourseManager(Context context) {
        // 使用 ApplicationContext 避免持有已关闭的 Activity 引用。
        this.dbHelper = new DBHelper(context.getApplicationContext());
    }

    // 获取当前默认学期 ID；若表意外为空则自动补一条默认学期。
    public long getDefaultSemesterId() {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase();
             Cursor cursor = db.rawQuery(
                     "SELECT id FROM " + DBHelper.TABLE_SEMESTERS + " ORDER BY id ASC LIMIT 1",
                     null)) {
            if (cursor.moveToFirst()) {
                return cursor.getLong(0);
            }
            ContentValues semester = new ContentValues();
            semester.put("name", DBHelper.DEFAULT_SEMESTER_NAME);
            semester.put("start_date", "");
            semester.put("week_count", DBHelper.DEFAULT_WEEK_COUNT);
            return db.insertOrThrow(DBHelper.TABLE_SEMESTERS, null, semester);
        }
    }

    // 读取某学期的总教学周数（默认 17 周）。
    public int getWeekCount(long semesterId) {
        return getSemesterInfo(semesterId).weekCount;
    }

    // 读取某学期完整信息（名称、开学日期、周数）。
    public SemesterInfo getSemesterInfo(long semesterId) {
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor cursor = db.rawQuery(
                     "SELECT id, name, start_date, week_count FROM " + DBHelper.TABLE_SEMESTERS
                             + " WHERE id = ? LIMIT 1",
                     new String[]{String.valueOf(semesterId)})) {
            if (cursor.moveToFirst()) {
                return new SemesterInfo(
                        cursor.getLong(0),
                        cursor.getString(1),
                        cursor.getString(2),
                        cursor.getInt(3)
                );
            }
        }
        return new SemesterInfo(semesterId, DBHelper.DEFAULT_SEMESTER_NAME, "",
                DBHelper.DEFAULT_WEEK_COUNT);
    }

    // 更新学期名称、第 1 周开学日期与总教学周数。
    public void updateSemester(long semesterId, String name, String startDate, int weekCount) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            ContentValues values = new ContentValues();
            values.put("name", name);
            values.put("start_date", startDate);
            values.put("week_count", weekCount);
            db.update(DBHelper.TABLE_SEMESTERS, values, "id = ?",
                    new String[]{String.valueOf(semesterId)});
        }
    }

    // 查询指定学期下的全部上课安排，按星期、节次和记录 ID 排序。
    public List<ScheduleEntry> listAll(long semesterId) {
        List<ScheduleEntry> list = new ArrayList<>();
        String sql = "SELECT s.id AS schedule_id, s.course_id, "
                + "c.name AS course_name, c.credits, c.course_nature, c.exam_mode, c.student_count, "
                + "s.day_of_week, s.start_section, s.end_section, s.weeks, "
                + "s.teacher, s.campus, s.location "
                + "FROM " + DBHelper.TABLE_SCHEDULES + " s "
                + "INNER JOIN " + DBHelper.TABLE_COURSES + " c ON s.course_id = c.id "
                + "WHERE c.semester_id = ? "
                + "ORDER BY s.day_of_week ASC, s.start_section ASC, s.id ASC";
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor cursor = db.rawQuery(sql, new String[]{String.valueOf(semesterId)})) {
            while (cursor.moveToNext()) {
                list.add(readEntry(cursor));
            }
        }
        return list;
    }

    // 按 schedules.id 查询单条安排（供编辑页回填表单）。查不到返回 null。
    public ScheduleEntry findById(long scheduleId) {
        String sql = "SELECT s.id AS schedule_id, s.course_id, "
                + "c.name AS course_name, c.credits, c.course_nature, c.exam_mode, c.student_count, "
                + "s.day_of_week, s.start_section, s.end_section, s.weeks, "
                + "s.teacher, s.campus, s.location "
                + "FROM " + DBHelper.TABLE_SCHEDULES + " s "
                + "INNER JOIN " + DBHelper.TABLE_COURSES + " c ON s.course_id = c.id "
                + "WHERE s.id = ? LIMIT 1";
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor cursor = db.rawQuery(sql, new String[]{String.valueOf(scheduleId)})) {
            if (cursor.moveToFirst()) {
                return readEntry(cursor);
            }
        }
        return null;
    }

    // 保存一条上课安排：scheduleId <= 0 新增，> 0 修改（置于同一事务内）。
    public void save(long semesterId, ScheduleEntry entry) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            db.beginTransaction();
            try {
                if (entry.getScheduleId() <= 0) {
                    // 新增时按课程名复用同学期已有的 courses.id，支持一门课多条上课安排。
                    long courseId = findCourseIdByName(db, semesterId, entry.getCourseName());
                    if (courseId <= 0) {
                        ContentValues courseValues = new ContentValues();
                        courseValues.put("semester_id", semesterId);
                        courseValues.put("name", entry.getCourseName());
                        courseValues.put("credits", entry.getCredits());
                        courseValues.put("course_nature", entry.getCourseNature());
                        courseValues.put("exam_mode", entry.getExamMode());
                        courseValues.put("student_count", entry.getStudentCount());
                        courseId = db.insertOrThrow(DBHelper.TABLE_COURSES, null, courseValues);
                    } else {
                        updateCourseOptionalIfFilled(db, courseId, entry);
                    }

                    ContentValues scheduleValues = toScheduleValues(courseId, entry);
                    db.insertOrThrow(DBHelper.TABLE_SCHEDULES, null, scheduleValues);
                } else {
                    // 同一门课若有多个时段，修改课程级信息会同步更新该课程的所有时段。
                    ContentValues courseValues = new ContentValues();
                    courseValues.put("name", entry.getCourseName());
                    courseValues.put("credits", entry.getCredits());
                    courseValues.put("course_nature", entry.getCourseNature());
                    courseValues.put("exam_mode", entry.getExamMode());
                    courseValues.put("student_count", entry.getStudentCount());
                    db.update(DBHelper.TABLE_COURSES, courseValues, "id = ?",
                            new String[]{String.valueOf(entry.getCourseId())});

                    ContentValues scheduleValues = toScheduleValues(entry.getCourseId(), entry);
                    db.update(DBHelper.TABLE_SCHEDULES, scheduleValues, "id = ?",
                            new String[]{String.valueOf(entry.getScheduleId())});
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        }
    }

    // 删除一条上课安排；若所属课程再无其他安排，则同时删除课程行。
    public void deleteSchedule(long scheduleId) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            db.beginTransaction();
            try {
                long courseId = -1;
                try (Cursor cursor = db.rawQuery(
                        "SELECT course_id FROM " + DBHelper.TABLE_SCHEDULES + " WHERE id = ? LIMIT 1",
                        new String[]{String.valueOf(scheduleId)})) {
                    if (cursor.moveToFirst()) {
                        courseId = cursor.getLong(0);
                    }
                }
                if (courseId <= 0) {
                    return;
                }
                db.delete(DBHelper.TABLE_SCHEDULES, "id = ?",
                        new String[]{String.valueOf(scheduleId)});

                boolean stillHasSchedule;
                try (Cursor cursor = db.rawQuery(
                        "SELECT id FROM " + DBHelper.TABLE_SCHEDULES + " WHERE course_id = ? LIMIT 1",
                        new String[]{String.valueOf(courseId)})) {
                    stillHasSchedule = cursor.moveToFirst();
                }
                if (!stillHasSchedule) {
                    db.delete(DBHelper.TABLE_COURSES, "id = ?",
                            new String[]{String.valueOf(courseId)});
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        }
    }

    // 在同一事务内整体替换指定学期的全部课程与上课安排（失败自动回滚，保留旧课表）。
    public void replaceSemesterSchedules(long semesterId, String semesterName,
                                         List<ScheduleEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            throw new IllegalArgumentException("导入课程列表不能为空");
        }
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            db.beginTransaction();
            try {
                db.delete(DBHelper.TABLE_SCHEDULES,
                        "course_id IN (SELECT id FROM " + DBHelper.TABLE_COURSES
                                + " WHERE semester_id = ?)",
                        new String[]{String.valueOf(semesterId)});
                db.delete(DBHelper.TABLE_COURSES,
                        "semester_id = ?",
                        new String[]{String.valueOf(semesterId)});

                if (semesterName != null && !semesterName.trim().isEmpty()) {
                    ContentValues semesterValues = new ContentValues();
                    semesterValues.put("name", semesterName.trim());
                    db.update(DBHelper.TABLE_SEMESTERS, semesterValues,
                            "id = ?",
                            new String[]{String.valueOf(semesterId)});
                }

                Map<String, Long> courseIds = new HashMap<>();
                for (ScheduleEntry entry : entries) {
                    String courseName = entry.getCourseName().trim();
                    Long courseId = courseIds.get(courseName);
                    if (courseId == null) {
                        ContentValues courseValues = new ContentValues();
                        courseValues.put("semester_id", semesterId);
                        courseValues.put("name", courseName);
                        courseValues.put("credits", entry.getCredits());
                        courseValues.put("course_nature", entry.getCourseNature());
                        courseValues.put("exam_mode", entry.getExamMode());
                        courseValues.put("student_count", entry.getStudentCount());
                        long insertedId = db.insertOrThrow(DBHelper.TABLE_COURSES, null, courseValues);
                        courseIds.put(courseName, insertedId);
                        courseId = insertedId;
                    } else {
                        updateCourseOptionalIfFilled(db, courseId, entry);
                    }
                    db.insertOrThrow(DBHelper.TABLE_SCHEDULES, null,
                            toScheduleValues(courseId, entry));
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        }
    }

    private long findCourseIdByName(SQLiteDatabase db, long semesterId, String name) {
        try (Cursor cursor = db.rawQuery(
                "SELECT id FROM " + DBHelper.TABLE_COURSES
                        + " WHERE semester_id = ? AND name = ? LIMIT 1",
                new String[]{String.valueOf(semesterId), name})) {
            if (cursor.moveToFirst()) {
                return cursor.getLong(0);
            }
        }
        return -1;
    }

    private void updateCourseOptionalIfFilled(SQLiteDatabase db, long courseId, ScheduleEntry entry) {
        ContentValues values = new ContentValues();
        if (!entry.getCredits().isEmpty()) {
            values.put("credits", entry.getCredits());
        }
        if (!entry.getCourseNature().isEmpty()) {
            values.put("course_nature", entry.getCourseNature());
        }
        if (!entry.getExamMode().isEmpty()) {
            values.put("exam_mode", entry.getExamMode());
        }
        if (!entry.getStudentCount().isEmpty()) {
            values.put("student_count", entry.getStudentCount());
        }
        if (values.size() > 0) {
            db.update(DBHelper.TABLE_COURSES, values, "id = ?",
                    new String[]{String.valueOf(courseId)});
        }
    }

    private ContentValues toScheduleValues(long courseId, ScheduleEntry entry) {
        ContentValues values = new ContentValues();
        values.put("course_id", courseId);
        values.put("day_of_week", entry.getDayOfWeek());
        values.put("start_section", entry.getStartSection());
        values.put("end_section", entry.getEndSection());
        values.put("weeks", entry.getWeeks());
        values.put("teacher", entry.getTeacher());
        values.put("campus", entry.getCampus());
        values.put("location", entry.getLocation());
        return values;
    }

    private ScheduleEntry readEntry(Cursor cursor) {
        ScheduleEntry entry = new ScheduleEntry();
        entry.setScheduleId(cursor.getLong(cursor.getColumnIndexOrThrow("schedule_id")));
        entry.setCourseId(cursor.getLong(cursor.getColumnIndexOrThrow("course_id")));
        entry.setCourseName(cursor.getString(cursor.getColumnIndexOrThrow("course_name")));
        entry.setCredits(cursor.getString(cursor.getColumnIndexOrThrow("credits")));
        entry.setCourseNature(cursor.getString(cursor.getColumnIndexOrThrow("course_nature")));
        entry.setExamMode(cursor.getString(cursor.getColumnIndexOrThrow("exam_mode")));
        entry.setStudentCount(cursor.getString(cursor.getColumnIndexOrThrow("student_count")));
        entry.setDayOfWeek(cursor.getInt(cursor.getColumnIndexOrThrow("day_of_week")));
        entry.setStartSection(cursor.getInt(cursor.getColumnIndexOrThrow("start_section")));
        entry.setEndSection(cursor.getInt(cursor.getColumnIndexOrThrow("end_section")));
        entry.setWeeks(cursor.getString(cursor.getColumnIndexOrThrow("weeks")));
        entry.setTeacher(cursor.getString(cursor.getColumnIndexOrThrow("teacher")));
        entry.setCampus(cursor.getString(cursor.getColumnIndexOrThrow("campus")));
        entry.setLocation(cursor.getString(cursor.getColumnIndexOrThrow("location")));
        return entry;
    }
}
