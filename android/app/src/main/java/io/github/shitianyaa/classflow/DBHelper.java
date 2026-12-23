package io.github.shitianyaa.classflow;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DBHelper extends SQLiteOpenHelper {

    private static final String DB_NAME = "classflow.db";
    private static final int DB_VERSION = 2;

    public static final String TABLE_SEMESTERS = "semesters";
    public static final String TABLE_COURSES = "courses";
    public static final String TABLE_SCHEDULES = "schedules";
    public static final String TABLE_TODOS = "todos";

    // 默认学期信息（第 1 周开学日期留空，由用户在「我的」里设置）。
    public static final String DEFAULT_SEMESTER_NAME = "2026-2027 第1学期";
    public static final int DEFAULT_WEEK_COUNT = 17;

    public DBHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // 1. 学期表
        db.execSQL("CREATE TABLE " + TABLE_SEMESTERS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "name TEXT NOT NULL, "
                + "start_date TEXT, "
                + "week_count INTEGER NOT NULL DEFAULT " + DEFAULT_WEEK_COUNT
                + ")");

        // 2. 课程表（存课程本身；学分、性质、考核方式、选课人数允许为空）
        db.execSQL("CREATE TABLE " + TABLE_COURSES + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "semester_id INTEGER NOT NULL, "
                + "name TEXT NOT NULL, "
                + "credits TEXT, "
                + "course_nature TEXT, "
                + "exam_mode TEXT, "
                + "student_count TEXT"
                + ")");

        // 3. 上课安排表（存具体时间地点；一门课可以对应多条安排）
        db.execSQL("CREATE TABLE " + TABLE_SCHEDULES + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "course_id INTEGER NOT NULL, "
                + "day_of_week INTEGER NOT NULL, "
                + "start_section INTEGER NOT NULL, "
                + "end_section INTEGER NOT NULL, "
                + "weeks TEXT NOT NULL, "
                + "teacher TEXT, "
                + "campus TEXT, "
                + "location TEXT"
                + ")");

        // 4. 待办清单表
        createTodosTable(db);

        ContentValues semester = new ContentValues();
        semester.put("name", DEFAULT_SEMESTER_NAME);
        semester.put("start_date", "");
        semester.put("week_count", DEFAULT_WEEK_COUNT);
        db.insert(TABLE_SEMESTERS, null, semester);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            createTodosTable(db);
        }
    }

    private void createTodosTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_TODOS + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "content TEXT NOT NULL, "
                + "done INTEGER NOT NULL DEFAULT 0"
                + ")");
    }
}
