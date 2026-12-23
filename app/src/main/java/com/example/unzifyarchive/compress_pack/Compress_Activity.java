package com.example.unzifyarchive.compress_pack;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.example.unzifyarchive.R;
import com.example.unzifyarchive.extract_pack.ArchiveStorageHelper;
import com.example.unzifyarchive.extract_pack.ChooseDestinationBottomSheet;
import com.example.unzifyarchive.internal_storage_pack.FileFormatHelper;
import com.example.unzifyarchive.internal_storage_pack.StorageBrowserActivity;
import com.example.unzifyarchive.recent_pack.RecentActionType;
import com.example.unzifyarchive.recent_pack.RecentActivityManager;
import com.github.junrar.unpack.ppm.State;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.Deflater;

public class Compress_Activity extends AppCompatActivity {

    public static final String EXTRA_SOURCE_PATHS = "extra_source_paths";

    private final ExecutorService compressExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    private final ArrayList<String> sourcePaths = new ArrayList<>();
    private File destinationDir;
    private boolean isCompressing = false;
    private String lastOutputPath;

    // State layouts
    private LinearLayout layoutSetup;
    private LinearLayout layoutProgress;
    private LinearLayout layoutDone;

    // Setup views
    private TextView tvSelectedCount;
    private ImageView ivFileIcon;
    private TextView tvItemName;
    private TextView tvItemSize;
    private EditText etArchiveName;
    private TextView tvDestName;
    private TextView tvDestPath;
    private Button btnCreate;
    private ImageView ivOptZip;
    private ImageView ivLvlNormal;


    // Progress views
    private CircularProgressIndicator progressCircle;
    private TextView tvPercent;
    private TextView tvArchiveName;
    private TextView tvEntry;
    private TextView tvBytes;
    private TextView tvProgressDest;
    private Button btnCancel;

    // Done views
    private TextView tvDoneTitle;
    private TextView tvDoneSummary;
    private Button btnOpenFolder;
    private Button btnDone;

    public static void start(Context context, List<String> paths) {
        Intent intent = new Intent(context, Compress_Activity.class);
        intent.putStringArrayListExtra(EXTRA_SOURCE_PATHS, new ArrayList<>(paths));
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_compress);


        ArrayList<String> extras = getIntent().getStringArrayListExtra(EXTRA_SOURCE_PATHS);
        if (extras != null) sourcePaths.addAll(extras);

        if (sourcePaths.isEmpty()) {
            Toast.makeText(this, "No items selected", Toast.LENGTH_SHORT).show();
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
        layoutSetup = findViewById(R.id.layoutCompressSetup);
        layoutProgress = findViewById(R.id.layoutCompressProgress);
        layoutDone = findViewById(R.id.layoutCompressDone);

        tvSelectedCount = findViewById(R.id.tvSelectedCount);
        ivFileIcon = findViewById(R.id.ivFileIcon);
        tvItemName = findViewById(R.id.tvItemName);
        tvItemSize = findViewById(R.id.tvItemSize);
        etArchiveName = findViewById(R.id.etArchiveName);
        tvDestName = findViewById(R.id.tvDestName);
        tvDestPath = findViewById(R.id.tvDestPath);
        btnCreate = findViewById(R.id.btnCreate);
        ivOptZip = findViewById(R.id.ivOptZip);
        ivLvlNormal = findViewById(R.id.ivLvlNormal);


        progressCircle = findViewById(R.id.progressCompressCircle);
        tvPercent = findViewById(R.id.tvCompressPercent);
        tvArchiveName = findViewById(R.id.tvCompressArchiveName);
        tvEntry = findViewById(R.id.tvCompressEntry);
        tvBytes = findViewById(R.id.tvCompressBytes);
        tvProgressDest = findViewById(R.id.tvCompressDest);
        btnCancel = findViewById(R.id.btnCancelCompress);

        tvDoneTitle = findViewById(R.id.tvCompressDoneTitle);
        tvDoneSummary = findViewById(R.id.tvCompressDoneSummary);
        btnOpenFolder = findViewById(R.id.btnOpenCompressFolder);
        btnDone = findViewById(R.id.btnCompressDone);
    }





    private void initData() {
        int count = sourcePaths.size();
        tvSelectedCount.setText(count == 1 ? "1 item selected" : count + " items selected");

        long totalSize = 0L;
        for (String p : sourcePaths) {
            totalSize += computeSize(new File(p));
        }

        if (count == 1) {
            File first = new File(sourcePaths.get(0));
            tvItemName.setText(first.getName());
            ivFileIcon.setImageResource(first.isDirectory() ? R.drawable.ic_folder : R.drawable.ic_file);
            etArchiveName.setText(stripExtension(first.getName()));
        } else {
            tvItemName.setText(count + " files/folders");
            ivFileIcon.setImageResource(R.drawable.ic_archive);
            etArchiveName.setText("Archive");
        }
        tvItemSize.setText(FileFormatHelper.formatBytes(totalSize));
        ivOptZip.setSelected(true);
        ivLvlNormal.setSelected(true);


        destinationDir = ArchiveStorageHelper.getDefaultDestination(sourcePaths);
        updateDestinationUi();
    }

