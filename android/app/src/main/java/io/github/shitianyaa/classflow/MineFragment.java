package io.github.shitianyaa.classflow;

import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.NumberPicker;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MineFragment extends Fragment {

    private static final String TAG = "MineFragment";
    private static final int MIN_WEEK_COUNT = 1;
    private static final int MAX_WEEK_COUNT = 30;
    private static final int MIN_PICK_YEAR = 2020;
    private static final int MAX_PICK_YEAR = 2035;
    private static final int MIN_DAY = 1;
    private static final int MAX_DAY = 7;
    private static final int MIN_SECTION = 1;
    private static final int MAX_SECTION = 12;
    private static final int BACKUP_VERSION = 1;
    private static final String DEFAULT_BACKUP_FILENAME = "classflow_schedule.json";

    private CourseManager courseManager;
    private long semesterId;
    private String selectedStartDate = "";

    private EditText etSemesterName;
    private EditText etWeekCount;
    private TextView tvStartDateLabel;

    private final ActivityResultLauncher<String> exportLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.CreateDocument("application/json"),
                    new ActivityResultCallback<Uri>() {
                        @Override
                        public void onActivityResult(Uri uri) {
                            if (uri != null && isAdded()) {
                                exportScheduleToUri(uri);
                            }
                        }
                    });

    private final ActivityResultLauncher<String[]> importLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.OpenDocument(),
                    new ActivityResultCallback<Uri>() {
                        @Override
                        public void onActivityResult(Uri uri) {
                            if (uri != null && isAdded()) {
                                importScheduleFromUri(uri);
                            }
                        }
                    });

    public MineFragment() {
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_mine, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        courseManager = new CourseManager(requireContext());
        semesterId = courseManager.getDefaultSemesterId();

        etSemesterName = view.findViewById(R.id.et_semester_name);
        etWeekCount = view.findViewById(R.id.et_week_count);
        tvStartDateLabel = view.findViewById(R.id.tv_start_date_label);
        Button btnPickDate = view.findViewById(R.id.btn_pick_start_date);
        Button btnClearDate = view.findViewById(R.id.btn_clear_start_date);
        Button btnSave = view.findViewById(R.id.btn_save_semester);
        Button btnExport = view.findViewById(R.id.btn_export_schedule);
        Button btnImport = view.findViewById(R.id.btn_import_schedule);
        MaterialButtonToggleGroup toggleTheme = view.findViewById(R.id.toggle_theme_mode);

        loadSemesterSettings();
        setupThemeToggle(toggleTheme);

        btnPickDate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showDateWheelDialog();
            }
        });

        btnClearDate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectedStartDate = "";
                updateStartDateLabel();
            }
        });

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveSettings();
            }
        });

        btnExport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (courseManager.listAll(semesterId).isEmpty()) {
                    Toast.makeText(requireContext(),
                            R.string.mine_export_empty, Toast.LENGTH_SHORT).show();
                    return;
                }
                exportLauncher.launch(DEFAULT_BACKUP_FILENAME);
            }
        });

        btnImport.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // 使用 */* 避免部分文件管理器未识别 .json MIME 类型而将文件置灰。
                importLauncher.launch(new String[]{"*/*"});
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (courseManager != null && etSemesterName != null) {
            loadSemesterSettings();
        }
    }

    private void setupThemeToggle(MaterialButtonToggleGroup toggleTheme) {
        SharedPreferences prefs = requireContext().getSharedPreferences(
                MainActivity.PREFS_SETTINGS, Context.MODE_PRIVATE);
        int currentMode = prefs.getInt(
                MainActivity.KEY_THEME_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        if (currentMode == AppCompatDelegate.MODE_NIGHT_NO) {
            toggleTheme.check(R.id.btn_theme_light);
        } else if (currentMode == AppCompatDelegate.MODE_NIGHT_YES) {
            toggleTheme.check(R.id.btn_theme_dark);
        } else {
            toggleTheme.check(R.id.btn_theme_system);
        }

        toggleTheme.addOnButtonCheckedListener(
                new MaterialButtonToggleGroup.OnButtonCheckedListener() {
                    @Override
                    public void onButtonChecked(MaterialButtonToggleGroup group,
                                                int checkedId,
                                                boolean isChecked) {
                        if (!isChecked || !isAdded()) {
                            return;
                        }
                        int targetMode;
                        if (checkedId == R.id.btn_theme_light) {
                            targetMode = AppCompatDelegate.MODE_NIGHT_NO;
                        } else if (checkedId == R.id.btn_theme_dark) {
                            targetMode = AppCompatDelegate.MODE_NIGHT_YES;
                        } else {
                            targetMode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
                        }
                        prefs.edit().putInt(MainActivity.KEY_THEME_MODE, targetMode).apply();
                        if (AppCompatDelegate.getDefaultNightMode() != targetMode) {
                            AppCompatDelegate.setDefaultNightMode(targetMode);
                        }
                    }
                });
    }

    private void exportScheduleToUri(Uri uri) {
        CourseManager.SemesterInfo info = courseManager.getSemesterInfo(semesterId);
        List<ScheduleEntry> entries = courseManager.listAll(semesterId);
        if (entries.isEmpty()) {
            Toast.makeText(requireContext(), R.string.mine_export_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            String jsonText = buildBackupJson(info, entries);
            try (OutputStream out = requireContext().getContentResolver().openOutputStream(uri)) {
                if (out == null) {
                    Toast.makeText(requireContext(),
                            R.string.mine_export_failed, Toast.LENGTH_SHORT).show();
                    return;
                }
                out.write(jsonText.getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
            Toast.makeText(requireContext(), R.string.mine_export_done, Toast.LENGTH_SHORT).show();
        } catch (JSONException | IOException e) {
            Log.w(TAG, "导出课表失败: " + e.getClass().getSimpleName());
            Toast.makeText(requireContext(), R.string.mine_export_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private String buildBackupJson(CourseManager.SemesterInfo info,
                                   List<ScheduleEntry> entries) throws JSONException {
        JSONObject root = new JSONObject();
        root.put("version", BACKUP_VERSION);

        JSONObject semesterObj = new JSONObject();
        semesterObj.put("name", info.name);
        semesterObj.put("startDate", info.startDate);
        semesterObj.put("weekCount", info.weekCount);
        root.put("semester", semesterObj);

        JSONArray array = new JSONArray();
        for (ScheduleEntry entry : entries) {
            JSONObject obj = new JSONObject();
            obj.put("courseName", entry.getCourseName());
            obj.put("dayOfWeek", entry.getDayOfWeek());
            obj.put("startSection", entry.getStartSection());
            obj.put("endSection", entry.getEndSection());
            obj.put("weeks", entry.getWeeks());
            obj.put("teacher", entry.getTeacher());
            obj.put("campus", entry.getCampus());
            obj.put("location", entry.getLocation());
            obj.put("credits", entry.getCredits());
            obj.put("courseNature", entry.getCourseNature());
            obj.put("examMode", entry.getExamMode());
            obj.put("studentCount", entry.getStudentCount());
            array.put(obj);
        }
        root.put("entries", array);
        return root.toString(2);
    }

    private void importScheduleFromUri(Uri uri) {
        String content;
        try (InputStream in = requireContext().getContentResolver().openInputStream(uri)) {
            if (in == null) {
                Toast.makeText(requireContext(),
                        R.string.mine_import_failed, Toast.LENGTH_SHORT).show();
                return;
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(in, StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append('\n');
                }
                content = sb.toString();
            }
        } catch (IOException e) {
            Log.w(TAG, "读取课表备份失败: " + e.getClass().getSimpleName());
            Toast.makeText(requireContext(), R.string.mine_import_failed, Toast.LENGTH_SHORT).show();
            return;
        }

        BackupData backup = parseBackupJson(content);
        if (backup == null) {
            Toast.makeText(requireContext(), R.string.mine_import_invalid, Toast.LENGTH_SHORT).show();
            return;
        }

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.mine_import_confirm_title)
                .setMessage(getString(
                        R.string.mine_import_confirm_message,
                        backup.semesterName,
                        backup.courseCount,
                        backup.entries.size()))
                .setPositiveButton(R.string.dialog_confirm, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        courseManager.replaceSemesterSchedules(
                                semesterId, backup.semesterName, backup.entries);
                        courseManager.updateSemester(
                                semesterId, backup.semesterName, backup.startDate, backup.weekCount);
                        loadSemesterSettings();
                        Toast.makeText(requireContext(),
                                getString(R.string.mine_import_done,
                                        backup.courseCount, backup.entries.size()),
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    @Nullable
    private BackupData parseBackupJson(String rawText) {
        if (rawText == null || rawText.trim().isEmpty()) {
            return null;
        }
        try {
            JSONObject root = new JSONObject(rawText.trim());
            JSONArray array = root.optJSONArray("entries");
            if (array == null || array.length() == 0) {
                return null;
            }

            CourseManager.SemesterInfo current = courseManager.getSemesterInfo(semesterId);
            String semesterName = current.name;
            String startDate = current.startDate;
            int weekCount = current.weekCount;

            JSONObject semesterObj = root.optJSONObject("semester");
            if (semesterObj != null) {
                String parsedName = safeString(semesterObj, "name");
                if (!parsedName.isEmpty()) {
                    semesterName = parsedName;
                }
                String parsedDate = safeString(semesterObj, "startDate");
                if (parsedDate.isEmpty() || isValidIsoDate(parsedDate)) {
                    startDate = parsedDate;
                }
                int parsedWeekCount = semesterObj.optInt("weekCount", weekCount);
                if (parsedWeekCount >= MIN_WEEK_COUNT && parsedWeekCount <= MAX_WEEK_COUNT) {
                    weekCount = parsedWeekCount;
                }
            }

            List<ScheduleEntry> entries = new ArrayList<>();
            Set<String> courseNames = new HashSet<>();
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.optJSONObject(i);
                if (obj == null) {
                    return null;
                }
                String courseName = safeString(obj, "courseName");
                int day = obj.optInt("dayOfWeek", -1);
                int startSection = obj.optInt("startSection", -1);
                int endSection = obj.optInt("endSection", -1);
                String weeks = safeString(obj, "weeks");
                if (courseName.isEmpty()
                        || day < MIN_DAY || day > MAX_DAY
                        || startSection < MIN_SECTION || startSection > MAX_SECTION
                        || endSection < startSection || endSection > MAX_SECTION
                        || weeks.isEmpty()) {
                    return null;
                }

                ScheduleEntry entry = new ScheduleEntry();
                entry.setCourseName(courseName);
                entry.setDayOfWeek(day);
                entry.setStartSection(startSection);
                entry.setEndSection(endSection);
                entry.setWeeks(weeks);
                entry.setTeacher(safeString(obj, "teacher"));
                entry.setCampus(safeString(obj, "campus"));
                entry.setLocation(safeString(obj, "location"));
                entry.setCredits(safeString(obj, "credits"));
                entry.setCourseNature(safeString(obj, "courseNature"));
                entry.setExamMode(safeString(obj, "examMode"));
                entry.setStudentCount(safeString(obj, "studentCount"));
                entries.add(entry);
                courseNames.add(courseName);
            }

            return new BackupData(semesterName, startDate, weekCount, entries, courseNames.size());
        } catch (JSONException e) {
            Log.w(TAG, "解析课表备份 JSON 失败", e);
            return null;
        }
    }

    private boolean isValidIsoDate(String text) {
        try {
            LocalDate.parse(text);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    private String safeString(JSONObject obj, String key) {
        if (obj.isNull(key)) {
            return "";
        }
        return obj.optString(key, "").trim();
    }

    private void loadSemesterSettings() {
        CourseManager.SemesterInfo info = courseManager.getSemesterInfo(semesterId);
        etSemesterName.setText(info.name);
        etWeekCount.setText(String.valueOf(info.weekCount));
        selectedStartDate = info.startDate;
        updateStartDateLabel();
    }

    private void showDateWheelDialog() {
        LocalDate initialDate = parseDateOrToday(selectedStartDate);
        int initialYear = Math.max(MIN_PICK_YEAR, Math.min(MAX_PICK_YEAR, initialDate.getYear()));

        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_date_wheel, null, false);
        NumberPicker npYear = dialogView.findViewById(R.id.np_year);
        NumberPicker npMonth = dialogView.findViewById(R.id.np_month);
        NumberPicker npDay = dialogView.findViewById(R.id.np_day);

        npYear.setMinValue(MIN_PICK_YEAR);
        npYear.setMaxValue(MAX_PICK_YEAR);
        npYear.setValue(initialYear);

        npMonth.setMinValue(1);
        npMonth.setMaxValue(12);
        npMonth.setValue(initialDate.getMonthValue());

        int maxDay = YearMonth.of(initialYear, initialDate.getMonthValue()).lengthOfMonth();
        npDay.setMinValue(1);
        npDay.setMaxValue(maxDay);
        npDay.setValue(Math.min(initialDate.getDayOfMonth(), maxDay));

        NumberPicker.OnValueChangeListener monthYearListener =
                new NumberPicker.OnValueChangeListener() {
                    @Override
                    public void onValueChange(NumberPicker picker, int oldVal, int newVal) {
                        int daysInMonth = YearMonth.of(npYear.getValue(), npMonth.getValue())
                                .lengthOfMonth();
                        if (npDay.getValue() > daysInMonth) {
                            npDay.setValue(daysInMonth);
                        }
                        npDay.setMaxValue(daysInMonth);
                    }
                };
        npYear.setOnValueChangedListener(monthYearListener);
        npMonth.setOnValueChangedListener(monthYearListener);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.mine_pick_date)
                .setView(dialogView)
                .setPositiveButton(R.string.dialog_confirm, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        LocalDate picked = LocalDate.of(
                                npYear.getValue(), npMonth.getValue(), npDay.getValue());
                        selectedStartDate = picked.toString();
                        updateStartDateLabel();
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private void saveSettings() {
        String name = etSemesterName.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(requireContext(),
                    R.string.mine_err_name_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        int weekCount;
        try {
            weekCount = Integer.parseInt(etWeekCount.getText().toString().trim());
        } catch (NumberFormatException e) {
            weekCount = -1;
        }
        if (weekCount < MIN_WEEK_COUNT || weekCount > MAX_WEEK_COUNT) {
            Toast.makeText(requireContext(),
                    R.string.mine_err_week_count, Toast.LENGTH_SHORT).show();
            return;
        }
        courseManager.updateSemester(semesterId, name, selectedStartDate, weekCount);
        Toast.makeText(requireContext(), R.string.mine_saved, Toast.LENGTH_SHORT).show();
        updateStartDateLabel();
    }

    private void updateStartDateLabel() {
        if (selectedStartDate == null || selectedStartDate.trim().isEmpty()) {
            tvStartDateLabel.setText(R.string.mine_start_date_unset);
            return;
        }
        int weekCount;
        try {
            weekCount = Integer.parseInt(etWeekCount.getText().toString().trim());
        } catch (NumberFormatException e) {
            weekCount = DBHelper.DEFAULT_WEEK_COUNT;
        }
        int currentWeek = ScheduleEntry.calculateCurrentWeek(selectedStartDate, weekCount);
        tvStartDateLabel.setText(getString(
                R.string.mine_start_date_format, selectedStartDate, currentWeek));
    }

    private LocalDate parseDateOrToday(String dateText) {
        if (dateText != null && !dateText.trim().isEmpty()) {
            try {
                return LocalDate.parse(dateText.trim());
            } catch (DateTimeParseException e) {
                return LocalDate.now();
            }
        }
        return LocalDate.now();
    }

    private static class BackupData {
        final String semesterName;
        final String startDate;
        final int weekCount;
        final List<ScheduleEntry> entries;
        final int courseCount;

        BackupData(String semesterName, String startDate, int weekCount,
                   List<ScheduleEntry> entries, int courseCount) {
            this.semesterName = semesterName;
            this.startDate = startDate;
            this.weekCount = weekCount;
            this.entries = entries;
            this.courseCount = courseCount;
        }
    }
}
