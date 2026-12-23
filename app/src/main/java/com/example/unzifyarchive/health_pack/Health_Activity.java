package com.example.unzifyarchive.health_pack;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.unzifyarchive.R;
import com.example.unzifyarchive.internal_storage_pack.FileFormatHelper;
import com.example.unzifyarchive.recent_pack.RecentActivityManager;
import com.github.junrar.unpack.ppm.State;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class Health_Activity extends AppCompatActivity {

    public static final String EXTRA_ARCHIVE_PATHS = "extra_archive_paths";

    private final ExecutorService checkExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    private final ArrayList<String> archivePaths = new ArrayList<>();
    private boolean isChecking = false;

    // States
    private LinearLayout layoutProgress;
    private LinearLayout layoutReport;

    // Progress views
    private CircularProgressIndicator progressCircle;
    private TextView tvPercent;
    private TextView tvArchiveName;
    private TextView tvStep;
    private TextView tvMeta;
    private TextView tvBatchStatus;
    private Button btnCancel;

    // Report views
    private ImageView ivReportArchiveIcon;
    private TextView tvReportArchiveName;
    private TextView tvReportMeta;
    private View statusBadgeContainer;
    private ImageView ivStatusIcon;
    private TextView tvHeadline;
    private TextView tvSummary;
    private LinearLayout issuesContainer;
    private Button btnRunAgain;
    private Button btnDone;

    public static void start(Context context, List<String> paths) {
        Intent intent = new Intent(context, Health_Activity.class);
        intent.putStringArrayListExtra(EXTRA_ARCHIVE_PATHS, new ArrayList<>(paths));
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_health);

        ArrayList<String> extras = getIntent().getStringArrayListExtra(EXTRA_ARCHIVE_PATHS);
        if (extras != null) archivePaths.addAll(extras);

        if (archivePaths.isEmpty()) {
            Toast.makeText(this, "No archive selected", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        bindViews();
        setupListeners();
        setupBackHandling();
        runHealthCheck();

    }


    private void bindViews() {
        layoutProgress = findViewById(R.id.layoutHealthProgress);
        layoutReport = findViewById(R.id.layoutHealthReport);

        progressCircle = findViewById(R.id.progressHealthCircle);
        tvPercent = findViewById(R.id.tvHealthPercent);
        tvArchiveName = findViewById(R.id.tvHealthArchiveName);
        tvStep = findViewById(R.id.tvHealthStep);
        tvMeta = findViewById(R.id.tvHealthMeta);
        tvBatchStatus = findViewById(R.id.tvHealthBatchStatus);
        btnCancel = findViewById(R.id.btnCancelHealth);

        ivReportArchiveIcon = findViewById(R.id.ivReportArchiveIcon);
        tvReportArchiveName = findViewById(R.id.tvReportArchiveName);
        tvReportMeta = findViewById(R.id.tvReportMeta);
        statusBadgeContainer = findViewById(R.id.statusBadgeContainer);
        ivStatusIcon = findViewById(R.id.ivHealthStatusIcon);
        tvHeadline = findViewById(R.id.tvHealthHeadline);
        tvSummary = findViewById(R.id.tvHealthSummary);
        issuesContainer = findViewById(R.id.issuesContainer);
        btnRunAgain = findViewById(R.id.btnRunAgain);
        btnDone = findViewById(R.id.btnHealthDone);
    }



    private void setupListeners() {
        View.OnClickListener backAction = v -> handleBack();
        findViewById(R.id.btnBackProgress).setOnClickListener(backAction);
        findViewById(R.id.btnBackReport).setOnClickListener(backAction);

        btnCancel.setOnClickListener(v -> {
            cancelled.set(true);
            btnCancel.setEnabled(false);
            btnCancel.setText("Cancelling...");
        });

        btnRunAgain.setOnClickListener(v -> runHealthCheck());
        btnDone.setOnClickListener(v -> finish());
    }





    private void setupBackHandling() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleBack();
            }
        });
    }

    private void handleBack() {
        if (isChecking) {
            cancelled.set(true);
            Toast.makeText(this, "Cancelling health check...", Toast.LENGTH_SHORT).show();
        } else {
            finish();
        }
    }






    private void runHealthCheck() {
        if (isChecking) return;
        isChecking = true;
        cancelled.set(false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        btnCancel.setEnabled(true);
        btnCancel.setText("Cancel");
        progressCircle.setProgress(0);
        tvPercent.setText("0");
        tvStep.setText("Starting check...");

        File first = new File(archivePaths.get(0));
        tvArchiveName.setText(first.getName());
        tvMeta.setText(FileFormatHelper.formatBytes(first.length()));

        if (archivePaths.size() > 1) {
            tvBatchStatus.setVisibility(View.VISIBLE);
            tvBatchStatus.setText("Checking 1 of " + archivePaths.size() + " archives");
        } else {
            tvBatchStatus.setVisibility(View.GONE);
        }

        showState(State.PROGRESS);

        final List<String> pathsCopy = new ArrayList<>(archivePaths);

        checkExecutor.execute(() -> {
            ArchiveHealthChecker checker = new ArchiveHealthChecker();
            List<HealthReport> reports = checker.checkAll(
                    pathsCopy,
                    cancelled,
                    (index, total, name, format, sizeBytes, stepText, percent) -> mainHandler.post(() -> {
                        progressCircle.setProgress(percent);
                        tvPercent.setText(String.valueOf(percent));
                        tvArchiveName.setText(name);
                        tvStep.setText(stepText);
                        tvMeta.setText(format + " · " + FileFormatHelper.formatBytes(sizeBytes));
                        if (total > 1) {
                            tvBatchStatus.setVisibility(View.VISIBLE);
                            tvBatchStatus.setText("Checking " + (index + 1) + " of " + total + " archives");
                        }
                    })
            );

            mainHandler.post(() -> {
                isChecking = false;
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                renderReports(reports);
            });
        });
    }





    private void renderReports(List<HealthReport> reports) {
        showState(State.REPORT);
        issuesContainer.removeAllViews();

        if (reports == null || reports.isEmpty()) {
            tvReportArchiveName.setText("Archive");
            tvReportMeta.setText("");
            applyBadgeStyle(false);
            tvHeadline.setText("No report available");
            tvSummary.setText("Could not inspect the selected file.");
            issuesContainer.setVisibility(View.GONE);
            return;
        }

        if (reports.size() == 1) {
            HealthReport r = reports.get(0);
            ivReportArchiveIcon.setImageResource(R.drawable.ic_archive);
            tvReportArchiveName.setText(r.archiveName);
            tvReportMeta.setText(r.format + " · " + FileFormatHelper.formatBytes(r.fileSizeBytes));

            boolean healthy = r.isHealthy();
            applyBadgeStyle(healthy);
            tvHeadline.setText(r.headline);
            tvSummary.setText(r.summary);

            if (r.issues.isEmpty()) {
                issuesContainer.setVisibility(View.GONE);
            } else {
                issuesContainer.setVisibility(View.VISIBLE);
                for (HealthIssue issue : r.issues) {
                    issuesContainer.addView(createIssueCard(issue));
                }
            }

            if (r.status != HealthStatus.CANCELLED) {
                RecentActivityManager.getInstance(this)
                        .recordHealthCheck(new File(r.archivePath), r.headline);
            }
        } else {
            int healthyCount = 0;
            long totalSize = 0L;
            List<HealthIssue> allIssues = new ArrayList<>();

            for (HealthReport r : reports) {
                totalSize += r.fileSizeBytes;
                if (r.isHealthy()) {
                    healthyCount++;
                } else {
                    allIssues.add(new HealthIssue(r.archiveName, r.headline, r.summary));
                }
                if (r.status != HealthStatus.CANCELLED) {
                    RecentActivityManager.getInstance(this)
                            .recordHealthCheck(new File(r.archivePath), r.headline);
                }
            }

            ivReportArchiveIcon.setImageResource(R.drawable.ic_archive);
            tvReportArchiveName.setText(reports.size() + " archives checked");
            tvReportMeta.setText("Total · " + FileFormatHelper.formatBytes(totalSize));

            boolean allHealthy = healthyCount == reports.size();
            applyBadgeStyle(allHealthy);
            tvHeadline.setText(allHealthy ? "All archives healthy" : (reports.size() - healthyCount) + " archive(s) need attention");
            tvSummary.setText(healthyCount + " of " + reports.size() + " passed integrity checks.");

            if (allIssues.isEmpty()) {
                issuesContainer.setVisibility(View.GONE);
            } else {
                issuesContainer.setVisibility(View.VISIBLE);
                for (HealthIssue issue : allIssues) {
                    issuesContainer.addView(createIssueCard(issue));
                }
            }
        }
    }





    private void applyBadgeStyle(boolean healthy) {
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        if (healthy) {
            bg.setColor(Color.parseColor("#DCFCE7"));
            ivStatusIcon.setImageResource(R.drawable.ic_check);
            ivStatusIcon.setColorFilter(Color.parseColor("#16A34A"));
        } else {
            bg.setColor(Color.parseColor("#FEF3C7"));
            ivStatusIcon.setImageResource(R.drawable.ic_warning);
            ivStatusIcon.setColorFilter(Color.parseColor("#D97706"));
        }
        statusBadgeContainer.setBackground(bg);
    }

    private View createIssueCard(HealthIssue issue) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        int pad = dp(16);
        card.setPadding(pad, pad, pad, pad);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.bottomMargin = dp(10);
        card.setLayoutParams(params);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(issue.title);
        tvTitle.setTextColor(Color.parseColor("#111827"));
        tvTitle.setTextSize(15f);
        tvTitle.setTypeface(tvTitle.getTypeface(), android.graphics.Typeface.BOLD);

        TextView tvSub = new TextView(this);
        tvSub.setText(issue.subtitle);
        tvSub.setTextColor(Color.parseColor("#D97706"));
        tvSub.setTextSize(13f);
        tvSub.setTypeface(tvSub.getTypeface(), android.graphics.Typeface.BOLD);
        tvSub.setPadding(0, dp(4), 0, 0);

        TextView tvDetail = new TextView(this);
        tvDetail.setText(issue.detail);
        tvDetail.setTextColor(Color.parseColor("#6B7280"));
        tvDetail.setTextSize(12.5f);
        tvDetail.setPadding(0, dp(2), 0, 0);

        card.addView(tvTitle);
        card.addView(tvSub);
        card.addView(tvDetail);
        return card;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void showState(State state) {
        layoutProgress.setVisibility(state == State.PROGRESS ? View.VISIBLE : View.GONE);
        layoutReport.setVisibility(state == State.REPORT ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cancelled.set(true);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        checkExecutor.shutdownNow();
    }

    private enum State {
        PROGRESS,
        REPORT
    }



}