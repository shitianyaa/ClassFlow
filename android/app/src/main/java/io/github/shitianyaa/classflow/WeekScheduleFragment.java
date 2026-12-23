package io.github.shitianyaa.classflow;

import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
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
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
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
    private static final int ROW_HEIGHT_DP = 64;
    private static final int CARD_GAP_DP = 3;
    private static final int SECTION_SPLIT_MORNING = 4;
    private static final int SECTION_SPLIT_AFTERNOON = 9;
    private static final int DIVIDER_ALPHA = 70;
    private static final String[] DAY_SHORT_NAMES = {"", "一", "二", "三", "四", "五", "六", "日"};
    // 6 个课程卡片颜色资源（浅色 100 色系 / 深色暗底，自动随主题切换）。
    private static final int[] CARD_COLOR_RES_IDS = {
            R.color.course_card_1,
            R.color.course_card_2,
            R.color.course_card_3,
            R.color.course_card_4,
            R.color.course_card_5,
            R.color.course_card_6
    };

    private int weekNumber = 1;
    private int rowHeightPx;
    private int cardGapPx;
    private int lastRenderedVersion = -1;
    private CourseManager courseManager;
    private LinearLayout dayColumnsRow;
    private TextView tvWeekEmpty;
    private TextView tvMonthHeader;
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
        tvMonthHeader = view.findViewById(R.id.tv_month_header);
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
        // 视图创建时就提前画好本周（包含预加载的左右周），滑动时无需再等 onResume。
        loadWeekData();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadWeekData();
    }

    @Override
    public void onDestroyView() {
        lastRenderedVersion = -1;
        dayColumnsRow = null;
        tvWeekEmpty = null;
        tvMonthHeader = null;
        super.onDestroyView();
    }

    private void buildTimeColumnAndGridLines(LinearLayout timeColumn, LinearLayout gridLines) {
        timeColumn.removeAllViews();
        gridLines.removeAllViews();
        int rawLineColor = MaterialColors.getColor(
                timeColumn, com.google.android.material.R.attr.colorOutlineVariant);
        int softLineColor = Color.argb(
                DIVIDER_ALPHA,
                Color.red(rawLineColor),
                Color.green(rawLineColor),
                Color.blue(rawLineColor));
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
            tvEnd.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f);
            tvEnd.setTextColor(subTextColor);
            tvEnd.setAlpha(0.65f);
            tvEnd.setGravity(Gravity.CENTER);

            cell.addView(tvNum);
            cell.addView(tvStart);
            cell.addView(tvEnd);
            timeColumn.addView(cell);

            FrameLayout lineRow = new FrameLayout(requireContext());
            lineRow.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, rowHeightPx));
            // 仅在午休（第 4 节后）和晚饭（第 9 节后）保留两条淡分隔线，避免满屏横线。
            if (section == SECTION_SPLIT_MORNING || section == SECTION_SPLIT_AFTERNOON) {
                View divider = new View(requireContext());
                FrameLayout.LayoutParams dividerParams = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, 1);
                dividerParams.gravity = Gravity.BOTTOM;
                divider.setLayoutParams(dividerParams);
                divider.setBackgroundColor(softLineColor);
                lineRow.addView(divider);
            }
            gridLines.addView(lineRow);
        }
    }

    void loadWeekData() {
        if (courseManager == null || dayColumnsRow == null || !isAdded()) {
            return;
        }
        Fragment parent = getParentFragment();
        ScheduleFragment scheduleParent =
                parent instanceof ScheduleFragment ? (ScheduleFragment) parent : null;
        int currentVersion = scheduleParent != null ? scheduleParent.getDataVersion() : -1;
        // 数据版本没变就不重复查库、也不清空重画，滑走滑回来零闪烁。
        if (currentVersion >= 0 && currentVersion == lastRenderedVersion) {
            return;
        }

        CourseManager.SemesterInfo semesterInfo;
        List<ScheduleEntry> all;
        if (scheduleParent != null) {
            semesterInfo = scheduleParent.getCachedSemesterInfo();
            all = scheduleParent.getCachedEntries();
        } else {
            long semesterId = courseManager.getDefaultSemesterId();
            semesterInfo = courseManager.getSemesterInfo(semesterId);
            all = courseManager.listAll(semesterId);
        }

        updateDayHeaders(semesterInfo.startDate);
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
        // 宽度已就绪时直接同步绘制，避免套 post() 延后一帧闪白。
        if (dayColumnsRow.getWidth() > 0) {
            for (int day = 1; day <= DAY_COUNT; day++) {
                renderDayColumn(dayColumns[day], byDay.get(day));
            }
            lastRenderedVersion = currentVersion;
        } else {
            dayColumnsRow.post(new Runnable() {
                @Override
                public void run() {
                    if (!isAdded() || getView() == null || dayColumnsRow == null) {
                        return;
                    }
                    if (dayColumnsRow.getWidth() <= 0) {
                        return;
                    }
                    for (int day = 1; day <= DAY_COUNT; day++) {
                        renderDayColumn(dayColumns[day], byDay.get(day));
                    }
                    lastRenderedVersion = currentVersion;
                }
            });
        }
    }

    // 左上角显示本周月份，星期栏去掉重复月份前缀，今天用圆角淡色底托高亮。
    private void updateDayHeaders(String startDate) {
        if (dayHeaders[1] == null) {
            return;
        }
        int normalColor = MaterialColors.getColor(
                dayHeaders[1], com.google.android.material.R.attr.colorOnSurfaceVariant);
        int todayBgColor = MaterialColors.getColor(
                dayHeaders[1], com.google.android.material.R.attr.colorPrimaryContainer);
        int todayTextColor = MaterialColors.getColor(
                dayHeaders[1], com.google.android.material.R.attr.colorOnPrimaryContainer);

        LocalDate start = null;
        if (startDate != null && !startDate.trim().isEmpty()) {
            try {
                start = LocalDate.parse(startDate.trim());
            } catch (DateTimeParseException e) {
                start = null;
            }
        }
        if (tvMonthHeader != null) {
            if (start == null) {
                tvMonthHeader.setText("");
            } else {
                LocalDate monday = start.plusDays((weekNumber - 1L) * 7L);
                tvMonthHeader.setText(monday.getMonthValue() + "\n月");
            }
        }

        LocalDate today = LocalDate.now();
        int weekMonth = start == null ? -1 : start.plusDays((weekNumber - 1L) * 7L).getMonthValue();
        for (int day = 1; day <= DAY_COUNT; day++) {
            TextView header = dayHeaders[day];
            boolean isWeekend = (day >= 6);
            if (start == null) {
                header.setText(DAY_SHORT_NAMES[day]);
                header.setTextColor(normalColor);
                header.setTypeface(Typeface.DEFAULT);
                header.setBackground(null);
                header.setAlpha(isWeekend ? 0.65f : 1f);
            } else {
                LocalDate colDate = start.plusDays((weekNumber - 1L) * 7L + (day - 1));
                String dateLabel = (colDate.getDayOfMonth() == 1 && colDate.getMonthValue() != weekMonth)
                        ? colDate.getMonthValue() + "/1"
                        : String.valueOf(colDate.getDayOfMonth());
                header.setText(DAY_SHORT_NAMES[day] + "\n" + dateLabel);
                if (colDate.equals(today)) {
                    GradientDrawable bg = new GradientDrawable();
                    bg.setColor(todayBgColor);
                    bg.setCornerRadius(dpToPx(10));
                    header.setBackground(bg);
                    header.setTextColor(todayTextColor);
                    header.setTypeface(Typeface.DEFAULT_BOLD);
                    header.setAlpha(1f);
                } else {
                    header.setBackground(null);
                    header.setTextColor(normalColor);
                    header.setTypeface(Typeface.DEFAULT);
                    header.setAlpha(isWeekend ? 0.65f : 1f);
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
        card.setRadius(dpToPx(10));
        card.setCardElevation(0f);
        card.setStrokeWidth(0);

        int colorIndex = (int) (Math.abs(entry.getCourseId()) % CARD_COLOR_RES_IDS.length);
        card.setCardBackgroundColor(ContextCompat.getColor(requireContext(), CARD_COLOR_RES_IDS[colorIndex]));
        int cardTextColor = ContextCompat.getColor(requireContext(), R.color.course_card_text);
        int cardSubTextColor = ContextCompat.getColor(requireContext(), R.color.course_card_sub_text);

        LinearLayout content = new LinearLayout(requireContext());
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(4);
        content.setPadding(pad, pad, pad, pad);

        TextView tvName = new TextView(requireContext());
        tvName.setText(entry.getCourseName());
        tvName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tvName.setTypeface(Typeface.DEFAULT_BOLD);
        tvName.setTextColor(cardTextColor);
        tvName.setMaxLines(3);
        tvName.setEllipsize(TextUtils.TruncateAt.END);
        content.addView(tvName);

        String location = entry.getLocation().trim();
        if (!location.isEmpty()) {
            TextView tvLocation = new TextView(requireContext());
            tvLocation.setText(location);
            tvLocation.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            tvLocation.setTypeface(Typeface.DEFAULT_BOLD);
            tvLocation.setTextColor(cardSubTextColor);
            tvLocation.setMaxLines(2);
            tvLocation.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams locParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            locParams.topMargin = dpToPx(2);
            tvLocation.setLayoutParams(locParams);
            content.addView(tvLocation);
        }

        String teacher = entry.getTeacher().trim();
        if (!teacher.isEmpty()) {
            TextView tvTeacher = new TextView(requireContext());
            tvTeacher.setText(teacher);
            tvTeacher.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            tvTeacher.setTypeface(Typeface.DEFAULT_BOLD);
            tvTeacher.setTextColor(cardSubTextColor);
            tvTeacher.setMaxLines(1);
            tvTeacher.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams teacherParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            teacherParams.topMargin = dpToPx(1);
            tvTeacher.setLayoutParams(teacherParams);
            content.addView(tvTeacher);
        }

        card.addView(content);
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showCourseDetailDialog(entry);
            }
        });
        card.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                showCourseActionDialog(entry);
                return true;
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

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(entry.getCourseName())
                .setMessage(message.toString())
                .create();
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();

        // 点击弹窗内部任意区域（标题/正文/留白）同样关闭，配合框外蒙层实现点击任意位置退出。
        View.OnClickListener dismissListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        };
        View parentPanel = dialog.findViewById(androidx.appcompat.R.id.parentPanel);
        if (parentPanel != null) {
            parentPanel.setOnClickListener(dismissListener);
        }
        View messageView = dialog.findViewById(android.R.id.message);
        if (messageView != null) {
            messageView.setOnClickListener(dismissListener);
        }
    }

    // 长按课程卡片弹出紧凑操作框（课程标题 + 时间地点 + 并排编辑/删除按钮）。
    private void showCourseActionDialog(ScheduleEntry entry) {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_course_actions, null, false);
        TextView tvTitle = dialogView.findViewById(R.id.tv_action_course_title);
        TextView tvMeta = dialogView.findViewById(R.id.tv_action_course_meta);
        View btnEdit = dialogView.findViewById(R.id.btn_action_edit);
        View btnDelete = dialogView.findViewById(R.id.btn_action_delete);

        tvTitle.setText(entry.getCourseName());
        String place = entry.getPlaceText();
        String meta = entry.getDayText() + " " + entry.getTimeText();
        if (!place.isEmpty()) {
            meta = meta + " · " + place;
        }
        tvMeta.setText(meta);

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setView(dialogView)
                .create();
        dialog.setCanceledOnTouchOutside(true);

        btnEdit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                Intent intent = new Intent(requireContext(), CourseEditActivity.class);
                intent.putExtra(CourseEditActivity.EXTRA_SCHEDULE_ID, entry.getScheduleId());
                startActivity(intent);
            }
        });
        btnDelete.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showDeleteConfirmDialog(entry);
            }
        });
        dialog.show();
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
                        Fragment parent = getParentFragment();
                        if (parent instanceof ScheduleFragment) {
                            ((ScheduleFragment) parent).onScheduleDataChanged();
                        } else {
                            loadWeekData();
                        }
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}
