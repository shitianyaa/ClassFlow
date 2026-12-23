package io.github.shitianyaa.classflow;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButtonToggleGroup;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

public class MineFragment extends Fragment {

    private static final int MIN_WEEK_COUNT = 1;
    private static final int MAX_WEEK_COUNT = 30;

    private CourseManager courseManager;
    private long semesterId;
    private String selectedStartDate = "";

    private EditText etSemesterName;
    private EditText etWeekCount;
    private TextView tvStartDateLabel;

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
        MaterialButtonToggleGroup toggleTheme = view.findViewById(R.id.toggle_theme_mode);

        loadSemesterSettings();
        setupThemeToggle(toggleTheme);

        btnPickDate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showDatePickerDialog();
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

    private void loadSemesterSettings() {
        CourseManager.SemesterInfo info = courseManager.getSemesterInfo(semesterId);
        etSemesterName.setText(info.name);
        etWeekCount.setText(String.valueOf(info.weekCount));
        selectedStartDate = info.startDate;
        updateStartDateLabel();
    }

    private void showDatePickerDialog() {
        LocalDate initialDate = parseDateOrToday(selectedStartDate);
        DatePickerDialog dialog = new DatePickerDialog(
                requireContext(),
                new DatePickerDialog.OnDateSetListener() {
                    @Override
                    public void onDateSet(DatePicker view, int year, int month, int dayOfMonth) {
                        LocalDate picked = LocalDate.of(year, month + 1, dayOfMonth);
                        selectedStartDate = picked.toString();
                        updateStartDateLabel();
                    }
                },
                initialDate.getYear(),
                initialDate.getMonthValue() - 1,
                initialDate.getDayOfMonth()
        );
        dialog.show();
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
}
