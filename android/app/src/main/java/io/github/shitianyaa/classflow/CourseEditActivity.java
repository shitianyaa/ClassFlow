package io.github.shitianyaa.classflow;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;

import java.util.Set;
import java.util.TreeSet;

public class CourseEditActivity extends AppCompatActivity {

    public static final String EXTRA_SCHEDULE_ID = "extra_schedule_id";
    private static final int MIN_WEEK = 1;
    private static final int MAX_WEEK = 30;
    private static final int MAX_DAY = 7;
    private static final int MAX_SECTION = 12;

    private CourseManager courseManager;
    private long editingScheduleId = -1;
    private long editingCourseId = -1;

    private EditText etCourseName;
    private EditText etDayOfWeek;
    private EditText etStartSection;
    private EditText etEndSection;
    private EditText etWeeks;
    private EditText etTeacher;
    private EditText etCampus;
    private EditText etLocation;
    private EditText etCredits;
    private EditText etCourseNature;
    private EditText etExamMode;
    private EditText etStudentCount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(
                this,
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.light(
                        EdgeToEdge.getDefaultLightScrim(),
                        EdgeToEdge.getDefaultDarkScrim()
                )
        );
        setContentView(R.layout.activity_course_edit);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.edit_root), (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });

        courseManager = new CourseManager(this);

        MaterialToolbar toolbar = findViewById(R.id.edit_toolbar);
        etCourseName = findViewById(R.id.et_course_name);
        etDayOfWeek = findViewById(R.id.et_day_of_week);
        etStartSection = findViewById(R.id.et_start_section);
        etEndSection = findViewById(R.id.et_end_section);
        etWeeks = findViewById(R.id.et_weeks);
        etTeacher = findViewById(R.id.et_teacher);
        etCampus = findViewById(R.id.et_campus);
        etLocation = findViewById(R.id.et_location);
        etCredits = findViewById(R.id.et_credits);
        etCourseNature = findViewById(R.id.et_course_nature);
        etExamMode = findViewById(R.id.et_exam_mode);
        etStudentCount = findViewById(R.id.et_student_count);
        Button saveButton = findViewById(R.id.btn_save_course);

        editingScheduleId = getIntent().getLongExtra(EXTRA_SCHEDULE_ID, -1);
        if (editingScheduleId > 0) {
            toolbar.setTitle(R.string.course_edit_title);
            ScheduleEntry entry = courseManager.findById(editingScheduleId);
            if (entry == null) {
                Toast.makeText(this, R.string.course_not_found, Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
            fillForm(entry);
        } else {
            toolbar.setTitle(R.string.course_add_title);
        }

        saveButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveCourse();
            }
        });
    }

    private void fillForm(ScheduleEntry entry) {
        editingCourseId = entry.getCourseId();
        etCourseName.setText(entry.getCourseName());
        etDayOfWeek.setText(String.valueOf(entry.getDayOfWeek()));
        etStartSection.setText(String.valueOf(entry.getStartSection()));
        etEndSection.setText(String.valueOf(entry.getEndSection()));
        etWeeks.setText(ScheduleEntry.formatWeeksText(entry.getWeeks()));
        etTeacher.setText(entry.getTeacher());
        etCampus.setText(entry.getCampus());
        etLocation.setText(entry.getLocation());
        etCredits.setText(entry.getCredits());
        etCourseNature.setText(entry.getCourseNature());
        etExamMode.setText(entry.getExamMode());
        etStudentCount.setText(entry.getStudentCount());
    }

    private void saveCourse() {
        String name = readTrimmed(etCourseName);
        if (name.isEmpty()) {
            Toast.makeText(this, R.string.err_course_name_empty, Toast.LENGTH_SHORT).show();
            return;
        }

        int day = parseIntInRange(readTrimmed(etDayOfWeek), 1, MAX_DAY);
        if (day < 0) {
            Toast.makeText(this, R.string.err_day_invalid, Toast.LENGTH_SHORT).show();
            return;
        }

        int startSection = parseIntInRange(readTrimmed(etStartSection), 1, MAX_SECTION);
        int endSection = parseIntInRange(readTrimmed(etEndSection), 1, MAX_SECTION);
        if (startSection < 0 || endSection < 0 || endSection < startSection) {
            Toast.makeText(this, R.string.err_section_invalid, Toast.LENGTH_SHORT).show();
            return;
        }

        String weeksCsv = parseWeeksInput(readTrimmed(etWeeks));
        if (weeksCsv.isEmpty()) {
            Toast.makeText(this, R.string.err_weeks_invalid, Toast.LENGTH_SHORT).show();
            return;
        }

        ScheduleEntry entry = new ScheduleEntry();
        entry.setScheduleId(editingScheduleId);
        entry.setCourseId(editingCourseId);
        entry.setCourseName(name);
        entry.setDayOfWeek(day);
        entry.setStartSection(startSection);
        entry.setEndSection(endSection);
        entry.setWeeks(weeksCsv);
        entry.setTeacher(readTrimmed(etTeacher));
        entry.setCampus(readTrimmed(etCampus));
        entry.setLocation(readTrimmed(etLocation));
        entry.setCredits(readTrimmed(etCredits));
        entry.setCourseNature(readTrimmed(etCourseNature));
        entry.setExamMode(readTrimmed(etExamMode));
        entry.setStudentCount(readTrimmed(etStudentCount));

        long semesterId = courseManager.getDefaultSemesterId();
        courseManager.save(semesterId, entry);
        Toast.makeText(this, R.string.course_saved, Toast.LENGTH_SHORT).show();
        finish();
    }

    private String readTrimmed(EditText editText) {
        return editText.getText().toString().trim();
    }

    private int parseIntInRange(String text, int min, int max) {
        try {
            int val = Integer.parseInt(text);
            return (val >= min && val <= max) ? val : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // 把输入的 "1-17" / "1-17周" / "第1周" / "1,3,5" / "1-9,11" 统一转成 "1,2,...,17"。
    private String parseWeeksInput(String raw) {
        if (raw.isEmpty()) {
            return "";
        }
        String cleaned = raw.replace("第", "")
                .replace("周", "")
                .replace("，", ",")
                .replace("–", "-")
                .replace("~", "-")
                .replace(" ", "");
        String[] parts = cleaned.split(",");
        Set<Integer> weeks = new TreeSet<>();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (part.contains("-")) {
                String[] range = part.split("-", -1);
                if (range.length != 2) {
                    return "";
                }
                int from = parseIntInRange(range[0], MIN_WEEK, MAX_WEEK);
                int to = parseIntInRange(range[1], MIN_WEEK, MAX_WEEK);
                if (from < 0 || to < 0 || to < from) {
                    return "";
                }
                for (int w = from; w <= to; w++) {
                    weeks.add(w);
                }
            } else {
                int single = parseIntInRange(part, MIN_WEEK, MAX_WEEK);
                if (single < 0) {
                    return "";
                }
                weeks.add(single);
            }
        }
        if (weeks.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Integer w : weeks) {
            if (sb.length() > 0) {
                sb.append(",");
            }
            sb.append(w);
        }
        return sb.toString();
    }
}
