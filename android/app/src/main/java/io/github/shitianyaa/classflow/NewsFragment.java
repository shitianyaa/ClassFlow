package io.github.shitianyaa.classflow;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

// 对应课件 05 / 07（week07 WebMapThread + MyAdapter）：子线程 Jsoup 抓教务处与校团委通知，Handler 回主线程刷新。
public class NewsFragment extends Fragment {

    private static final String TAG = "NewsFragment";
    private static final String JWC_URL = "https://jwc.swufe.edu.cn/";
    private static final String YOUTH_URL = "https://youth.swufe.edu.cn/index/tzgg.htm";
    private static final int TIMEOUT_MS = 12000;
    private static final List<NewsItem> CACHED_NEWS = new ArrayList<>();

    private Button btnRefresh;
    private View layoutNewsState;
    private ProgressBar pbNewsLoading;
    private TextView tvNewsState;
    private Button btnRetryNews;
    private NewsAdapter adapter;
    private final List<NewsItem> newsList = new ArrayList<>();
    private ExecutorService newsExecutor;
    private Handler mainHandler;

    public NewsFragment() {
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_news, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        mainHandler = new Handler(Looper.getMainLooper());
        newsExecutor = new ThreadPoolExecutor(
                1, 1,
                0L, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(2),
                new ThreadFactory() {
                    @Override
                    public Thread newThread(@NonNull Runnable r) {
                        Thread thread = new Thread(r, "news-fetch");
                        thread.setDaemon(true);
                        return thread;
                    }
                },
                new ThreadPoolExecutor.AbortPolicy()
        );

        btnRefresh = view.findViewById(R.id.btn_refresh_news);
        ListView listView = view.findViewById(R.id.lv_news);
        layoutNewsState = view.findViewById(R.id.layout_news_state);
        pbNewsLoading = view.findViewById(R.id.pb_news_loading);
        tvNewsState = view.findViewById(R.id.tv_news_state);
        btnRetryNews = view.findViewById(R.id.btn_retry_news);

        adapter = new NewsAdapter(requireContext(), newsList);
        listView.setAdapter(adapter);

        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fetchNews();
            }
        });

        btnRetryNews.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fetchNews();
            }
        });

        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View row, int position, long id) {
                NewsItem item = adapter.getItem(position);
                if (item == null || item.url.isEmpty()) {
                    return;
                }
                if (!item.url.startsWith("http://") && !item.url.startsWith("https://")) {
                    return;
                }
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(item.url));
                    startActivity(intent);
                } catch (ActivityNotFoundException e) {
                    Log.w(TAG, "未找到可打开网页的应用", e);
                    Toast.makeText(requireContext(),
                            R.string.news_open_failed, Toast.LENGTH_SHORT).show();
                }
            }
        });

        if (!CACHED_NEWS.isEmpty()) {
            newsList.clear();
            newsList.addAll(CACHED_NEWS);
            adapter.notifyDataSetChanged();
            showContentState();
        } else {
            fetchNews();
        }
    }

    private void showLoadingState() {
        if (newsList.isEmpty()) {
            layoutNewsState.setVisibility(View.VISIBLE);
            pbNewsLoading.setVisibility(View.VISIBLE);
            tvNewsState.setText(R.string.news_loading);
            btnRetryNews.setVisibility(View.GONE);
        }
    }

    private void showErrorState() {
        if (newsList.isEmpty()) {
            layoutNewsState.setVisibility(View.VISIBLE);
            pbNewsLoading.setVisibility(View.GONE);
            tvNewsState.setText(R.string.news_fetch_failed);
            btnRetryNews.setVisibility(View.VISIBLE);
        }
    }

    private void showContentState() {
        layoutNewsState.setVisibility(View.GONE);
        pbNewsLoading.setVisibility(View.GONE);
        btnRetryNews.setVisibility(View.GONE);
    }

    private void fetchNews() {
        btnRefresh.setEnabled(false);
        showLoadingState();
        newsExecutor.execute(new Runnable() {
            @Override
            public void run() {
                List<NewsItem> fetched = new ArrayList<>();
                // 两个站点分开 try/catch：单个站点暂时打不开时，另一站的通知仍可正常显示。
                fetched.addAll(fetchJwc());
                fetched.addAll(fetchYouth());

                // 统一成 YYYY-MM-DD 后按字符串倒序排，最新通知自动排最前，旧置顶沉底。
                Collections.sort(fetched, new Comparator<NewsItem>() {
                    @Override
                    public int compare(NewsItem a, NewsItem b) {
                        return b.date.compareTo(a.date);
                    }
                });

                final boolean finalOk = !fetched.isEmpty();
                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        if (!isAdded() || getView() == null) {
                            return;
                        }
                        btnRefresh.setEnabled(true);
                        if (!finalOk) {
                            showErrorState();
                            Toast.makeText(requireContext(),
                                    R.string.news_fetch_failed, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        CACHED_NEWS.clear();
                        CACHED_NEWS.addAll(fetched);
                        newsList.clear();
                        newsList.addAll(fetched);
                        adapter.notifyDataSetChanged();
                        showContentState();
                    }
                });
            }
        });
    }

    // 抓取教务处首页通知（div.main_news_tab_list），优先读 a[title] 拿完整未截断标题。
    private List<NewsItem> fetchJwc() {
        List<NewsItem> list = new ArrayList<>();
        try {
            Document doc = Jsoup.connect(JWC_URL).timeout(TIMEOUT_MS).get();
            Elements blocks = doc.select("div.main_news_tab_list");
            for (Element block : blocks) {
                Element linkEl = block.selectFirst("a");
                if (linkEl == null) {
                    continue;
                }
                String title = linkEl.attr("title").trim();
                if (title.isEmpty()) {
                    title = linkEl.text().trim();
                }
                String link = linkEl.absUrl("href").trim();
                Element dateEl = block.selectFirst("div.main_news_time");
                String date = dateEl == null ? "" : dateEl.text().trim().replace("/", "-");
                if (!title.isEmpty() && !link.isEmpty()) {
                    list.add(new NewsItem(title, date, link, NewsItem.SOURCE_JWC));
                }
            }
        } catch (IOException e) {
            Log.w(TAG, "抓取教务处通知失败: " + e.getClass().getSimpleName());
        }
        return list;
    }

    // 抓取校团委通知公告（div.list-r-con ul.fr li），日期由 div.time 里的年月(span)和日(p)拼成。
    private List<NewsItem> fetchYouth() {
        List<NewsItem> list = new ArrayList<>();
        try {
            Document doc = Jsoup.connect(YOUTH_URL).timeout(TIMEOUT_MS).get();
            Elements rows = doc.select("div.list-r-con ul.fr li");
            for (Element li : rows) {
                Element linkEl = li.selectFirst("a");
                if (linkEl == null) {
                    continue;
                }
                String title = linkEl.attr("title").trim();
                if (title.isEmpty()) {
                    title = linkEl.text().trim();
                }
                String link = linkEl.absUrl("href").trim();
                Element dayEl = li.selectFirst("div.time p");
                Element ymEl = li.selectFirst("div.time span");
                String date = "";
                if (ymEl != null && dayEl != null) {
                    String ym = ymEl.text().trim();
                    String day = dayEl.text().trim();
                    if (day.length() == 1) {
                        day = "0" + day;
                    }
                    if (!ym.isEmpty() && !day.isEmpty()) {
                        date = ym + "-" + day;
                    }
                }
                if (!title.isEmpty() && !link.isEmpty()) {
                    list.add(new NewsItem(title, date, link, NewsItem.SOURCE_YOUTH));
                }
            }
        } catch (IOException e) {
            Log.w(TAG, "抓取校团委通知失败: " + e.getClass().getSimpleName());
        }
        return list;
    }

    @Override
    public void onDestroyView() {
        if (newsExecutor != null) {
            newsExecutor.shutdownNow();
        }
        if (mainHandler != null) {
            mainHandler.removeCallbacksAndMessages(null);
        }
        super.onDestroyView();
    }
}
