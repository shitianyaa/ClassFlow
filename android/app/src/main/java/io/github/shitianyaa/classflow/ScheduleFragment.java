package io.github.shitianyaa.classflow;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class ScheduleFragment extends Fragment {

    private static final String TAG = "ScheduleFragment";
    private static final String HITOKOTO_URL = "https://v1.hitokoto.cn/?c=d&c=i&c=k&encode=json";
    private static final String PREFS_HITOKOTO = "classflow_hitokoto";
    private static final String KEY_HITOKOTO_DATE = "hitokoto_date";
    private static final String KEY_HITOKOTO_TEXT = "hitokoto_text";
    private static final int TIMEOUT_SECONDS = 8;
    private static final String[] WEEKDAY_NAMES = {
            "", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日"
    };
    private static final DateTimeFormatter TODAY_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy年M月d日");

    private CourseManager courseManager;
    private ViewPager2 viewPager;
    private WeekPageAdapter pageAdapter;
    private TextView tvCurrentWeek;
    private TextView tvTodayDate;
    private TextView tvBackToday;
    private TextView tvHitokoto;
    private Handler mainHandler;
    private OkHttpClient httpClient;
    private ExecutorService hitokotoExecutor;
    private int weekCount = DBHelper.DEFAULT_WEEK_COUNT;
    private int currentWeekIndex = 0;
    private boolean fetchingHitokoto = false;
    private boolean skipNextResumeRefresh = false;
    private CourseManager.SemesterInfo cachedSemesterInfo;
    private List<ScheduleEntry> cachedEntries = new ArrayList<>();
    private int dataVersion = 0;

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
        mainHandler = new Handler(Looper.getMainLooper());
        httpClient = new OkHttpClient.Builder()
                .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build();
        hitokotoExecutor = new ThreadPoolExecutor(
                1, 1,
                0L, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(2),
                new ThreadFactory() {
                    @Override
                    public Thread newThread(@NonNull Runnable r) {
                        Thread thread = new Thread(r, "schedule-hitokoto");
                        thread.setDaemon(true);
                        return thread;
                    }
                },
                new ThreadPoolExecutor.AbortPolicy()
        );

        // 冷启动时只读 1 次 SQLite 并放进内存，供全部周页面共用。
        refreshScheduleCache();
        skipNextResumeRefresh = true;
        weekCount = cachedSemesterInfo.weekCount;
        int initialWeek = ScheduleEntry.calculateCurrentWeek(
                cachedSemesterInfo.startDate, weekCount);
        currentWeekIndex = initialWeek - 1;

        tvCurrentWeek = view.findViewById(R.id.tv_current_week);
        tvTodayDate = view.findViewById(R.id.tv_today_date);
        tvBackToday = view.findViewById(R.id.tv_back_today);
        tvHitokoto = view.findViewById(R.id.tv_hitokoto);
        MaterialCardView hitokotoCard = view.findViewById(R.id.card_hitokoto);
        FloatingActionButton addCourseButton = view.findViewById(R.id.fab_add_course);
        Button openBrowserButton = view.findViewById(R.id.btn_open_edu_browser);
        viewPager = view.findViewById(R.id.vp_weeks);

        pageAdapter = new WeekPageAdapter(this, weekCount);
        viewPager.setAdapter(pageAdapter);
        // 预加载左右各 1 周，滑动切周时不用临时创建页面。
        viewPager.setOffscreenPageLimit(1);
        viewPager.setCurrentItem(currentWeekIndex, false);
        updateWeekHeader(currentWeekIndex);

        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                updateWeekHeader(position);
            }
        });

        // 翻到其他周时，点击左上角周次或「回到今天」可快速跳回本周。
        View.OnClickListener backTodayListener = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (viewPager != null && viewPager.getCurrentItem() != currentWeekIndex) {
                    viewPager.setCurrentItem(currentWeekIndex, true);
                }
            }
        };
        tvCurrentWeek.setOnClickListener(backTodayListener);
        tvBackToday.setOnClickListener(backTodayListener);

        hitokotoCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                loadHitokoto(true);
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

        initDailyHitokoto();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (skipNextResumeRefresh) {
            skipNextResumeRefresh = false;
            return;
        }
        if (courseManager != null && pageAdapter != null && viewPager != null) {
            onScheduleDataChanged();
        }
    }

    // 刷新内存课表副本（从编辑页 / 导入页 / 删除 / 切回本页时触发），并同步已创建的周页面。
    void onScheduleDataChanged() {
        if (courseManager == null) {
            return;
        }
        refreshScheduleCache();
        if (pageAdapter != null && cachedSemesterInfo.weekCount != weekCount) {
            weekCount = cachedSemesterInfo.weekCount;
            pageAdapter.setWeekCount(weekCount);
        }
        int currentWeek = ScheduleEntry.calculateCurrentWeek(
                cachedSemesterInfo.startDate, weekCount);
        currentWeekIndex = currentWeek - 1;
        if (viewPager != null) {
            updateWeekHeader(viewPager.getCurrentItem());
        }
        for (Fragment child : getChildFragmentManager().getFragments()) {
            if (child instanceof WeekScheduleFragment) {
                ((WeekScheduleFragment) child).loadWeekData();
            }
        }
    }

    CourseManager.SemesterInfo getCachedSemesterInfo() {
        if (cachedSemesterInfo == null && courseManager != null) {
            refreshScheduleCache();
        }
        return cachedSemesterInfo;
    }

    List<ScheduleEntry> getCachedEntries() {
        return cachedEntries;
    }

    int getDataVersion() {
        return dataVersion;
    }

    private void refreshScheduleCache() {
        long semesterId = courseManager.getDefaultSemesterId();
        cachedSemesterInfo = courseManager.getSemesterInfo(semesterId);
        cachedEntries = courseManager.listAll(semesterId);
        dataVersion++;
    }

    @Override
    public void onDestroyView() {
        fetchingHitokoto = false;
        if (mainHandler != null) {
            mainHandler.removeCallbacksAndMessages(null);
        }
        if (hitokotoExecutor != null) {
            hitokotoExecutor.shutdownNow();
        }
        tvCurrentWeek = null;
        tvTodayDate = null;
        tvBackToday = null;
        tvHitokoto = null;
        viewPager = null;
        super.onDestroyView();
    }

    private void updateWeekHeader(int position) {
        if (tvCurrentWeek == null || tvTodayDate == null) {
            return;
        }
        int week = position + 1;
        LocalDate today = LocalDate.now();
        String weekday = WEEKDAY_NAMES[today.getDayOfWeek().getValue()];
        tvCurrentWeek.setText(getString(R.string.week_header_format, week, weekday));
        tvTodayDate.setText(today.format(TODAY_FORMATTER));
        if (tvBackToday != null) {
            tvBackToday.setVisibility(position != currentWeekIndex ? View.VISIBLE : View.GONE);
        }
    }

    private void initDailyHitokoto() {
        if (!isAdded() || tvHitokoto == null) {
            return;
        }
        SharedPreferences prefs = requireContext().getSharedPreferences(
                PREFS_HITOKOTO, Context.MODE_PRIVATE);
        String cachedDate = prefs.getString(KEY_HITOKOTO_DATE, "");
        String cachedText = prefs.getString(KEY_HITOKOTO_TEXT, "");
        if (!cachedText.isEmpty()) {
            tvHitokoto.setText(cachedText);
        }
        String today = LocalDate.now().toString();
        if (!today.equals(cachedDate) || cachedText.isEmpty()) {
            loadHitokoto(false);
        }
    }

    private void loadHitokoto(boolean manualRefresh) {
        if (fetchingHitokoto || hitokotoExecutor == null || hitokotoExecutor.isShutdown()) {
            return;
        }
        fetchingHitokoto = true;
        hitokotoExecutor.execute(new Runnable() {
            @Override
            public void run() {
                String fetched = fetchHitokotoFromApi();
                if (mainHandler == null) {
                    return;
                }
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        fetchingHitokoto = false;
                        if (!isAdded() || getView() == null || tvHitokoto == null) {
                            return;
                        }
                        if (!fetched.isEmpty()) {
                            tvHitokoto.setText(fetched);
                            SharedPreferences prefs = requireContext().getSharedPreferences(
                                    PREFS_HITOKOTO, Context.MODE_PRIVATE);
                            prefs.edit()
                                    .putString(KEY_HITOKOTO_DATE, LocalDate.now().toString())
                                    .putString(KEY_HITOKOTO_TEXT, fetched)
                                    .apply();
                        } else if (manualRefresh) {
                            Toast.makeText(requireContext(),
                                    R.string.hitokoto_fetch_failed, Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        });
    }

    private String fetchHitokotoFromApi() {
        Request request = new Request.Builder()
                .url(HITOKOTO_URL)
                .header("User-Agent", "ClassFlow/1.0")
                .get()
                .build();
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                return "";
            }
            ResponseBody body = response.body();
            String bodyText = body == null ? "" : body.string();
            return parseHitokotoJson(bodyText);
        } catch (IOException e) {
            Log.w(TAG, "获取一言失败: " + e.getClass().getSimpleName());
            return "";
        }
    }

    private String parseHitokotoJson(String bodyText) {
        if (bodyText == null || bodyText.trim().isEmpty()) {
            return "";
        }
        try {
            JSONObject obj = new JSONObject(bodyText);
            String sentence = safeString(obj, "hitokoto");
            if (sentence.isEmpty()) {
                return "";
            }
            String who = safeString(obj, "from_who");
            String from = safeString(obj, "from");
            String attribution = !who.isEmpty() ? who : from;
            if (!attribution.isEmpty()) {
                return "「" + sentence + "」 —— " + attribution;
            }
            return "「" + sentence + "」";
        } catch (JSONException e) {
            Log.w(TAG, "解析一言 JSON 失败", e);
            return "";
        }
    }

    private String safeString(JSONObject obj, String key) {
        if (obj.isNull(key)) {
            return "";
        }
        return obj.optString(key, "").trim();
    }
}
