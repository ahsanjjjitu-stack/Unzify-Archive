package com.example.unzifyarchive.recent_pack;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.unzifyarchive.R;
import com.example.unzifyarchive.internal_storage_pack.StorageBrowserActivity;

import java.io.File;
import java.util.List;

public class AllRecentActivity extends AppCompatActivity {

    private ImageButton btnBack;
    private TextView btnClearAllRecent;
    private RecyclerView rvAllRecent;
    private TextView tvEmptyRecent;

    private RecentActivityAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_all_recent);

        btnBack = findViewById(R.id.btnBack);
        btnClearAllRecent = findViewById(R.id.btnClearAllRecent);
        rvAllRecent = findViewById(R.id.rvAllRecent);
        tvEmptyRecent = findViewById(R.id.tvEmptyRecent);

        setupRecyclerView();
        setupClicks();
        loadAllRecent();

    }


    @Override
    protected void onResume() {
        super.onResume();
        loadAllRecent();
    }

    private void setupRecyclerView() {
        adapter = new RecentActivityAdapter(new RecentActivityAdapter.Listener() {
            @Override
            public void onItemClick(RecentActivityItem item) {
                openRecentItem(item);
            }

            @Override
            public void onItemMoreClick(View anchor, RecentActivityItem item, int position) {
                showItemMenu(anchor, item);
            }
        });

        rvAllRecent.setLayoutManager(new LinearLayoutManager(this));
        rvAllRecent.setAdapter(adapter);
    }










    private void setupClicks() {
        btnBack.setOnClickListener(v -> finish());

        btnClearAllRecent.setOnClickListener(v -> {
            List<RecentActivityItem> current = RecentActivityManager.getInstance(this).getRecentItems();
            if (current.isEmpty()) return;

            new AlertDialog.Builder(this)
                    .setTitle("Clear all recent activity?")
                    .setMessage("This will remove all history entries from this list.")
                    .setPositiveButton("Clear all", (dialog, which) -> {
                        RecentActivityManager.getInstance(this).clearAll();
                        loadAllRecent();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
    }

    private void loadAllRecent() {
        List<RecentActivityItem> items = RecentActivityManager.getInstance(this).getRecentItems();
        adapter.submitList(items);

        boolean isEmpty = items == null || items.isEmpty();
        tvEmptyRecent.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        btnClearAllRecent.setAlpha(isEmpty ? 0.4f : 1f);
        btnClearAllRecent.setEnabled(!isEmpty);
    }

    private void openRecentItem(RecentActivityItem item) {
        if (item == null || item.path == null || item.path.isEmpty()) return;
        File file = new File(item.path);
        if (!file.exists()) {
            Toast.makeText(this, "File or folder no longer exists", Toast.LENGTH_SHORT).show();
            RecentActivityManager.getInstance(this).removeByPath(item.path);
            loadAllRecent();
            return;
        }

        if (item.actionType == RecentActionType.OPENED_FOLDER || file.isDirectory()) {
            Intent intent = new Intent(this, StorageBrowserActivity.class);
            intent.putExtra("initial_path", file.getAbsolutePath());
            startActivity(intent);
            return;
        }

        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "*/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, "Open with"));
        } catch (Exception e) {
            Toast.makeText(this, "Cannot open file", Toast.LENGTH_SHORT).show();
        }
    }

    private void showItemMenu(View anchor, RecentActivityItem item) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, "Open");
        menu.getMenu().add(0, 2, 1, "Remove from recent");
        menu.setOnMenuItemClickListener(menuItem -> {
            if (menuItem.getItemId() == 1) {
                openRecentItem(item);
                return true;
            } else if (menuItem.getItemId() == 2) {
                RecentActivityManager.getInstance(this).removeByPath(item.path);
                loadAllRecent();
                return true;
            }
            return false;
        });
        menu.show();
    }




}