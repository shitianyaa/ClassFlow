package io.github.shitianyaa.classflow;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

public class TodoManager {

    private final DBHelper dbHelper;

    public TodoManager(Context context) {
        // 使用 ApplicationContext 避免持有已关闭的 Activity 引用。
        this.dbHelper = new DBHelper(context.getApplicationContext());
    }

    // 查询全部待办：未完成的排前面，已完成的沉底，同类按最新创建倒序。
    public List<TodoItem> listAll() {
        List<TodoItem> list = new ArrayList<>();
        String sql = "SELECT id, content, done FROM " + DBHelper.TABLE_TODOS
                + " ORDER BY done ASC, id DESC";
        try (SQLiteDatabase db = dbHelper.getReadableDatabase();
             Cursor cursor = db.rawQuery(sql, null)) {
            while (cursor.moveToNext()) {
                long id = cursor.getLong(0);
                String content = cursor.getString(1);
                boolean done = cursor.getInt(2) == 1;
                list.add(new TodoItem(id, content, done));
            }
        }
        return list;
    }

    // 新增一条待办。
    public void add(String content) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            ContentValues values = new ContentValues();
            values.put("content", content);
            values.put("done", 0);
            db.insertOrThrow(DBHelper.TABLE_TODOS, null, values);
        }
    }

    // 修改待办文字内容。
    public void updateContent(long id, String content) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            ContentValues values = new ContentValues();
            values.put("content", content);
            db.update(DBHelper.TABLE_TODOS, values, "id = ?",
                    new String[]{String.valueOf(id)});
        }
    }

    // 切换完成状态（0 未完成，1 已完成）。
    public void setDone(long id, boolean done) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            ContentValues values = new ContentValues();
            values.put("done", done ? 1 : 0);
            db.update(DBHelper.TABLE_TODOS, values, "id = ?",
                    new String[]{String.valueOf(id)});
        }
    }

    // 删除单条待办。
    public void delete(long id) {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            db.delete(DBHelper.TABLE_TODOS, "id = ?",
                    new String[]{String.valueOf(id)});
        }
    }

    // 清理全部已完成的待办（只删 done = 1 的行）。
    public int deleteCompleted() {
        try (SQLiteDatabase db = dbHelper.getWritableDatabase()) {
            return db.delete(DBHelper.TABLE_TODOS, "done = ?", new String[]{"1"});
        }
    }
}
