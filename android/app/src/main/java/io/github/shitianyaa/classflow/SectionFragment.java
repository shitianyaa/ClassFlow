package io.github.shitianyaa.classflow;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;

// 四个栏目共用标题和空状态。各子类保留公开无参构造，供系统重建页面。
public abstract class SectionFragment extends Fragment {
    private final int title;
    private final int icon;
    private final int heading;
    private final int description;

    protected SectionFragment(@StringRes int title, @DrawableRes int icon,
                              @StringRes int heading, @StringRes int description) {
        super(R.layout.fragment_section);
        this.title = title;
        this.icon = icon;
        this.heading = heading;
        this.description = description;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        TextView pageTitle = view.findViewById(R.id.page_title);
        ImageView pageIcon = view.findViewById(R.id.page_icon);
        TextView message = view.findViewById(R.id.page_heading);
        TextView detail = view.findViewById(R.id.page_description);
        pageTitle.setText(title);
        pageIcon.setImageResource(icon);
        message.setText(heading);
        detail.setText(description);
    }
}
