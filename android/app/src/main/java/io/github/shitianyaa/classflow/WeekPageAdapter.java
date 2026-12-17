package io.github.shitianyaa.classflow;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;

// 对应课件 10 / week07 MyPageAdapter：position 0..N-1 对应第 1..N 教学周。
public class WeekPageAdapter extends FragmentStateAdapter {

    private int weekCount;

    public WeekPageAdapter(@NonNull Fragment fragment, int weekCount) {
        super(fragment);
        this.weekCount = weekCount > 0 ? weekCount : DBHelper.DEFAULT_WEEK_COUNT;
    }

    @NonNull
    @Override
    public Fragment createFragment(int position) {
        return WeekScheduleFragment.newInstance(position + 1);
    }

    @Override
    public int getItemCount() {
        return weekCount;
    }

    public void setWeekCount(int weekCount) {
        int safeCount = weekCount > 0 ? weekCount : DBHelper.DEFAULT_WEEK_COUNT;
        if (this.weekCount != safeCount) {
            this.weekCount = safeCount;
            notifyDataSetChanged();
        }
    }
}
