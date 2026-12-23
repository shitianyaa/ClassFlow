package io.github.shitianyaa.classflow;

import android.content.Context;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.color.MaterialColors;

import java.util.List;

public class TodoAdapter extends ArrayAdapter<TodoItem> {

    public interface OnToggleListener {
        void onToggle(TodoItem item, boolean done);
    }

    private final OnToggleListener toggleListener;

    public TodoAdapter(@NonNull Context context,
                       @NonNull List<TodoItem> items,
                       @NonNull OnToggleListener toggleListener) {
        super(context, 0, items);
        this.toggleListener = toggleListener;
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        View row = convertView;
        if (row == null) {
            row = LayoutInflater.from(getContext())
                    .inflate(R.layout.item_todo, parent, false);
        }

        TodoItem item = getItem(position);
        if (item == null) {
            return row;
        }

        CheckBox cbDone = row.findViewById(R.id.cb_todo_done);
        TextView tvContent = row.findViewById(R.id.tv_todo_content);

        cbDone.setChecked(item.done);
        tvContent.setText(item.content);
        if (item.done) {
            tvContent.setPaintFlags(tvContent.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            tvContent.setTextColor(MaterialColors.getColor(
                    tvContent, com.google.android.material.R.attr.colorOnSurfaceVariant));
        } else {
            tvContent.setPaintFlags(tvContent.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            tvContent.setTextColor(MaterialColors.getColor(
                    tvContent, com.google.android.material.R.attr.colorOnSurface));
        }

        // 用 OnClickListener 仅在用户点击方块时触发，避免 ListView 复用时 setChecked 误触发。
        cbDone.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleListener.onToggle(item, cbDone.isChecked());
            }
        });
        return row;
    }
}
