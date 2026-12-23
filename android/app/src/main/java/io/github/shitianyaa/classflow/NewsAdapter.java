package io.github.shitianyaa.classflow;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.util.List;

public class NewsAdapter extends ArrayAdapter<NewsItem> {

    public NewsAdapter(@NonNull Context context, @NonNull List<NewsItem> items) {
        super(context, 0, items);
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        View row = convertView;
        if (row == null) {
            row = LayoutInflater.from(getContext())
                    .inflate(R.layout.item_news, parent, false);
        }

        NewsItem item = getItem(position);
        if (item == null) {
            return row;
        }

        TextView tvTitle = row.findViewById(R.id.tv_news_title);
        TextView tvSource = row.findViewById(R.id.tv_news_source);
        TextView tvDate = row.findViewById(R.id.tv_news_date);

        tvTitle.setText(item.title);
        tvSource.setText(item.source);
        tvDate.setText(item.date);

        boolean isJwc = NewsItem.SOURCE_JWC.equals(item.source);
        int textColorRes = isJwc ? R.color.news_tag_jwc_text : R.color.news_tag_youth_text;
        int bgColorRes = isJwc ? R.color.news_tag_jwc_bg : R.color.news_tag_youth_bg;
        tvSource.setTextColor(ContextCompat.getColor(getContext(), textColorRes));
        // 调用 mutate() 防止 ListView 复用行时不同来源的背景色互相串色。
        if (tvSource.getBackground() instanceof GradientDrawable) {
            GradientDrawable bg = (GradientDrawable) tvSource.getBackground().mutate();
            bg.setColor(ContextCompat.getColor(getContext(), bgColorRes));
        }
        return row;
    }
}
