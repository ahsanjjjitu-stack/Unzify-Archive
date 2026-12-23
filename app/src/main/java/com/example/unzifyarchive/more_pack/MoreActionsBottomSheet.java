package com.example.unzifyarchive.more_pack;


import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.unzifyarchive.R;
import com.example.unzifyarchive.location_pack.FileEntryItem;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class MoreActionsBottomSheet extends BottomSheetDialogFragment {

    public enum Action {
        COPY,
        MOVE,
        RENAME,
        PROPERTIES,
        DELETE
    }

    public interface OnActionSelectedListener {
        void onActionSelected(Action action, List<FileEntryItem> selectedItems);
    }

    private static final String ARG_PATHS = "arg_paths";
    private static final String ARG_DIRS = "arg_dirs";

    private final List<FileEntryItem> items = new ArrayList<>();
    private OnActionSelectedListener listener;

    public static MoreActionsBottomSheet newInstance(List<FileEntryItem> selectedItems) {
        MoreActionsBottomSheet sheet = new MoreActionsBottomSheet();
        ArrayList<String> paths = new ArrayList<>();
        boolean[] isDirs = new boolean[selectedItems.size()];

        for (int i = 0; i < selectedItems.size(); i++) {
            FileEntryItem item = selectedItems.get(i);
            paths.add(item.getPath());
            isDirs[i] = item.isDirectory();
        }

        Bundle args = new Bundle();
        args.putStringArrayList(ARG_PATHS, paths);
        args.putBooleanArray(ARG_DIRS, isDirs);
        sheet.setArguments(args);
        return sheet;
    }

    public void setOnActionSelectedListener(OnActionSelectedListener listener) {
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        // তোমার দেওয়া bottom sheet XML-এর নাম অনুযায়ী ঠিক করে নিও
        return inflater.inflate(R.layout.more_bottom_sheet, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        rebuildItemsFromArgs();
        if (items.isEmpty()) {
            dismiss();
            return;
        }

        TextView tvSheetTitle = view.findViewById(R.id.tvSheetTitle);
        LinearLayout actionCopy = view.findViewById(R.id.actionCopy);
        LinearLayout actionMove = view.findViewById(R.id.actionMove);
        LinearLayout actionRename = view.findViewById(R.id.actionRename);
        LinearLayout actionProperties = view.findViewById(R.id.actionProperties);
        LinearLayout actionDelete = view.findViewById(R.id.actionDelete);

        int count = items.size();
        tvSheetTitle.setText(count == 1 ? "1 item" : count + " items");

        boolean isSingle = count == 1;
        boolean hasDirectory = false;
        for (FileEntryItem item : items) {
            if (item.isDirectory()) {
                hasDirectory = true;
                break;
            }
        }

        // Rules:
        // - Copy: single file only (disabled for folders & multi-select)
        // - Move: always enabled
        // - Rename: single item only
        // - Properties: single item only
        // - Delete: always enabled
        boolean canCopy = isSingle && !hasDirectory;
        boolean canMove = true;
        boolean canRename = isSingle;
        boolean canProperties = isSingle;
        boolean canDelete = true;

        applyRowState(actionCopy, canCopy, Action.COPY,
                hasDirectory ? "Copy is only available for files" : "Select a single file to copy");
        applyRowState(actionMove, canMove, Action.MOVE, null);
        applyRowState(actionRename, canRename, Action.RENAME, "Select a single item to rename");
        applyRowState(actionProperties, canProperties, Action.PROPERTIES, "Select a single item to view properties");
        applyRowState(actionDelete, canDelete, Action.DELETE, null);
    }

    private void rebuildItemsFromArgs() {
        items.clear();
        Bundle args = getArguments();
        if (args == null) return;

        ArrayList<String> paths = args.getStringArrayList(ARG_PATHS);
        if (paths == null) return;

        for (String path : paths) {
            if (path == null || path.isEmpty()) continue;
            File f = new File(path);
            if (!f.exists()) continue;
            items.add(FileEntryItem.fromFile(f));
        }
    }

    private void applyRowState(
            View row,
            boolean enabled,
            Action action,
            @Nullable String disabledMessage
    ) {
        row.setEnabled(enabled);
        row.setAlpha(enabled ? 1.0f : 0.38f);
        row.setOnClickListener(v -> {
            if (!enabled) {
                if (disabledMessage != null && getContext() != null) {
                    Toast.makeText(getContext(), disabledMessage, Toast.LENGTH_SHORT).show();
                }
                return;
            }
            if (listener != null) {
                listener.onActionSelected(action, new ArrayList<>(items));
            }
            dismiss();
        });
    }
}
