package com.example.unzifyarchive.internal_storage_pack;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.example.unzifyarchive.R;
import com.example.unzifyarchive.location_pack.FileEntryItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class FileEntryAdapter extends RecyclerView.Adapter<FileEntryAdapter.ViewHolder> {

    public interface Listener {
        void onItemOpen(FileEntryItem item);
        void onItemToggleSelect(FileEntryItem item);
        void onItemLongPress(FileEntryItem item);
    }

    private static final Object PAYLOAD_SELECTION = new Object();

    private final List<FileEntryItem> items = new ArrayList<>();
    private final Listener listener;
    private boolean selectionMode = false;

    public FileEntryAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setSelectionMode(boolean selectionMode) {
        if (this.selectionMode == selectionMode) return;
        this.selectionMode = selectionMode;
        notifyItemRangeChanged(0, items.size(), PAYLOAD_SELECTION);
    }

    public void submitList(List<FileEntryItem> newItems, boolean newSelectionMode) {
        final List<FileEntryItem> target = new ArrayList<>();
        if (newItems != null) {
            for (FileEntryItem src : newItems) {
                target.add(copyItem(src)); // রেফারেন্স শেয়ারিং এড়াতে কপি
            }
        }

        final boolean modeChanged = this.selectionMode != newSelectionMode;
        this.selectionMode = newSelectionMode;

        DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return items.size();
            }

            @Override
            public int getNewListSize() {
                return target.size();
            }

            @Override
            public boolean areItemsTheSame(int oldPos, int newPos) {
                return Objects.equals(items.get(oldPos).getPath(), target.get(newPos).getPath());
            }

            @Override
            public boolean areContentsTheSame(int oldPos, int newPos) {
                if (modeChanged) return false;
                FileEntryItem oldItem = items.get(oldPos);
                FileEntryItem newItem = target.get(newPos);
                return oldItem.isSelected() == newItem.isSelected()
                        && oldItem.equals(newItem);
            }

            @Override
            public Object getChangePayload(int oldPos, int newPos) {
                return PAYLOAD_SELECTION;
            }
        });

        items.clear();
        items.addAll(target);
        diff.dispatchUpdatesTo(this);
    }

    private static FileEntryItem copyItem(FileEntryItem src) {
        FileEntryItem copy = new FileEntryItem(
                src.getName(),
                src.getPath(),
                src.getType(),
                src.isDirectory(),
                src.getSizeBytes(),
                src.getLastModifiedMs(),
                src.getChildCount(),
                src.isRestricted(),
                src.isHidden(),
                src.isSelected()
        );
        return copy;
    }


    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_file_entry, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position), selectionMode, listener);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position, @NonNull List<Object> payloads) {
        if (payloads.contains(PAYLOAD_SELECTION)) {
            holder.bindSelection(items.get(position), selectionMode);
            return;
        }
        super.onBindViewHolder(holder, position, payloads);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {

        private final View rowContainer;
        private final FrameLayout iconContainer;
        private final ImageView ivFileIcon;
        private final TextView tvFileName;
        private final TextView tvFileMeta;
        // private final ImageView ivChevron;
        private final FrameLayout checkZone;
        private final ImageView ivCheck;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            rowContainer = itemView.findViewById(R.id.rowContainer);
            iconContainer = itemView.findViewById(R.id.iconContainer);
            ivFileIcon = itemView.findViewById(R.id.ivFileIcon);
            tvFileName = itemView.findViewById(R.id.tvFileName);
            tvFileMeta = itemView.findViewById(R.id.tvFileMeta);
           // ivChevron = itemView.findViewById(R.id.ivChevron);
            checkZone = itemView.findViewById(R.id.checkZone);
            ivCheck = itemView.findViewById(R.id.ivCheck);
        }

        void bind(FileEntryItem item, boolean selectionMode, Listener listener) {
            tvFileName.setText(item.getName());
            tvFileMeta.setText(FileFormatHelper.buildSubtitle(item));

            ivFileIcon.setImageResource(FileFormatHelper.getIconRes(item));
            ivFileIcon.setColorFilter(FileFormatHelper.getIconTintColor(item));

            GradientDrawable tileBg = new GradientDrawable();
            tileBg.setShape(GradientDrawable.RECTANGLE);
            tileBg.setCornerRadius(dp(16));
            tileBg.setColor(FileFormatHelper.getTileTintColor(item));
            iconContainer.setBackground(tileBg);

           // ivChevron.setVisibility(item.isDirectory() ? View.VISIBLE : View.GONE);

            // Click interface 1: Open folder or file (or toggle if already in selection mode)
            View.OnClickListener openClick = v -> {
                if (listener == null) return;
                if (selectionMode) {
                    listener.onItemToggleSelect(item);
                } else {
                    listener.onItemOpen(item);
                }
            };
            iconContainer.setOnClickListener(openClick);
            tvFileName.setOnClickListener(openClick);
            tvFileMeta.setOnClickListener(openClick);
           // ivChevron.setOnClickListener(openClick);

            // Click interface 2: Dedicated checkbox selection
            checkZone.setOnClickListener(v -> {
                if (listener != null) listener.onItemToggleSelect(item);
            });

            View.OnLongClickListener longClick = v -> {
                if (listener != null) listener.onItemLongPress(item);
                return true;
            };
            rowContainer.setOnLongClickListener(longClick);
            checkZone.setOnLongClickListener(longClick);

            bindSelection(item, selectionMode);
        }

        void bindSelection(FileEntryItem item, boolean selectionMode) {
            boolean selected = item.isSelected();
            rowContainer.setSelected(selected);

            ivCheck.setSelected(selected);
            ivCheck.setVisibility(View.VISIBLE);

            if (selected) {
                ivCheck.setBackgroundResource(R.drawable.bg_check_circle);
               // ivCheck.setColorFilter(Color.WHITE);
            } else {
                ivCheck.setBackgroundResource(R.drawable.bg_un_check_circle);
               // ivCheck.clearColorFilter();
            }
        }


        private float dp(float value) {
            return value * itemView.getResources().getDisplayMetrics().density;
        }
    }
}