    private void updateDestinationUi() {
        if (destinationDir == null) return;
        String name = destinationDir.getName();
        if (name == null || name.isEmpty()) name = "Internal Storage";
        tvDestName.setText(name);
        tvDestPath.setText(toDisplayPath(destinationDir));
    }

    private void setupListeners() {
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        View.OnClickListener openDest = v -> {
            ChooseDestinationBottomSheet sheet = ChooseDestinationBottomSheet.newInstance(
                    destinationDir,
                    folder -> {
                        destinationDir = folder;
                        updateDestinationUi();
                    }
            );
            sheet.show(getSupportFragmentManager(), "compress_dest");
        };
        findViewById(R.id.cardDestination).setOnClickListener(openDest);
        findViewById(R.id.btnChange).setOnClickListener(openDest);

        // MVP: ZIP only; 7Z/RAR/levels/password are coming soon
        View.OnClickListener comingSoon = v ->
                Toast.makeText(this, "Coming soon!", Toast.LENGTH_SHORT).show();
        findViewById(R.id.opt7z).setOnClickListener(comingSoon);
        findViewById(R.id.optRar).setOnClickListener(comingSoon);
        findViewById(R.id.lvlStore).setOnClickListener(comingSoon);
        findViewById(R.id.lvlFast).setOnClickListener(comingSoon);
        findViewById(R.id.lvlMax).setOnClickListener(comingSoon);
        findViewById(R.id.rowPassword).setOnClickListener(comingSoon);

        btnCreate.setOnClickListener(v -> startCompression());

        btnCancel.setOnClickListener(v -> {
            cancelled.set(true);
            btnCancel.setEnabled(false);
            btnCancel.setText("Cancelling...");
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
                if (isCompressing) {
                    cancelled.set(true);
                    Toast.makeText(Compress_Activity.this, "Cancelling compression...", Toast.LENGTH_SHORT).show();
                } else {
                    finish();
                }
            }
        });
    }

    private void startCompression() {
        if (isCompressing || destinationDir == null) return;

        String rawName = etArchiveName.getText() != null ? etArchiveName.getText().toString().trim() : "";
        if (rawName.isEmpty()) {
            etArchiveName.setError("Enter archive name");
            return;
        }

        isCompressing = true;
        cancelled.set(false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        btnCancel.setEnabled(true);
        btnCancel.setText("Cancel");
        progressCircle.setProgress(0);
        tvPercent.setText("0");
        tvArchiveName.setText(rawName + ".zip");
        tvProgressDest.setText("To " + toDisplayPath(destinationDir));

        showState(State.PROGRESS);

        final List<String> pathsCopy = new ArrayList<>(sourcePaths);
        final File destCopy = destinationDir;

        compressExecutor.execute(() -> {
            ZipCompressor compressor = new ZipCompressor();
            CompressReport report = compressor.compress(
                    pathsCopy,
                    destCopy,
                    rawName,
                    Deflater.DEFAULT_COMPRESSION,
                    cancelled,
                    (currentEntry, bytesDone, bytesTotal, percent) -> mainHandler.post(() -> {
                        progressCircle.setProgress(percent);
                        tvPercent.setText(String.valueOf(percent));
                        tvEntry.setText(currentEntry);
                        tvBytes.setText(FileFormatHelper.formatBytes(bytesDone)
                                + " of " + FileFormatHelper.formatBytes(bytesTotal));
                    })
            );

            mainHandler.post(() -> {
                isCompressing = false;
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                showDoneState(report);
            });
        });
    }

    private void showDoneState(CompressReport report) {
        showState(State.DONE);
        lastOutputPath = report.outputPath;

        if (report.cancelled) {
            tvDoneTitle.setText("Compression cancelled");
            tvDoneSummary.setText("No incomplete archive was saved.");
        } else if (!report.isSuccess()) {
            tvDoneTitle.setText("Compression failed");
            tvDoneSummary.setText(report.errorMessage != null ? report.errorMessage : "Unknown error");
        } else {
            File outFile = new File(report.outputPath);
            tvDoneTitle.setText("Archive created");
            tvDoneSummary.setText(outFile.getName() + " ("
                    + FileFormatHelper.formatBytes(report.compressedBytes)
                    + ") saved to " + toDisplayPath(destinationDir));

            RecentActivityManager.getInstance(this)
                    .recordCompress(outFile, RecentActionType.COMPRESSED_ZIP, report.compressedFiles);
        }
    }

    private void showState(State state) {
        layoutSetup.setVisibility(state == State.SETUP ? View.VISIBLE : View.GONE);
        layoutProgress.setVisibility(state == State.PROGRESS ? View.VISIBLE : View.GONE);
        layoutDone.setVisibility(state == State.DONE ? View.VISIBLE : View.GONE);
    }

    private long computeSize(File f) {
        if (f == null || !f.exists()) return 0L;
        if (!f.isDirectory()) return f.length();
        long sum = 0L;
        File[] children = f.listFiles();
        if (children != null) {
            for (File c : children) sum += computeSize(c);
        }
        return sum;
    }

    private String stripExtension(String name) {
        if (name == null) return "Archive";
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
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
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        compressExecutor.shutdownNow();
    }

    private enum State {
        SETUP,
        PROGRESS,
        DONE
    }




}