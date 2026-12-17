package io.github.shitianyaa.classflow;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

public class ScheduleFragment extends Fragment {

    private CourseManager courseManager;
    private ViewPager2 viewPager;
    private WeekPageAdapter pageAdapter;
    private TextView tvCurrentWeek;
    private Button btnPrevWeek;
    private Button btnNextWeek;
    private int weekCount = DBHelper.DEFAULT_WEEK_COUNT;

    public ScheduleFragment() {
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_schedule, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        courseManager = new CourseManager(requireContext());

        long semesterId = courseManager.getDefaultSemesterId();
        CourseManager.SemesterInfo semesterInfo = courseManager.getSemesterInfo(semesterId);
        weekCount = semesterInfo.weekCount;
        int initialWeek = ScheduleEntry.calculateCurrentWeek(semesterInfo.startDate, weekCount);
        int initialPosition = initialWeek - 1;

        tvCurrentWeek = view.findViewById(R.id.tv_current_week);
        btnPrevWeek = view.findViewById(R.id.btn_prev_week);
        btnNextWeek = view.findViewById(R.id.btn_next_week);
        FloatingActionButton addCourseButton = view.findViewById(R.id.fab_add_course);
        Button openBrowserButton = view.findViewById(R.id.btn_open_edu_browser);
        viewPager = view.findViewById(R.id.vp_weeks);

        pageAdapter = new WeekPageAdapter(this, weekCount);
        viewPager.setAdapter(pageAdapter);
        viewPager.setCurrentItem(initialPosition, false);
        updateWeekHeader(initialPosition);

        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updateWeekHeader(position);
            }
        });

        btnPrevWeek.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int current = viewPager.getCurrentItem();
                if (current > 0) {
                    viewPager.setCurrentItem(current - 1, true);
                }
            }
        });

        btnNextWeek.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int current = viewPager.getCurrentItem();
                if (current < weekCount - 1) {
                    viewPager.setCurrentItem(current + 1, true);
                }
            }
        });

        addCourseButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(requireContext(), CourseEditActivity.class);
                startActivity(intent);
            }
        });

        openBrowserButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(requireContext(), EduBrowserActivity.class);
                startActivity(intent);
            }
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (courseManager != null && pageAdapter != null && viewPager != null) {
            long semesterId = courseManager.getDefaultSemesterId();
            int latestCount = courseManager.getWeekCount(semesterId);
            if (latestCount != weekCount) {
                weekCount = latestCount;
                pageAdapter.setWeekCount(weekCount);
            }
            updateWeekHeader(viewPager.getCurrentItem());
        }
    }

    private void updateWeekHeader(int position) {
        int week = position + 1;
        tvCurrentWeek.setText(getString(R.string.week_title_format, week));
        btnPrevWeek.setEnabled(position > 0);
        btnNextWeek.setEnabled(position < weekCount - 1);
    }
}
