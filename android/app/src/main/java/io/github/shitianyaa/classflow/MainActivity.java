package io.github.shitianyaa.classflow;

import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.MenuItem;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationBarView;

public class MainActivity extends AppCompatActivity {

    public static final String PREFS_SETTINGS = "classflow_settings";
    public static final String KEY_THEME_MODE = "theme_mode";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        applySavedThemeMode();
        // 系统栏图标随浅色 / 深色主题自动切换黑 / 白。
        EdgeToEdge.enable(
                this,
                SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
                SystemBarStyle.auto(
                        EdgeToEdge.getDefaultLightScrim(),
                        EdgeToEdge.getDefaultDarkScrim()
                )
        );
        setContentView(R.layout.activity_main);

        // 底部导航自行处理系统导航栏，内容区只需避开顶部和两侧。
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.page_container), (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, 0);
            return insets;
        });

        BottomNavigationView navigation = findViewById(R.id.bottom_navigation);
        navigation.setOnItemSelectedListener(new NavigationBarView.OnItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                return showPage(item.getItemId());
            }
        });

        // 旋转屏幕后，FragmentManager 和底部导航会恢复原来的页面与选中项。
        if (savedInstanceState == null) {
            showPage(navigation.getSelectedItemId());
        }
    }

    private void applySavedThemeMode() {
        SharedPreferences prefs = getSharedPreferences(PREFS_SETTINGS, MODE_PRIVATE);
        int savedMode = prefs.getInt(KEY_THEME_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        if (AppCompatDelegate.getDefaultNightMode() != savedMode) {
            AppCompatDelegate.setDefaultNightMode(savedMode);
        }
    }

    private boolean showPage(int itemId) {
        Fragment page;
        if (itemId == R.id.nav_schedule) {
            page = new ScheduleFragment();
        } else if (itemId == R.id.nav_todo) {
            page = new TodoFragment();
        } else if (itemId == R.id.nav_news) {
            page = new NewsFragment();
        } else if (itemId == R.id.nav_mine) {
            page = new MineFragment();
        } else {
            return false;
        }

        getSupportFragmentManager().beginTransaction()
                .setReorderingAllowed(true)
                .replace(R.id.page_container, page)
                .commit();
        return true;
    }
}
