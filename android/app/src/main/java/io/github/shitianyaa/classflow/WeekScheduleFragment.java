package io.github.shitianyaa.classflow;

import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

// 展示单个教学周的 7 天 × 12 节格子课表。
public class WeekScheduleFragment extends Fragment {

    private static final String ARG_WEEK = "arg_week";
    private static final int SECTION_COUNT = 12;
    private static final int DAY_COUNT = 7;
    private static final int ROW_HEIGHT_DP = 56;
    private static final int CARD_GAP_DP = 2;
    private static final String[] DAY_SHORT_NAMES = {"", "一", "二", "三", "四", "五", "六", "日"};
    // 6 个柔和浅色预设背景，同一门课按 courseId 取模保持固定配色。
    private static final int[] CARD_COLORS = {
            Color.parseColor("#E3F2FD"),
            Color.parseColor("#E8F5E9"),
            Color.parseColor("#FFF3E0"),
            Color.parseColor("#F3E5F5"),
            Color.parseColor("#E0F2F1"),
            Color.parseColor("#FCE4EC")
    };
    private static final int CARD_TEXT_COLOR = Color.parseColor("#1C1B1F");

    private int weekNumber = 1;
    private int rowHeightPx;
    private int cardGapPx;
    private CourseManager courseManager;
    private LinearLayout dayColumnsRow;
    private TextView tvWeekEmpty;
    private final TextView[] dayHeaders = new TextView[DAY_COUNT + 1];
    private final FrameLayout[] dayColumns = new FrameLayout[DAY_COUNT + 1];

    public WeekScheduleFragment() {
    }

