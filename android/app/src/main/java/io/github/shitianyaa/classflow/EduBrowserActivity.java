package io.github.shitianyaa.classflow;

import android.annotation.SuppressLint;
import android.content.DialogInterface;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class EduBrowserActivity extends AppCompatActivity {

    private static final String TAG = "EduBrowserActivity";
    // 不硬编码课表深链，避免未登录 302 丢路径或打断登录重定向。
    private static final String START_URL = "https://webvpn.swufe.edu.cn/";
    private static final String TIMETABLE_PATH_MARKER = "/kbcx/";
    private static final String TERM_API_FILE = "xskbcx_cxXsgrkb.html";
    private static final String READ_TERM_SCRIPT =
            "(function() {"
                    + "var xnmEl = document.getElementById('xnm');"
                    + "var xqmEl = document.getElementById('xqm');"
                    + "return JSON.stringify({xnm: xnmEl ? xnmEl.value : '', xqm: xqmEl ? xqmEl.value : ''});"
                    + "})()";
    private static final int PROGRESS_COMPLETE = 100;
    private static final int TIMEOUT_SECONDS = 15;

    private WebView webView;
    private LinearProgressIndicator progressIndicator;
    private CourseManager courseManager;
    private Handler mainHandler;
    private OkHttpClient httpClient;
    private ExecutorService importExecutor;
    private boolean importing = false;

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
        setContentView(R.layout.activity_edu_browser);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.browser_root), (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
            return insets;
        });

        courseManager = new CourseManager(this);
        mainHandler = new Handler(Looper.getMainLooper());
        httpClient = new OkHttpClient.Builder()
                .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build();
        importExecutor = new ThreadPoolExecutor(
                1, 1,
                0L, TimeUnit.MILLISECONDS,
                new LinkedBlockingQueue<>(2),
                new ThreadFactory() {
                    @Override
                    public Thread newThread(@NonNull Runnable r) {
                        Thread thread = new Thread(r, "edu-schedule-import");
                        thread.setDaemon(true);
                        return thread;
                    }
                },
                new ThreadPoolExecutor.AbortPolicy()
        );

        MaterialToolbar toolbar = findViewById(R.id.browser_toolbar);
        progressIndicator = findViewById(R.id.browser_progress);
        webView = findViewById(R.id.edu_web_view);
        setupToolbar(toolbar);
        setupWebView();
        setupBackNavigation();

        if (savedInstanceState == null) {
            webView.loadUrl(START_URL);
        } else {
            webView.restoreState(savedInstanceState);
        }
    }

    private void setupToolbar(MaterialToolbar toolbar) {
        toolbar.setOnMenuItemClickListener(new Toolbar.OnMenuItemClickListener() {
            @Override
            public boolean onMenuItemClick(MenuItem item) {
                int itemId = item.getItemId();
                if (itemId == R.id.action_refresh) {
                    webView.reload();
                    return true;
                }
                if (itemId == R.id.action_import_schedule) {
                    startImportFlow();
                    return true;
                }
                return false;
            }
        });
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String scheme = request.getUrl().getScheme();
                if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
                    return false;
                }
                Toast.makeText(EduBrowserActivity.this,
                        R.string.edu_unsupported_link, Toast.LENGTH_SHORT).show();
                return true;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                if (request.isForMainFrame()) {
                    Toast.makeText(EduBrowserActivity.this,
                            R.string.edu_load_failed, Toast.LENGTH_SHORT).show();
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress >= PROGRESS_COMPLETE) {
                    progressIndicator.setVisibility(View.GONE);
                } else {
                    progressIndicator.setVisibility(View.VISIBLE);
                    progressIndicator.setProgress(newProgress);
                }
            }
        });
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    private void startImportFlow() {
        if (importing) {
            return;
        }
        String currentUrl = webView.getUrl();
        if (currentUrl == null || !currentUrl.contains(TIMETABLE_PATH_MARKER)) {
            Toast.makeText(this, R.string.edu_import_wrong_page, Toast.LENGTH_SHORT).show();
            return;
        }

        // 从当前课表页读取学年(xnm)和学期(xqm)。
        webView.evaluateJavascript(READ_TERM_SCRIPT, new ValueCallback<String>() {
            @Override
            public void onReceiveValue(String rawResult) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                String xnm = "";
                String xqm = "";
                if (rawResult != null && !"null".equals(rawResult)) {
                    try {
                        Object decoded = new JSONTokener(rawResult).nextValue();
                        if (decoded instanceof String) {
                            JSONObject termObj = new JSONObject((String) decoded);
                            xnm = termObj.optString("xnm", "").trim();
                            xqm = termObj.optString("xqm", "").trim();
                        }
                    } catch (JSONException e) {
                        Log.w(TAG, "读取学期参数失败", e);
                    }
                }
                if (!xnm.matches("\\d{4}") || !isValidTermCode(xqm)) {
                    Toast.makeText(EduBrowserActivity.this,
                            R.string.edu_import_term_unknown, Toast.LENGTH_SHORT).show();
                    return;
                }
                fetchScheduleJson(currentUrl, xnm, xqm);
            }
        });
    }

    private void fetchScheduleJson(String currentUrl, String xnm, String xqm) {
        int markerIndex = currentUrl.indexOf(TIMETABLE_PATH_MARKER);
        String baseUrl = currentUrl.substring(0, markerIndex + TIMETABLE_PATH_MARKER.length());
        String apiUrl = baseUrl + TERM_API_FILE + "?gnmkdm=N2151&xnm=" + xnm
                + "&xqm=" + xqm + "&kzlx=ck";

        // Cookie 仅在内存里放进请求头，不打日志、不写文件。
        String cookie = CookieManager.getInstance().getCookie(apiUrl);
        if (cookie == null || cookie.trim().isEmpty()) {
            cookie = CookieManager.getInstance().getCookie(currentUrl);
        }
        if (cookie == null || cookie.trim().isEmpty()) {
            Toast.makeText(this, R.string.edu_import_failed, Toast.LENGTH_SHORT).show();
            return;
        }

        final String finalCookie = cookie;
        final String semesterName = formatSemesterName(xnm, xqm);
        importing = true;
        Toast.makeText(this, R.string.edu_import_loading, Toast.LENGTH_SHORT).show();

        importExecutor.execute(new Runnable() {
            @Override
            public void run() {
                runImportRequest(apiUrl, finalCookie, semesterName);
            }
        });
    }

    private void runImportRequest(String apiUrl, String cookie, String semesterName) {
        Request request = new Request.Builder()
                .url(apiUrl)
                .header("Cookie", cookie)
                .get()
                .build();

        String errorMsg = "";
        EduScheduleParser.ParseResult result = null;
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                errorMsg = getString(R.string.edu_import_failed);
            } else {
                ResponseBody body = response.body();
                String bodyText = body == null ? "" : body.string();
                result = EduScheduleParser.parse(bodyText);
                if (!result.isSuccess()) {
                    errorMsg = result.errorMessage;
                }
            }
        } catch (IOException e) {
            Log.w(TAG, "获取课表失败: " + e.getClass().getSimpleName());
            errorMsg = getString(R.string.edu_import_failed);
        }

        final String finalError = errorMsg;
        final EduScheduleParser.ParseResult finalResult = result;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                importing = false;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (!finalError.isEmpty() || finalResult == null) {
                    Toast.makeText(EduBrowserActivity.this, finalError, Toast.LENGTH_LONG).show();
                    return;
                }
                showImportConfirmDialog(semesterName, finalResult);
            }
        });
    }

    private void showImportConfirmDialog(String semesterName,
                                         EduScheduleParser.ParseResult result) {
        long semesterId = courseManager.getDefaultSemesterId();
        boolean hasExisting = !courseManager.listAll(semesterId).isEmpty();

        StringBuilder msg = new StringBuilder();
        msg.append("目标学期：").append(semesterName);
        msg.append("\n解析结果：").append(result.courseCount).append(" 门课程，")
                .append(result.entries.size()).append(" 条上课安排");
        if (result.hasSjkList) {
            msg.append("\n\n提示：检测到实践课（sjkList），暂未自动导入。");
        }
        if (hasExisting) {
            msg.append("\n\n注意：确认导入将替换当前学期的全部已有课程。");
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.edu_import_confirm_title)
                .setMessage(msg.toString())
                .setPositiveButton(R.string.edu_import_confirm_action, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        courseManager.replaceSemesterSchedules(semesterId, semesterName, result.entries);
                        Toast.makeText(EduBrowserActivity.this,
                                getString(R.string.edu_import_done,
                                        result.courseCount, result.entries.size()),
                                Toast.LENGTH_SHORT).show();
                        finish();
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private boolean isValidTermCode(String xqm) {
        return "3".equals(xqm) || "12".equals(xqm) || "16".equals(xqm);
    }

    private String formatSemesterName(String xnm, String xqm) {
        int startYear = Integer.parseInt(xnm);
        String termLabel;
        if ("3".equals(xqm)) {
            termLabel = "第1学期";
        } else if ("12".equals(xqm)) {
            termLabel = "第2学期";
        } else {
            termLabel = "第3学期";
        }
        return startYear + "-" + (startYear + 1) + " " + termLabel;
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    protected void onDestroy() {
        if (importExecutor != null) {
            importExecutor.shutdownNow();
        }
        if (mainHandler != null) {
            mainHandler.removeCallbacksAndMessages(null);
        }
        if (webView != null) {
            webView.stopLoading();
            if (webView.getParent() instanceof ViewGroup) {
                ((ViewGroup) webView.getParent()).removeView(webView);
            }
            webView.destroy();
        }
        super.onDestroy();
    }
}
