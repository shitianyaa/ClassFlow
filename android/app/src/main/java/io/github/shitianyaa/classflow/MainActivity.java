package io.github.shitianyaa.classflow;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        // 底部导航自行处理系统导航栏，内容区只需避开顶部和两侧。
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.page_container), (view, insets) -> {
            Insets safe = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(safe.left, safe.top, safe.right, 0);
            return insets;
        });

        BottomNavigationView navigation = findViewById(R.id.bottom_navigation);
        navigation.setOnItemSelectedListener(item -> showPage(item.getItemId()));

        // 旋转屏幕后，FragmentManager 和底部导航会恢复原来的页面与选中项。
        if (savedInstanceState == null) {
            showPage(navigation.getSelectedItemId());
        }
    }

    private boolean showPage(int itemId) {
        Fragment page;
        if (itemId == R.id.nav_schedule) {
            page = new ScheduleFragment();
        } else if (itemId == R.id.nav_classroom) {
            page = new ClassroomFragment();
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
