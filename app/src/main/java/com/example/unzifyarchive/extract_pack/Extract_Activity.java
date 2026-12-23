package com.example.unzifyarchive.extract_pack;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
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
import com.example.unzifyarchive.internal_storage_pack.StorageBrowserActivity;
import com.example.unzifyarchive.recent_pack.RecentActivityManager;
import com.github.junrar.unpack.ppm.State;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public class Extract_Activity extends AppCompatActivity {

    public static final String EXTRA_ARCHIVE_PATHS = "extra_archive_paths";

    private final ExecutorService extractExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    private ArrayList<String> archivePaths = new ArrayList<>();
    private File destinationDir;
    private ArchiveSummary summary;
    private boolean isExtracting = false;

    // State layouts
    private LinearLayout layoutSetup;
    private LinearLayout layoutProgress;
    private LinearLayout layoutDone;

    // Setup views
    private ImageView ivFileIcon;
    private TextView tvFileName;
    private TextView tvFileMeta;
    private TextView tvDestName;
    private TextView tvDestPath;
    private ImageView ivRadioHere;
    private ImageView ivRadioFolder;
    private TextView tvSpaceInfo;
    private Button btnStart;

    // Progress views
    private TextView tvProgressHeader;
    private CircularProgressIndicator progressCircle;
    private TextView tvPercentNumber;
    private TextView tvProgressArchiveName;
    private TextView tvProgressEntry;
    private TextView tvProgressBytes;
    private TextView tvProgressDest;
    private Button btnCancelExtract;

    // Done views
    private TextView tvDoneTitle;
    private TextView tvDoneSummary;
    private Button btnOpenFolder;
    private Button btnDone;

    public static void start(Context context, List<String> paths) {
        Intent intent = new Intent(context, Extract_Activity.class);
        intent.putStringArrayListExtra(EXTRA_ARCHIVE_PATHS, new ArrayList<>(paths));
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_extract);

        ArrayList<String> extras = getIntent().getStringArrayListExtra(EXTRA_ARCHIVE_PATHS);
        if (extras != null) {
            archivePaths.addAll(extras);
        }

        if (archivePaths.isEmpty()) {
            Toast.makeText(this, "No archive selected", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        bindViews();
        initData();
        setupListeners();
        setupBackHandling();
        showState(State.SETUP);

    }





    private void bindViews() {
        layoutSetup = findViewById(R.id.layoutSetup);
        layoutProgress = findViewById(R.id.layoutProgress);
        layoutDone = findViewById(R.id.layoutDone);

        ivFileIcon = findViewById(R.id.ivFileIcon);
        tvFileName = findViewById(R.id.tvFileName);
        tvFileMeta = findViewById(R.id.tvFileMeta);
        tvDestName = findViewById(R.id.tvDestName);
        tvDestPath = findViewById(R.id.tvDestPath);
        ivRadioHere = findViewById(R.id.ivRadioHere);
        ivRadioFolder = findViewById(R.id.ivRadioFolder);
        tvSpaceInfo = findViewById(R.id.tvSpaceInfo);
        btnStart = findViewById(R.id.btnStart);

        tvProgressHeader = findViewById(R.id.tvProgressHeader);
        progressCircle = findViewById(R.id.progressCircle);
        tvPercentNumber = findViewById(R.id.tvPercentNumber);
        tvProgressArchiveName = findViewById(R.id.tvProgressArchiveName);
        tvProgressEntry = findViewById(R.id.tvProgressEntry);
        tvProgressBytes = findViewById(R.id.tvProgressBytes);
        tvProgressDest = findViewById(R.id.tvProgressDest);
        btnCancelExtract = findViewById(R.id.btnCancelExtract);

        tvDoneTitle = findViewById(R.id.tvDoneTitle);
        tvDoneSummary = findViewById(R.id.tvDoneSummary);
        btnOpenFolder = findViewById(R.id.btnOpenFolder);
        btnDone = findViewById(R.id.btnDone);
    }





    private void initData() {
        summary = ArchiveStorageHelper.summarizeArchives(archivePaths);
        destinationDir = ArchiveStorageHelper.getDefaultDestination(archivePaths);

        ivFileIcon.setImageResource(R.drawable.ic_archive);

        if (summary.getCount() == 1) {
            File first = new File(archivePaths.get(0));
            tvFileName.setText(first.getName());
            String fmt = summary.formatsSummary.isEmpty() ? "ARCHIVE" : summary.formatsSummary;
            tvFileMeta.setText(fmt + " · " + FileFormatHelper.formatBytes(summary.totalCompressedBytes));
        } else {
            tvFileName.setText(summary.getCount() + " archives selected");
            String fmt = summary.formatsSummary.isEmpty() ? "ARCHIVE" : summary.formatsSummary;
            tvFileMeta.setText(fmt + " · " + FileFormatHelper.formatBytes(summary.totalCompressedBytes));
        }

        // MVP: Extract here is always selected; separate folder is coming soon
        ivRadioHere.setSelected(true);
        ivRadioFolder.setSelected(false);

        updateDestinationUi();
    }







    private void updateDestinationUi() {
        if (destinationDir == null) return;
        String name = destinationDir.getName();
        if (name == null || name.isEmpty()) name = "Internal Storage";
        tvDestName.setText(name);
        tvDestPath.setText(toDisplayPath(destinationDir));

        long freeBytes = ArchiveStorageHelper.getAvailableBytes(destinationDir);
        long neededBytes = summary.estimatedUncompressedBytes;

        String info = "Needs about " + FileFormatHelper.formatBytes(neededBytes)
                + ". " + FileFormatHelper.formatBytes(freeBytes) + " free";

        if (freeBytes < neededBytes) {
            info += ", not enough space!";
            btnStart.setEnabled(false);
            btnStart.setAlpha(0.45f);
        } else {
            info += ", enough space.";
            btnStart.setEnabled(true);
            btnStart.setAlpha(1.0f);
        }
        tvSpaceInfo.setText(info);
    }






    private void setupListeners() {
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        View.OnClickListener openDestSheet = v -> {
            ChooseDestinationBottomSheet sheet = ChooseDestinationBottomSheet.newInstance(
                    destinationDir,
                    folder -> {
                        destinationDir = folder;
                        updateDestinationUi();
                    }
            );
            sheet.show(getSupportFragmentManager(), "choose_destination");
        };
        findViewById(R.id.cardDestination).setOnClickListener(openDestSheet);
        findViewById(R.id.btnBrowse).setOnClickListener(openDestSheet);

        findViewById(R.id.rowHere).setOnClickListener(v -> {
            ivRadioHere.setSelected(true);
            ivRadioFolder.setSelected(false);
        });

        findViewById(R.id.rowFolder).setOnClickListener(v -> {
            ivRadioHere.setSelected(true);
            ivRadioFolder.setSelected(false);
            Toast.makeText(this, "Create a separate folder is coming soon!", Toast.LENGTH_SHORT).show();
        });

        btnStart.setOnClickListener(v -> startExtraction());

        btnCancelExtract.setOnClickListener(v -> {
            cancelled.set(true);
            btnCancelExtract.setEnabled(false);
            btnCancelExtract.setText("Cancelling...");
        });

        btnOpenFolder.setOnClickListener(v -> {
            if (destinationDir != null) {
                Intent intent = new Intent(this, StorageBrowserActivity.class);
                intent.putExtra("start_dir", destinationDir.getAbsolutePath());
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(intent);
            }
            finish();
        });

        btnDone.setOnClickListener(v -> finish());
    }







    private void setupBackHandling() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isExtracting) {
                    cancelled.set(true);
                    Toast.makeText(Extract_Activity.this, "Cancelling extraction...", Toast.LENGTH_SHORT).show();
                } else {
                    finish();
                }
            }
        });
    }

    private void startExtraction() {
        if (isExtracting || destinationDir == null) return;
        isExtracting = true;
        cancelled.set(false);

        btnCancelExtract.setEnabled(true);
        btnCancelExtract.setText("Cancel");
        progressCircle.setProgress(0);
        tvPercentNumber.setText("0");
        tvProgressDest.setText("To " + toDisplayPath(destinationDir));

        showState(State.PROGRESS);

        final File targetDest = destinationDir;
        final List<String> pathsCopy = new ArrayList<>(archivePaths);

        extractExecutor.execute(() -> {
            ArchiveExtractor extractor = new ArchiveExtractor();
            ExtractReport report = extractor.extractAll(
                    pathsCopy,
                    targetDest,
                    cancelled,
                    new ArchiveExtractor.ProgressListener() {
                        @Override
                        public void onProgress(
                                int archiveIndex,
                                int archiveCount,
                                String archiveName,
                                String currentEntry,
                                long bytesDone,
                                long bytesTotal,
                                int overallPercent
                        ) {
                            mainHandler.post(() -> {
                                String header = archiveCount > 1
                                        ? "Extracting (" + (archiveIndex + 1) + " of " + archiveCount + ")"
                                        : "Extracting";
                                tvProgressHeader.setText(header);
                                progressCircle.setProgress(overallPercent);
                                tvPercentNumber.setText(String.valueOf(overallPercent));
                                tvProgressArchiveName.setText(archiveName);
                                tvProgressEntry.setText(currentEntry);
                                tvProgressBytes.setText(
                                        FileFormatHelper.formatBytes(bytesDone)
                                                + " of "
                                                + FileFormatHelper.formatBytes(bytesTotal)
                                );
                            });
                        }

                        @Override
                        public ArchiveExtractor.ConflictDecision onConflict(ArchiveConflict conflict) {
                            if (cancelled.get()) {
                                return new ArchiveExtractor.ConflictDecision(null, false, true);
                            }
                            final CountDownLatch latch = new CountDownLatch(1);
                            final AtomicReference<ArchiveExtractor.ConflictDecision> decisionRef =
                                    new AtomicReference<>(new ArchiveExtractor.ConflictDecision(null, false, true));

                            mainHandler.post(() -> {
                                if (isFinishing() || isDestroyed()) {
                                    latch.countDown();
                                    return;
                                }
                                FileConflictBottomSheet sheet = FileConflictBottomSheet.newInstance(
                                        conflict,
                                        decision -> {
                                            decisionRef.set(decision);
                                            latch.countDown();
                                        }
                                );
                                sheet.show(getSupportFragmentManager(), "file_conflict");
                            });

                            try {
                                latch.await();
                            } catch (InterruptedException e) {
                                Thread.currentThread().interrupt();
                                return new ArchiveExtractor.ConflictDecision(null, false, true);
                            }
                            return decisionRef.get();
                        }
                    }
            );

            mainHandler.post(() -> {
                isExtracting = false;
                showDoneState(report);
            });
        });
    }

    private void showDoneState(ExtractReport report) {
        showState(State.DONE);

        if (report.isSuccess()) {
            RecentActivityManager.getInstance(this)
                    .recordExtract(new File(report.destinationPath), report.extractedFiles, toDisplayPath(new File(report.destinationPath)));
        }


        else if (report.cancelled) {
            tvDoneTitle.setText("Extraction cancelled");
            tvDoneSummary.setText(report.extractedFiles + " files extracted before cancelling.");
        } else if (report.errorMessage != null && !report.errorMessage.isEmpty()) {
            tvDoneTitle.setText("Extraction failed");
            tvDoneSummary.setText(report.errorMessage);
        } else {
            tvDoneTitle.setText("Extraction complete");
            String summaryText = report.extractedFiles + " files extracted to "
                    + toDisplayPath(new File(report.destinationPath));
            if (report.skippedFiles > 0 || report.keptBothFiles > 0) {
                summaryText += "\nSkipped: " + report.skippedFiles + " · Kept both: " + report.keptBothFiles;
            }
            tvDoneSummary.setText(summaryText);
        }
    }

    private void showState(State state) {
        layoutSetup.setVisibility(state == State.SETUP ? View.VISIBLE : View.GONE);
        layoutProgress.setVisibility(state == State.PROGRESS ? View.VISIBLE : View.GONE);
        layoutDone.setVisibility(state == State.DONE ? View.VISIBLE : View.GONE);
    }

    private String toDisplayPath(File dir) {
        File root = Environment.getExternalStorageDirectory();
        String rootPath = root != null ? root.getAbsolutePath() : "";
        String abs = dir.getAbsolutePath();
        if (!rootPath.isEmpty() && abs.startsWith(rootPath)) {
            String rel = abs.substring(rootPath.length());
            if (rel.startsWith("/")) rel = rel.substring(1);
            return rel.isEmpty() ? "Internal Storage" : "Internal Storage/" + rel;
        }
        return abs;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cancelled.set(true);
        extractExecutor.shutdownNow();
    }

    private enum State {
        SETUP,
        PROGRESS,
        DONE
    }





}