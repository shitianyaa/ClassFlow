package io.github.shitianyaa.classflow;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.ViewGroup;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

 extends AppCompatActivity {

    // 若实测入口地址不同，只改这一行。
    private static final String START_URL = "https://webvpn.swufe.edu.cn/";
    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // 当前仅支持浅色主题，显式使用浅色系统栏样式，避免系统深色模式下图标变白。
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

        webView = findViewById(R.id.edu_web_view);
        setupWebView();
        setupBackNavigation();

        if (savedInstanceState == null) {
            webView.loadUrl(START_URL);
        } else {
            webView.restoreState(savedInstanceState);
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        WebSettings settings = webView.getSettings();
        // 学校 WebVPN 和教务页面依赖 JS 与本地存储。不向网页暴露任何 Java 接口。
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);

        // 不设置 WebViewClient 的话，点击链接会跳去系统外部浏览器。
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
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
                // 只提示主页面加载失败，避免某个小图标加载失败就弹 Toast。
                if (request.isForMainFrame()) {
                    Toast.makeText(EduBrowserActivity.this,
                            R.string.edu_load_failed, Toast.LENGTH_SHORT).show();
                }
            }
            // 安全要求：不要重写 onReceivedSslError 去忽略证书错误。
        });
    }

    private void setupBackNavigation() {
        // 系统返回键：网页能后退就先网页后退，不能再退就关闭当前 Activity。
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

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    protected void onDestroy() {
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