    public static WeekScheduleFragment newInstance(int week) {
        WeekScheduleFragment fragment = new WeekScheduleFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_WEEK, week);
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_week_schedule, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            weekNumber = getArguments().getInt(ARG_WEEK, 1);
        }
        courseManager = new CourseManager(requireContext());
        rowHeightPx = dpToPx(ROW_HEIGHT_DP);
        cardGapPx = dpToPx(CARD_GAP_DP);

        dayColumnsRow = view.findViewById(R.id.day_columns_row);
        tvWeekEmpty = view.findViewById(R.id.tv_week_empty);
        dayHeaders[1] = view.findViewById(R.id.tv_day_header_1);
        dayHeaders[2] = view.findViewById(R.id.tv_day_header_2);
        dayHeaders[3] = view.findViewById(R.id.tv_day_header_3);
        dayHeaders[4] = view.findViewById(R.id.tv_day_header_4);
        dayHeaders[5] = view.findViewById(R.id.tv_day_header_5);
        dayHeaders[6] = view.findViewById(R.id.tv_day_header_6);
        dayHeaders[7] = view.findViewById(R.id.tv_day_header_7);
        dayColumns[1] = view.findViewById(R.id.day_col_1);
        dayColumns[2] = view.findViewById(R.id.day_col_2);
        dayColumns[3] = view.findViewById(R.id.day_col_3);
        dayColumns[4] = view.findViewById(R.id.day_col_4);
        dayColumns[5] = view.findViewById(R.id.day_col_5);
        dayColumns[6] = view.findViewById(R.id.day_col_6);
        dayColumns[7] = view.findViewById(R.id.day_col_7);

        int totalHeightPx = SECTION_COUNT * rowHeightPx;
        LinearLayout timeColumn = view.findViewById(R.id.time_column);
        LinearLayout gridLines = view.findViewById(R.id.grid_lines);
        FrameLayout daysWrapper = view.findViewById(R.id.days_wrapper);

        daysWrapper.setLayoutParams(new LinearLayout.LayoutParams(
                0, totalHeightPx, 1f));
        dayColumnsRow.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, totalHeightPx));

        buildTimeColumnAndGridLines(timeColumn, gridLines);
    }

    @Override
    public void onResume() {
        super.onResume();
        // 切到本周或从编辑页返回时刷新数据，确保与其他周同步。
        loadWeekData();
    }

    private void buildTimeColumnAndGridLines(LinearLayout timeColumn, LinearLayout gridLines) {
        timeColumn.removeAllViews();
        gridLines.removeAllViews();
        int lineColor = MaterialColors.getColor(
                timeColumn, com.google.android.material.R.attr.colorOutlineVariant);
        int textColor = MaterialColors.getColor(
                timeColumn, com.google.android.material.R.attr.colorOnSurface);
        int subTextColor = MaterialColors.getColor(
                timeColumn, com.google.android.material.R.attr.colorOnSurfaceVariant);

        for (int section = 1; section <= SECTION_COUNT; section++) {
            LinearLayout cell = new LinearLayout(requireContext());
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, rowHeightPx));

            TextView tvNum = new TextView(requireContext());
            tvNum.setText(String.valueOf(section));
            tvNum.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            tvNum.setTextColor(textColor);
            tvNum.setGravity(Gravity.CENTER);

            TextView tvStart = new TextView(requireContext());
            tvStart.setText(ScheduleEntry.getSectionStartTime(section));
            tvStart.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
            tvStart.setTextColor(subTextColor);
            tvStart.setGravity(Gravity.CENTER);

            TextView tvEnd = new TextView(requireContext());
            tvEnd.setText(ScheduleEntry.getSectionEndTime(section));
            tvEnd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
            tvEnd.setTextColor(subTextColor);
            tvEnd.setGravity(Gravity.CENTER);

            cell.addView(tvNum);
            cell.addView(tvStart);
            cell.addView(tvEnd);
            timeColumn.addView(cell);

            FrameLayout lineRow = new FrameLayout(requireContext());
            lineRow.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, rowHeightPx));
            View divider = new View(requireContext());
            FrameLayout.LayoutParams dividerParams = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 1);
            dividerParams.gravity = Gravity.BOTTOM;
            divider.setLayoutParams(dividerParams);
            divider.setBackgroundColor(lineColor);
            lineRow.addView(divider);
            gridLines.addView(lineRow);
        }
    }

    private void loadWeekData() {
        if (courseManager == null || dayColumnsRow == null) {
            return;
        }
        long semesterId = courseManager.getDefaultSemesterId();
        CourseManager.SemesterInfo semesterInfo = courseManager.getSemesterInfo(semesterId);
        updateDayHeaders(semesterInfo.startDate);
        List<ScheduleEntry> all = courseManager.listAll(semesterId);
        List<List<ScheduleEntry>> byDay = new ArrayList<>();
        for (int d = 0; d <= DAY_COUNT; d++) {
            byDay.add(new ArrayList<>());
        }

        int weekTotal = 0;
        for (ScheduleEntry entry : all) {
            if (!entry.hasWeek(weekNumber)) {
                continue;
            }
            int day = entry.getDayOfWeek();
            if (day >= 1 && day <= DAY_COUNT) {
                byDay.get(day).add(entry);
                weekTotal++;
            }
        }

        tvWeekEmpty.setVisibility(weekTotal == 0 ? View.VISIBLE : View.GONE);
        // 等待布局完成后再取每列宽度，避免首次加载 getWidth() 为 0。
        dayColumnsRow.post(new Runnable() {
            @Override
            public void run() {
                if (!isAdded() || getView() == null) {
                    return;
                }
                for (int day = 1; day <= DAY_COUNT; day++) {
                    renderDayColumn(dayColumns[day], byDay.get(day));
                }
            }
        });
    }

    // 设置了第 1 周开学日期时，在星期栏显示对应日期并高亮今天。
    private void updateDayHeaders(String startDate) {
        if (dayHeaders[1] == null) {
            return;
        }
        int normalColor = MaterialColors.getColor(
                dayHeaders[1], com.google.android.material.R.attr.colorOnSurfaceVariant);
        int todayColor = MaterialColors.getColor(
                dayHeaders[1], androidx.appcompat.R.attr.colorPrimary);

        LocalDate start = null;
        if (startDate != null && !startDate.trim().isEmpty()) {
            try {
                start = LocalDate.parse(startDate.trim());
            } catch (DateTimeParseException e) {
                start = null;
            }
        }
        LocalDate today = LocalDate.now();
        for (int day = 1; day <= DAY_COUNT; day++) {
            TextView header = dayHeaders[day];
            if (start == null) {
                header.setText(DAY_SHORT_NAMES[day]);
                header.setTextColor(normalColor);
                header.setTypeface(Typeface.DEFAULT);
            } else {
                LocalDate colDate = start.plusDays((weekNumber - 1L) * 7L + (day - 1));
                header.setText(DAY_SHORT_NAMES[day] + "\n"
                        + colDate.getMonthValue() + "/" + colDate.getDayOfMonth());
                if (colDate.equals(today)) {
                    header.setTextColor(todayColor);
                    header.setTypeface(Typeface.DEFAULT_BOLD);
                } else {
                    header.setTextColor(normalColor);
                    header.setTypeface(Typeface.DEFAULT);
                }
            }
        }
    }

    private void renderDayColumn(FrameLayout column, List<ScheduleEntry> dayEntries) {
        column.removeAllViews();
        if (dayEntries.isEmpty()) {
            return;
        }
        int colWidth = column.getWidth();
        if (colWidth <= 0) {
            return;
        }

        for (ScheduleEntry entry : dayEntries) {
            int start = Math.max(1, Math.min(SECTION_COUNT, entry.getStartSection()));
            int end = Math.max(start, Math.min(SECTION_COUNT, entry.getEndSection()));

            int topPx = (start - 1) * rowHeightPx + cardGapPx;
            int heightPx = (end - start + 1) * rowHeightPx - cardGapPx * 2;
            int cardWidth = Math.max(1, colWidth - cardGapPx * 2);

            View card = buildCourseCard(entry);
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(cardWidth, heightPx);
            params.topMargin = topPx;
            params.leftMargin = cardGapPx;
            card.setLayoutParams(params);
            column.addView(card);
        }
    }

    // 卡片正面固定只显示 3 项：课程名 + 上课地点 + 教师名。
    private View buildCourseCard(ScheduleEntry entry) {
        MaterialCardView card = new MaterialCardView(requireContext());
        card.setRadius(dpToPx(8));
        card.setCardElevation(0f);
        card.setStrokeWidth(0);

        int colorIndex = (int) (Math.abs(entry.getCourseId()) % CARD_COLORS.length);
        card.setCardBackgroundColor(CARD_COLORS[colorIndex]);
        int textColor = CARD_TEXT_COLOR;

        LinearLayout content = new LinearLayout(requireContext());
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(3);
        content.setPadding(pad, pad, pad, pad);

        TextView tvName = new TextView(requireContext());
        tvName.setText(entry.getCourseName());
        tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tvName.setTextColor(textColor);
        tvName.setMaxLines(3);
        tvName.setEllipsize(TextUtils.TruncateAt.END);
        content.addView(tvName);

        String location = entry.getLocation().trim();
        if (!location.isEmpty()) {
            TextView tvLocation = new TextView(requireContext());
            tvLocation.setText(location);
            tvLocation.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
            tvLocation.setTextColor(textColor);
            tvLocation.setMaxLines(2);
            tvLocation.setEllipsize(TextUtils.TruncateAt.END);
            content.addView(tvLocation);
        }

        String teacher = entry.getTeacher().trim();
        if (!teacher.isEmpty()) {
            TextView tvTeacher = new TextView(requireContext());
            tvTeacher.setText(teacher);
            tvTeacher.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
            tvTeacher.setTextColor(textColor);
            tvTeacher.setMaxLines(1);
            tvTeacher.setEllipsize(TextUtils.TruncateAt.END);
            content.addView(tvTeacher);
        }

        card.addView(content);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCourseDetailDialog(entry);
            }
        });
        return card;
    }

    // 课程详情弹窗（必显 5 项 + 有值才显 4 项，共 9 项）。
    private void showCourseDetailDialog(ScheduleEntry entry) {
        StringBuilder message = new StringBuilder();
        message.append("时间：").append(entry.getDayText()).append(" ").append(entry.getTimeText());
        message.append("\n周次：").append(ScheduleEntry.formatWeeksText(entry.getWeeks()));

        String place = entry.getPlaceText();
        message.append("\n地点：").append(place.isEmpty() ? "未填写" : place);

        String teacher = entry.getTeacher().trim();
        message.append("\n教师：").append(teacher.isEmpty() ? "未填写" : teacher);

        if (!entry.getCredits().trim().isEmpty()) {
            message.append("\n学分：").append(entry.getCredits().trim());
        }
        if (!entry.getCourseNature().trim().isEmpty()) {
            message.append("\n性质：").append(entry.getCourseNature().trim());
        }
        if (!entry.getExamMode().trim().isEmpty()) {
            message.append("\n考核：").append(entry.getExamMode().trim());
        }
        if (!entry.getStudentCount().trim().isEmpty()) {
            message.append("\n人数：").append(entry.getStudentCount().trim());
        }

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(entry.getCourseName())
                .setMessage(message.toString())
                .setPositiveButton(R.string.dialog_edit, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Intent intent = new Intent(requireContext(), CourseEditActivity.class);
                        intent.putExtra(CourseEditActivity.EXTRA_SCHEDULE_ID, entry.getScheduleId());
                        startActivity(intent);
                    }
                })
                .setNegativeButton(R.string.dialog_delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        showDeleteConfirmDialog(entry);
                    }
                })
                .setNeutralButton(R.string.dialog_close, null)
                .show();
    }

    private void showDeleteConfirmDialog(ScheduleEntry entry) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_confirm_delete_title)
                .setMessage(getString(R.string.dialog_confirm_delete_message, entry.getCourseName()))
                .setPositiveButton(R.string.dialog_delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        courseManager.deleteSchedule(entry.getScheduleId());
                        Toast.makeText(requireContext(),
                                R.string.course_deleted, Toast.LENGTH_SHORT).show();
                        loadWeekData();
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}
