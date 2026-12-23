package com.example.unzifyarchive.main_pack;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.unzifyarchive.R;
import com.example.unzifyarchive.Setting_pack.Setting_Activity;
import com.example.unzifyarchive.browse_pack.BrowseCategory;
import com.example.unzifyarchive.browse_pack.BrowseCategoryActivity;
import com.example.unzifyarchive.internal_storage_pack.StorageBrowserActivity;
import com.example.unzifyarchive.permission_pack.StoragePermissionBottomSheet;
import com.example.unzifyarchive.permission_pack.StoragePermissionHelper;
import com.example.unzifyarchive.recent_pack.AllRecentActivity;
import com.example.unzifyarchive.recent_pack.RecentActionType;
import com.example.unzifyarchive.recent_pack.RecentActivityAdapter;
import com.example.unzifyarchive.recent_pack.RecentActivityItem;
import com.example.unzifyarchive.recent_pack.RecentActivityManager;
import com.example.unzifyarchive.search_pack.Search_Activity;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final int MAX_RECENT_HOME_ITEMS = 15;

    // storage permission ------------------
    private ActivityResultLauncher<Intent> allFilesLauncher;
    private ActivityResultLauncher<String[]> legacyPermissionLauncher;

    // background thread & main handler ----
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // storage card views ------------------
    private TextView tvUsed;
    private TextView tvTotal;
    private TextView tvPercent;
    private TextView tvAvailable;
    private ProgressBar progressStorage;


    // browse tile views -------------------
    private View tileArchives;
    private View tileDownloads;
    private View tilePictures;
    private View tileVideos;
    private View tileDocuments;
    private View tileAudio;
    private View tileApks;
    private View tileOther;

    // recent files views ------------------
    private TextView btnSeeAll;
    private RecyclerView rvRecentFiles;
    private RecentActivityAdapter recentAdapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        // bind storage card views
        tvUsed = findViewById(R.id.tvUsed);
        tvTotal = findViewById(R.id.tvTotal);
        tvPercent = findViewById(R.id.tvPercent);
        tvAvailable = findViewById(R.id.tvAvailable);
        progressStorage = findViewById(R.id.progressStorage);


        // bind browse tile views
        tileArchives = findViewById(R.id.tileArchives);
        tileDownloads = findViewById(R.id.tileDownloads);
        tilePictures = findViewById(R.id.tilePictures);
        tileVideos = findViewById(R.id.tileVideos);
        tileDocuments = findViewById(R.id.tileDocuments);
        tileAudio = findViewById(R.id.tileAudio);
        tileApks = findViewById(R.id.tileApks);
        tileOther = findViewById(R.id.tileOther);

        // bind recent files views
        btnSeeAll = findViewById(R.id.btnSeeAll);
        rvRecentFiles = findViewById(R.id.rvRecentFiles);

        // storage permission on create ---------------
        initPermissionLaunchers();

        findViewById(R.id.btnSearch).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, Search_Activity.class));
            }
        });

        findViewById(R.id.btnSetting).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, Setting_Activity.class));
            }
        });



        checkAndLoadStorage();

        // go to browse storage activity -----------------------
        findViewById(R.id.btnOpenStorage).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, StorageBrowserActivity.class))
        );

        findViewById(R.id.cardStorage).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, StorageBrowserActivity.class))
        );

        // go to category browse activity ----------------------
        setupBrowseTiles();

        // setup recent files ----------------------------------
        setupRecentFiles();
    }

    private void setupBrowseTiles() {
        tileArchives.setOnClickListener(v -> openCategory(BrowseCategory.ARCHIVES));
        tileDownloads.setOnClickListener(v -> openCategory(BrowseCategory.DOWNLOADS));
        tilePictures.setOnClickListener(v -> openCategory(BrowseCategory.PICTURES));
        tileVideos.setOnClickListener(v -> openCategory(BrowseCategory.VIDEOS));
        tileDocuments.setOnClickListener(v -> openCategory(BrowseCategory.DOCUMENTS));
        tileAudio.setOnClickListener(v -> openCategory(BrowseCategory.AUDIO));
        tileApks.setOnClickListener(v -> openCategory(BrowseCategory.APKS));
        tileOther.setOnClickListener(v -> openCategory(BrowseCategory.OTHER));
    }

    private void openCategory(BrowseCategory category) {
        Intent intent = new Intent(MainActivity.this, BrowseCategoryActivity.class);
        intent.putExtra(BrowseCategory.EXTRA_CATEGORY, category.name());
        startActivity(intent);
    }

    // recent files -----------------------------------------------------------------------------------------------------------------
    private void setupRecentFiles() {
        recentAdapter = new RecentActivityAdapter(new RecentActivityAdapter.Listener() {
            @Override
            public void onItemClick(RecentActivityItem item) {
            }

            @Override
            public void onItemMoreClick(View anchor, RecentActivityItem item, int position) {
                showRecentItemMenu(anchor, item);
            }
        });

        rvRecentFiles.setLayoutManager(new LinearLayoutManager(this));
        rvRecentFiles.setAdapter(recentAdapter);

        btnSeeAll.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, AllRecentActivity.class))
        );


        loadRecentFiles();
    }

    private void loadRecentFiles() {
        List<RecentActivityItem> all = RecentActivityManager.getInstance(this).getRecentItems();
        if (all.size() > MAX_RECENT_HOME_ITEMS) {
            recentAdapter.submitList(new ArrayList<>(all.subList(0, MAX_RECENT_HOME_ITEMS)));
        } else {
            recentAdapter.submitList(all);
        }
    }




    private void showRecentItemMenu(View anchor, RecentActivityItem item) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, "Open");
        menu.getMenu().add(0, 2, 1, "Remove from recent");
        menu.setOnMenuItemClickListener(menuItem -> {
            if (menuItem.getItemId() == 1) {
                return true;
            } else if (menuItem.getItemId() == 2) {
                RecentActivityManager.getInstance(this).removeByPath(item.path);
                loadRecentFiles();
                return true;
            }
            return false;
        });
        menu.show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (StoragePermissionHelper.hasStoragePermission(this)) {
            loadStorageCardStats();
        }
        loadRecentFiles();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        ioExecutor.shutdownNow();
    }

    // storage permission -----------------------
    private void initPermissionLaunchers() {
        allFilesLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> checkAndLoadStorage()
        );
        legacyPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                result -> checkAndLoadStorage()
        );
    }

    private void checkAndLoadStorage() {
        if (StoragePermissionHelper.hasStoragePermission(this)) {
            loadStorageCardStats();
        } else {
            showPermissionSheetIfNeeded();
        }
    }

    private void showPermissionSheetIfNeeded() {
        if (getSupportFragmentManager().findFragmentByTag("perm_sheet") != null) return;
        StoragePermissionBottomSheet sheet = StoragePermissionBottomSheet.newInstance(
                new StoragePermissionBottomSheet.Listener() {
                    @Override
                    public void onAllowClicked() {
                        StoragePermissionHelper.requestStoragePermission(
                                MainActivity.this, allFilesLauncher, legacyPermissionLauncher
                        );
                    }

                    @Override
                    public void onNotNowClicked() {
                        // Limited mode-এ অন্তত StatFs/available স্টোরেজ দেখাবে
                        loadStorageCardStats();
                    }
                }
        );
        sheet.setCancelable(false);
        sheet.show(getSupportFragmentManager(), "perm_sheet");
    }

    // main storage code -----------------------------------------------------------------------------------------------------------------
    private void loadStorageCardStats() {
        ioExecutor.execute(() -> {
            StorageStatsHelper.StorageStats stats = StorageStatsHelper.compute();

            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;

                tvUsed.setText(formatGb(stats.usedBytes));
                tvTotal.setText("of " + formatGb(stats.totalBytes) + " used");
                tvAvailable.setText(formatGb(stats.freeBytes) + " available");
                tvPercent.setText(stats.usedPercent + "%");

                if (progressStorage != null) {
                    progressStorage.setMax(100);
                    progressStorage.setProgress(stats.usedPercent);
                }
            });
        });
    }


    private void setBarWeight(View view, float weight) {
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) view.getLayoutParams();
        params.weight = weight;
        view.setLayoutParams(params);
    }

    private String formatGb(long bytes) {
        double gb = bytes / (1024.0 * 1024.0 * 1024.0);
        return String.format(Locale.US, "%.1f GB", gb);
    }
}
