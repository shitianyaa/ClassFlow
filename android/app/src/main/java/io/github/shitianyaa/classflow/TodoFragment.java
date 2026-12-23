package io.github.shitianyaa.classflow;

import android.content.DialogInterface;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.List;

public class TodoFragment extends Fragment {

    private TodoManager todoManager;
    private TodoAdapter adapter;
    private Button btnClearDone;
    private final List<TodoItem> todoList = new ArrayList<>();
    private int doneCount = 0;

    public TodoFragment() {
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_todo, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        todoManager = new TodoManager(requireContext());

        btnClearDone = view.findViewById(R.id.btn_clear_done);
        ListView listView = view.findViewById(R.id.lv_todos);
        View emptyView = view.findViewById(R.id.tv_todo_empty);
        FloatingActionButton fabAdd = view.findViewById(R.id.fab_add_todo);

        adapter = new TodoAdapter(requireContext(), todoList, new TodoAdapter.OnToggleListener() {
            @Override
            public void onToggle(TodoItem item, boolean done) {
                todoManager.setDone(item.id, done);
                loadTodos();
            }
        });
        listView.setAdapter(adapter);
        listView.setEmptyView(emptyView);

        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View row, int position, long id) {
                TodoItem item = adapter.getItem(position);
                if (item != null) {
                    showTodoDialog(item);
                }
            }
        });

        fabAdd.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showTodoDialog(null);
            }
        });

        btnClearDone.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showClearDoneConfirmDialog();
            }
        });

        loadTodos();
    }

    private void loadTodos() {
        List<TodoItem> latest = todoManager.listAll();
        todoList.clear();
        todoList.addAll(latest);
        doneCount = 0;
        for (TodoItem item : latest) {
            if (item.done) {
                doneCount++;
            }
        }
        adapter.notifyDataSetChanged();
        btnClearDone.setEnabled(doneCount > 0);
    }

    // editing 为 null 时表示新增，非 null 时表示编辑或删除。
    private void showTodoDialog(@Nullable TodoItem editing) {
        View dialogView = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_todo_edit, null);
        EditText etContent = dialogView.findViewById(R.id.et_todo_content);
        if (editing != null) {
            etContent.setText(editing.content);
        }

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(editing == null ? R.string.todo_add_title : R.string.todo_edit_title)
                .setView(dialogView)
                .setPositiveButton(R.string.course_save, null)
                .setNeutralButton(R.string.dialog_cancel, null);

        if (editing != null) {
            builder.setNegativeButton(R.string.dialog_delete, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    showDeleteConfirmDialog(editing);
                }
            });
        }

        AlertDialog dialog = builder.create();
        dialog.show();
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String content = etContent.getText().toString().trim();
                if (content.isEmpty()) {
                    Toast.makeText(requireContext(),
                            R.string.todo_err_empty, Toast.LENGTH_SHORT).show();
                    return;
                }
                if (editing == null) {
                    todoManager.add(content);
                } else {
                    todoManager.updateContent(editing.id, content);
                }
                Toast.makeText(requireContext(), R.string.todo_saved, Toast.LENGTH_SHORT).show();
                dialog.dismiss();
                loadTodos();
            }
        });
    }

    private void showDeleteConfirmDialog(TodoItem item) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.dialog_confirm_delete_title)
                .setMessage(R.string.todo_delete_confirm_message)
                .setPositiveButton(R.string.dialog_delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        todoManager.delete(item.id);
                        Toast.makeText(requireContext(),
                                R.string.todo_deleted, Toast.LENGTH_SHORT).show();
                        loadTodos();
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }

    private void showClearDoneConfirmDialog() {
        if (doneCount <= 0) {
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.todo_clear_confirm_title)
                .setMessage(getString(R.string.todo_clear_confirm_message, doneCount))
                .setPositiveButton(R.string.dialog_delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        int cleared = todoManager.deleteCompleted();
                        Toast.makeText(requireContext(),
                                getString(R.string.todo_cleared_format, cleared),
                                Toast.LENGTH_SHORT).show();
                        loadTodos();
                    }
                })
                .setNegativeButton(R.string.dialog_cancel, null)
                .show();
    }
}
