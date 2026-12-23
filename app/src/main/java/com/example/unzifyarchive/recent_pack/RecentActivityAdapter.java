package com.example.unzifyarchive.recent_pack;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.format.DateUtils;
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
import com.example.unzifyarchive.internal_storage_pack.FileFormatHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class RecentActivityAdapter extends RecyclerView.Adapter<RecentActivityAdapter.ViewHolder> {

    public interface Listener {
        void onItemClick(RecentActivityItem item);
        void onItemMoreClick(View anchor, RecentActivityItem item, int position);
    }

    private final List<RecentActivityItem> items = new ArrayList<>();
    private final Listener listener;

    public RecentActivityAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<RecentActivityItem> newItems) {
        final List<RecentActivityItem> target = newItems != null
                ? new ArrayList<>(newItems)
                : new ArrayList<>();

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
                return Objects.equals(items.get(oldPos).id, target.get(newPos).id);
            }

            @Override
            public boolean areContentsTheSame(int oldPos, int newPos) {
                RecentActivityItem o = items.get(oldPos);
                RecentActivityItem n = target.get(newPos);
                return o.sizeBytes == n.sizeBytes
                        && o.timestampMs == n.timestampMs
                        && o.actionType == n.actionType
                        && Objects.equals(o.name, n.name)
                        && Objects.equals(o.path, n.path)
                        && Objects.equals(o.format, n.format)
                        && Objects.equals(o.statusText, n.statusText);
            }
        });

        items.clear();
        items.addAll(target);
        diff.dispatchUpdatesTo(this);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_recent_file, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position), position, listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {

        private final FrameLayout icContainer;
        private final ImageView ivFileIcon;
        private final TextView tvFileName;
        private final TextView tvFileMeta;
        private final ImageView btnItemMore;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            icContainer = itemView.findViewById(R.id.icContainer);
            ivFileIcon = itemView.findViewById(R.id.ivFileIcon);
            tvFileName = itemView.findViewById(R.id.tvFileName);
            tvFileMeta = itemView.findViewById(R.id.tvFileMeta);
            btnItemMore = itemView.findViewById(R.id.btnItemMore);
        }

        void bind(RecentActivityItem item, int position, Listener listener) {
            tvFileName.setText(item.name);
            tvFileMeta.setText(buildMeta(item));

            VisualStyle style = resolveStyle(item);
            ivFileIcon.setImageResource(style.iconRes);
            ivFileIcon.setColorFilter(style.iconTint);

            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(dp(17f));
            bg.setColor(style.tileColor);
            icContainer.setBackground(bg);

            itemView.setOnClickListener(v -> {
                if (listener != null) listener.onItemClick(item);
            });

            btnItemMore.setOnClickListener(v -> {
                if (listener != null) listener.onItemMoreClick(v, item, position);
            });
        }

        private String buildMeta(RecentActivityItem item) {
            List<String> parts = new ArrayList<>();

            if (item.format != null && !item.format.isEmpty()) {
                parts.add(item.format.toUpperCase(Locale.ROOT));
            }
            if (item.actionType != RecentActionType.OPENED_FOLDER && item.sizeBytes > 0L) {
                parts.add(FileFormatHelper.formatBytes(item.sizeBytes));
            }
            if (item.statusText != null && !item.statusText.trim().isEmpty()) {
                parts.add(item.statusText.trim());
            }
            if (item.timestampMs > 0L) {
                parts.add(formatRelativeTime(item.timestampMs));
            }

            if (parts.isEmpty()) return "";
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < parts.size(); i++) {
                if (i > 0) sb.append(" · ");
                sb.append(parts.get(i));
            }
            return sb.toString();
        }

        private String formatRelativeTime(long ts) {
            long now = System.currentTimeMillis();
            long diff = Math.max(0L, now - ts);
            if (diff < DateUtils.MINUTE_IN_MILLIS) return "Just now";
            if (DateUtils.isToday(ts)) {
                return DateUtils.getRelativeTimeSpanString(ts, now, DateUtils.MINUTE_IN_MILLIS).toString();
            }
            return DateUtils.formatDateTime(itemView.getContext(), ts, DateUtils.FORMAT_SHOW_DATE | DateUtils.FORMAT_ABBREV_MONTH);
        }

        private VisualStyle resolveStyle(RecentActivityItem item) {
            if (item.actionType == RecentActionType.OPENED_FOLDER || "FOLDER".equalsIgnoreCase(item.format)) {
                return new VisualStyle(
                        R.drawable.ic_folder,
                        Color.parseColor("#E8F0FE"),
                        Color.parseColor("#2F5BEA")
                );
            }
            if (item.actionType == RecentActionType.HEALTH_CHECKED) {
                return new VisualStyle(
                        R.drawable.ic_health,
                        Color.parseColor("#DCFCE7"),
                        Color.parseColor("#16A34A")
                );
            }

            String fmt = item.format != null ? item.format.toUpperCase(Locale.ROOT) : "";
            switch (fmt) {
                case "ZIP":
                case "RAR":
                case "7Z":
                case "TAR":
                case "GZ":
                    return new VisualStyle(
                            R.drawable.ic_archive,
                            Color.parseColor("#2F5BEA"),
                            Color.WHITE
                    );
                case "PDF":
                case "DOC":
                case "DOCX":
                case "XLS":
                case "XLSX":
                case "TXT":
                    return new VisualStyle(
                            R.drawable.ic_document,
                            Color.parseColor("#FEF3C7"),
                            Color.parseColor("#D97706")
                    );
                case "JPG":
                case "JPEG":
                case "PNG":
                case "WEBP":
                    return new VisualStyle(
                            R.drawable.ic_image,
                            Color.parseColor("#FCE7F3"),
                            Color.parseColor("#DB2777")
                    );
                case "MP4":
                case "MKV":
                case "AVI":
                    return new VisualStyle(
                            R.drawable.ic_video,
                            Color.parseColor("#EDE9FE"),
                            Color.parseColor("#7C3AED")
                    );
                case "MP3":
                case "M4A":
                case "WAV":
                    return new VisualStyle(
                            R.drawable.ic_music,
                            Color.parseColor("#FFEDD5"),
                            Color.parseColor("#EA580C")
                    );
                case "APK":
                    return new VisualStyle(
                            R.drawable.ic_apk,
                            Color.parseColor("#DCFCE7"),
                            Color.parseColor("#16A34A")
                    );
                default:
                    return new VisualStyle(
                            R.drawable.ic_file,
                            Color.parseColor("#F1F5F9"),
                            Color.parseColor("#475569")
                    );
            }
        }

        private float dp(float value) {
            return value * itemView.getResources().getDisplayMetrics().density;
        }
    }

    private static final class VisualStyle {
        final int iconRes;
        final int tileColor;
        final int iconTint;

        VisualStyle(int iconRes, int tileColor, int iconTint) {
            this.iconRes = iconRes;
            this.tileColor = tileColor;
            this.iconTint = iconTint;
        }
    }
}

