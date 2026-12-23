package com.example.unzifyarchive.internal_storage_pack;


import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.unzifyarchive.R;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class BreadcrumbAdapter extends RecyclerView.Adapter<BreadcrumbAdapter.ViewHolder> {

    public interface OnCrumbClickListener {
        void onCrumbClick(int index, File directory);
    }

    private final List<File> crumbs = new ArrayList<>();
    private final String rootLabel;
    private final OnCrumbClickListener listener;

    public BreadcrumbAdapter(String rootLabel, OnCrumbClickListener listener) {
        this.rootLabel = rootLabel;
        this.listener = listener;
    }

    public void submitCrumbs(List<File> dirs) {
        crumbs.clear();
        if (dirs != null) crumbs.addAll(dirs);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_breadcrumb_chip, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        File dir = crumbs.get(position);
        boolean isLast = position == crumbs.size() - 1;
        String label = position == 0 ? rootLabel : dir.getName();

        holder.tvChip.setText(label);
        holder.tvChip.setAlpha(isLast ? 1f : 0.75f);
        holder.ivSeparator.setVisibility(isLast ? View.GONE : View.VISIBLE);

        holder.tvChip.setOnClickListener(v -> {
            if (listener != null && !isLast) {
                listener.onCrumbClick(position, dir);
            }
        });
    }

    @Override
    public int getItemCount() {
        return crumbs.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvChip;
        final ImageView ivSeparator;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvChip = itemView.findViewById(R.id.tvChip);
            ivSeparator = itemView.findViewById(R.id.ivSeparator);
        }
    }
}

