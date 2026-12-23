package com.example.unzifyarchive.extract_pack;


import android.os.Environment;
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

public class DestinationFolderAdapter extends RecyclerView.Adapter<DestinationFolderAdapter.ViewHolder> {

    public interface OnDestinationClickListener {
        void onDestinationSelected(File folder);
    }

    private final List<File> folders = new ArrayList<>();
    private final OnDestinationClickListener listener;
    private final String rootPath;

    public DestinationFolderAdapter(OnDestinationClickListener listener) {
        this.listener = listener;
        File root = Environment.getExternalStorageDirectory();
        this.rootPath = root != null ? root.getAbsolutePath() : "";
    }

    public void submitFolders(List<File> newFolders) {
        folders.clear();
        if (newFolders != null) {
            folders.addAll(newFolders);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_destination_folder, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        File folder = folders.get(position);
        String name = folder.getName();
        holder.tvFolderName.setText(name);
        holder.tvFolderPath.setText(toDisplayPath(folder));
        holder.ivFolderIcon.setImageResource(R.drawable.ic_folder);

        holder.rowDestination.setOnClickListener(v -> {
            if (listener != null) listener.onDestinationSelected(folder);
        });
    }

    @Override
    public int getItemCount() {
        return folders.size();
    }

    private String toDisplayPath(File folder) {
        String abs = folder.getAbsolutePath();
        if (!rootPath.isEmpty() && abs.startsWith(rootPath)) {
            String rel = abs.substring(rootPath.length());
            if (rel.startsWith("/")) rel = rel.substring(1);
            return rel.isEmpty() ? "Internal Storage" : "Internal Storage/" + rel;
        }
        return abs;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final View rowDestination;
        final ImageView ivFolderIcon;
        final TextView tvFolderName;
        final TextView tvFolderPath;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            rowDestination = itemView.findViewById(R.id.rowDestination);
            ivFolderIcon = itemView.findViewById(R.id.ivFolderIcon);
            tvFolderName = itemView.findViewById(R.id.tvFolderName);
            tvFolderPath = itemView.findViewById(R.id.tvFolderPath);
        }
    }
}

