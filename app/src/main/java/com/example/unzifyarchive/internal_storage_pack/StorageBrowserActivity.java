package com.example.unzifyarchive.internal_storage_pack;


import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.unzifyarchive.R;
import com.example.unzifyarchive.extract_pack.ChooseDestinationBottomSheet;
import com.example.unzifyarchive.extract_pack.Extract_Activity;
import com.example.unzifyarchive.health_pack.Health_Activity;
import com.example.unzifyarchive.location_pack.FileEntryItem;
import com.example.unzifyarchive.location_pack.SortOption;
import com.example.unzifyarchive.location_pack.SortOrder;
import com.example.unzifyarchive.location_pack.StorageFileManager;
import com.example.unzifyarchive.compress_pack.Compress_Activity;
import com.example.unzifyarchive.more_pack.MoreActionsBottomSheet;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class StorageBrowserActivity extends AppCompatActivity implements FileEntryAdapter.Listener {

    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private StorageFileManager fileManager;
    private FileEntryAdapter fileAdapter;
    private BreadcrumbAdapter breadcrumbAdapter;

    private final List<File> folderStack = new ArrayList<>();
    private final List<FileEntryItem> currentItems = new ArrayList<>();
    private final Set<String> selectedPaths = new LinkedHashSet<>();

    private boolean showHidden = false;
    private SortOption sortOption = SortOption.NAME;
    private SortOrder sortOrder = SortOrder.ASC;

    private LinearLayout normalTopBar;
    private LinearLayout selectionTopBar;
    private TextView tvTitle;
    private TextView tvSelectedCount;
    private RecyclerView rvBreadcrumb;
    private RecyclerView rvFiles;
    private LinearLayout emptyStateLayout;
    private TextView tvEmptyTitle;
    private TextView tvEmptySubtitle;
    private ProgressBar progressBar;

    private LinearLayout bottomActionPanel;
    private TextView tvPanelTitle;
    private TextView tvPanelSubtitle;
    private View actionCompress;
    private View actionExtract;
    private View actionHealth;
    private View actionShare;
    private View actionMore;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_storage_browser);

        fileManager = new StorageFileManager();
        bindViews();
        setupLists();
        setupListeners();
        setupBackHandling();

        File root = fileManager.getInternalStorageRoot();
        folderStack.clear();
        folderStack.add(root);
        loadCurrentDirectory();

    }


    private void bindViews() {
        normalTopBar = findViewById(R.id.normalTopBar);
        selectionTopBar = findViewById(R.id.selectionTopBar);
        tvTitle = findViewById(R.id.tvTitle);
        tvSelectedCount = findViewById(R.id.tvSelectedCount);
        rvBreadcrumb = findViewById(R.id.rvBreadcrumb);
        rvFiles = findViewById(R.id.rvFiles);
        emptyStateLayout = findViewById(R.id.emptyStateLayout);
        tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        tvEmptySubtitle = findViewById(R.id.tvEmptySubtitle);
        progressBar = findViewById(R.id.progressBar);

        bottomActionPanel = findViewById(R.id.bottomActionPanel);
        tvPanelTitle = findViewById(R.id.tvPanelTitle);
        tvPanelSubtitle = findViewById(R.id.tvPanelSubtitle);
        actionCompress = findViewById(R.id.actionCompress);
        actionExtract = findViewById(R.id.actionExtract);
        actionHealth = findViewById(R.id.actionHealth);
        actionShare = findViewById(R.id.actionShare);
        actionMore = findViewById(R.id.actionMore);
    }




    private void setupLists() {
        breadcrumbAdapter = new BreadcrumbAdapter("Internal Storage", (index, directory) -> {
            if (index >= 0 && index < folderStack.size()) {
                folderStack.subList(index + 1, folderStack.size()).clear();
                clearSelection();
                loadCurrentDirectory();
            }
        });
        rvBreadcrumb.setLayoutManager(
                new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        );
        rvBreadcrumb.setAdapter(breadcrumbAdapter);

        fileAdapter = new FileEntryAdapter(this);
        rvFiles.setLayoutManager(new LinearLayoutManager(this));
        rvFiles.setAdapter(fileAdapter);
    }








    private void setupListeners() {
        findViewById(R.id.btnBack).setOnClickListener(v -> handleBack());
        findViewById(R.id.btnCloseSelection).setOnClickListener(v -> clearSelection());
        findViewById(R.id.btnClearSelection).setOnClickListener(v -> clearSelection());

        findViewById(R.id.btnSelectAll).setOnClickListener(v -> {
            selectedPaths.clear();
            for (FileEntryItem item : currentItems) {
                item.setSelected(true);
                selectedPaths.add(item.getPath());
            }
            refreshSelectionUi();
        });

        findViewById(R.id.btnSort).setOnClickListener(v -> showSortDialog());

        findViewById(R.id.btnSearch).setOnClickListener(v ->
                Toast.makeText(this, "Search wiring coming next", Toast.LENGTH_SHORT).show()
        );

        findViewById(R.id.btnMore).setOnClickListener(v -> {
            showHidden = !showHidden;
            Toast.makeText(
                    this,
                    showHidden ? "Showing hidden files" : "Hiding hidden files",
                    Toast.LENGTH_SHORT
            ).show();
            loadCurrentDirectory();
        });



        actionCompress.setOnClickListener(v -> {
            ArrayList<String> pathsToCompress = new ArrayList<>();
            for (FileEntryItem item : currentItems) {
                if (item != null && item.isSelected() && item.getPath() != null && !item.getPath().isEmpty()) {
                    pathsToCompress.add(item.getPath());
                }
            }

            if (pathsToCompress.isEmpty()) {
                Toast.makeText(StorageBrowserActivity.this, "Select at least one file or folder", Toast.LENGTH_SHORT).show();
                return;
            }

            Intent intent = new Intent(StorageBrowserActivity.this, Compress_Activity.class);
            intent.putStringArrayListExtra(Compress_Activity.EXTRA_SOURCE_PATHS, pathsToCompress);
            startActivity(intent);
        });





        actionExtract.setOnClickListener(v -> {
            List<String> selectedArchives = new ArrayList<>();
            for (FileEntryItem item : currentItems) {
                if (item.isSelected() && item.isArchive()) {
                    selectedArchives.add(item.getPath());
                }
            }
            if (selectedArchives.isEmpty()) {
                Toast.makeText(this, "Select at least one archive", Toast.LENGTH_SHORT).show();
                return;
            }
            Extract_Activity.start(this, selectedArchives);
        });



        actionHealth.setOnClickListener(v -> {
            List<String> selectedArchives = new ArrayList<>();
            for (FileEntryItem item : currentItems) {
                if (item != null && item.isSelected() && item.isArchive() && item.getPath() != null) {
                    selectedArchives.add(item.getPath());
                }
            }
            if (selectedArchives.isEmpty()) {
                Toast.makeText(this, "Select at least one archive", Toast.LENGTH_SHORT).show();
                return;
            }
            Health_Activity.start(this, selectedArchives);
        });



        actionShare.setOnClickListener(v -> {
            ArrayList<Uri> uris = new ArrayList<>();
            String authority = getPackageName() + ".fileprovider";

            for (FileEntryItem item : currentItems) {
                if (item == null || !item.isSelected() || item.isDirectory()) continue;
                String path = item.getPath();
                if (path == null || path.isEmpty()) continue;

                File file = new File(path);
                if (!file.exists()) continue;

                try {
                    Uri uri = FileProvider.getUriForFile(this, authority, file);
                    uris.add(uri);
                } catch (IllegalArgumentException e) {
                    Toast.makeText(this, "Cannot share: " + file.getName(), Toast.LENGTH_SHORT).show();
                }
            }

            if (uris.isEmpty()) {
                Toast.makeText(this, "Select at least one file to share", Toast.LENGTH_SHORT).show();
                return;
            }

            Intent shareIntent;
            if (uris.size() == 1) {
                shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("*/*");
                shareIntent.putExtra(Intent.EXTRA_STREAM, uris.get(0));
            } else {
                shareIntent = new Intent(Intent.ACTION_SEND_MULTIPLE);
                shareIntent.setType("*/*");
                shareIntent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
            }

            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(shareIntent, "Share files");
            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(chooser);
        });



        actionMore.setOnClickListener(v -> {
            List<FileEntryItem> selectedItems = new ArrayList<>();
            for (FileEntryItem item : currentItems) {
                if (item != null && item.isSelected()) {
                    selectedItems.add(item);
                }
            }

            if (selectedItems.isEmpty()) {
                Toast.makeText(this, "Select at least one item", Toast.LENGTH_SHORT).show();
                return;
            }

            MoreActionsBottomSheet sheet = MoreActionsBottomSheet.newInstance(selectedItems);
            sheet.setOnActionSelectedListener((action, items) -> handleMoreAction(action, items));
            sheet.show(getSupportFragmentManager(), "more_actions");
        });

    }








    // handle more action code ---------------------------------------------------------------------------------------------------------



    private void handleMoreAction(MoreActionsBottomSheet.Action action, List<FileEntryItem> items) {
        if (items == null || items.isEmpty()) return;

        switch (action) {
            case COPY:
                startCopyFlow(items.get(0));
                break;
            case MOVE:
                startMoveFlow(items);
                break;
            case RENAME:
                startRenameFlow(items.get(0));
                break;
            case PROPERTIES:
                startPropertiesFlow(items.get(0));
                break;
            case DELETE:
                startDeleteFlow(items);
                break;
        }
    }










    // copy code ------------------------------------------------------------------------------------------------------------------------

    private void startCopyFlow(FileEntryItem targetItem) {
        if (targetItem == null || targetItem.getPath() == null) return;
        File sourceFile = new File(targetItem.getPath());
        if (!sourceFile.exists() || sourceFile.isDirectory()) {
            Toast.makeText(this, "Copy is only available for files", Toast.LENGTH_SHORT).show();
            return;
        }

        File initialDir = folderStack.isEmpty()
                ? fileManager.getInternalStorageRoot()
                : folderStack.get(folderStack.size() - 1);

        ChooseDestinationBottomSheet sheet = ChooseDestinationBottomSheet.newInstance(
                initialDir,
                destDir -> performCopyInBackground(sourceFile, destDir)
        );
        sheet.show(getSupportFragmentManager(), "copy_dest");
    }

    private void performCopyInBackground(File sourceFile, File destDir) {
        if (destDir == null || (!destDir.exists() && !destDir.mkdirs())) {
            Toast.makeText(this, "Invalid destination folder", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!destDir.canWrite()) {
            Toast.makeText(this, "Cannot write to this folder", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);

        ioExecutor.execute(() -> {
            File targetFile = resolveUniqueTargetFile(destDir, sourceFile.getName());
            boolean ok = copyStream(sourceFile, targetFile);

            mainHandler.post(() -> {
                progressBar.setVisibility(View.GONE);
                if (!ok) {
                    Toast.makeText(this, "Copy failed", Toast.LENGTH_SHORT).show();
                    return;
                }
                Toast.makeText(this, "Copied to " + destDir.getName(), Toast.LENGTH_SHORT).show();
                clearSelection();
                loadCurrentDirectory();
            });
        });
    }

    private boolean copyStream(File src, File dst) {
        File tempFile = new File(dst.getParentFile(), dst.getName() + ".tmp");
        byte[] buffer = new byte[128 * 1024];

        try (java.io.InputStream in = new java.io.BufferedInputStream(new java.io.FileInputStream(src), buffer.length);
             java.io.OutputStream out = new java.io.BufferedOutputStream(new java.io.FileOutputStream(tempFile), buffer.length)) {
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            out.flush();
            if (!tempFile.renameTo(dst)) {
                if (dst.exists() && !dst.delete()) return false;
                return tempFile.renameTo(dst);
            }
            return true;
        } catch (Exception e) {
            if (tempFile.exists()) {
                //noinspection ResultIgnored
                tempFile.delete();
            }
            return false;
        }
    }

    private File resolveUniqueTargetFile(File dir, String fileName) {
        File candidate = new File(dir, fileName);
        if (!candidate.exists()) return candidate;

        int dot = fileName.lastIndexOf('.');
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        String ext = dot > 0 ? fileName.substring(dot) : "";

        int index = 1;
        while (candidate.exists() && index < 1000) {
            candidate = new File(dir, base + " (" + index + ")" + ext);
            index++;
        }
        return candidate;
    }


















    // move code -------------------------------------------------------------------------------------------------------------------------------------


    private void startMoveFlow(List<FileEntryItem> targets) {
        if (targets == null || targets.isEmpty()) return;

        List<File> sourceFiles = new ArrayList<>();
        for (FileEntryItem item : targets) {
            if (item == null || item.getPath() == null) continue;
            File f = new File(item.getPath());
            if (f.exists()) sourceFiles.add(f);
        }

        if (sourceFiles.isEmpty()) {
            Toast.makeText(this, "No valid items to move", Toast.LENGTH_SHORT).show();
            return;
        }

        File initialDir = folderStack.isEmpty()
                ? fileManager.getInternalStorageRoot()
                : folderStack.get(folderStack.size() - 1);

        ChooseDestinationBottomSheet sheet = ChooseDestinationBottomSheet.newInstance(
                initialDir,
                destDir -> performMoveInBackground(sourceFiles, destDir)
        );
        sheet.show(getSupportFragmentManager(), "move_dest");
    }

    private void performMoveInBackground(List<File> sources, File destDir) {
        if (destDir == null || (!destDir.exists() && !destDir.mkdirs())) {
            Toast.makeText(this, "Invalid destination folder", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!destDir.canWrite()) {
            Toast.makeText(this, "Cannot write to this folder", Toast.LENGTH_SHORT).show();
            return;
        }

        progressBar.setVisibility(View.VISIBLE);

        ioExecutor.execute(() -> {
            int movedCount = 0;
            int skippedOrFailed = 0;

            for (File src : sources) {
                if (!src.exists()) {
                    skippedOrFailed++;
                    continue;
                }

                // ফোল্ডারকে নিজের ভেতরে বা নিজের সমান ফোল্ডারে মুভ করা আটকাও
                if (isSameOrDescendant(destDir, src)) {
                    skippedOrFailed++;
                    continue;
                }

                // ইতিমধ্যেই একই প্যারেন্টে থাকলে স্কিপ করো
                File srcParent = src.getParentFile();
                if (srcParent != null && sameCanonicalPath(srcParent, destDir)) {
                    continue;
                }

                File target = resolveUniqueTargetFile(destDir, src.getName());

                // ১. দ্রুত renameTo চেষ্টা
                if (src.renameTo(target)) {
                    movedCount++;
                    continue;
                }

                // ২. fallback: recursive copy + delete
                boolean copied = copyRecursive(src, target);
                if (copied && deleteRecursive(src)) {
                    movedCount++;
                } else {
                    // আধা-কপি হয়ে থাকলে পরিষ্কার করো
                    if (target.exists()) deleteRecursive(target);
                    skippedOrFailed++;
                }
            }

            final int finalMoved = movedCount;
            final int finalFailed = skippedOrFailed;

            mainHandler.post(() -> {
                progressBar.setVisibility(View.GONE);
                if (finalMoved > 0 && finalFailed == 0) {
                    Toast.makeText(this, "Moved " + finalMoved + " item(s)", Toast.LENGTH_SHORT).show();
                } else if (finalMoved > 0) {
                    Toast.makeText(this, "Moved " + finalMoved + ", failed/skipped " + finalFailed, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Move failed or skipped", Toast.LENGTH_SHORT).show();
                }
                clearSelection();
                loadCurrentDirectory();
            });
        });
    }

    private boolean isSameOrDescendant(File candidateDest, File sourceDir) {
        if (!sourceDir.isDirectory()) return false;
        try {
            String destPath = candidateDest.getCanonicalPath();
            String srcPath = sourceDir.getCanonicalPath();
            return destPath.equals(srcPath) || destPath.startsWith(srcPath + File.separator);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean sameCanonicalPath(File a, File b) {
        try {
            return a.getCanonicalPath().equals(b.getCanonicalPath());
        } catch (Exception e) {
            return a.getAbsolutePath().equals(b.getAbsolutePath());
        }
    }

    private boolean copyRecursive(File src, File dst) {
        if (src.isDirectory()) {
            if (!dst.exists() && !dst.mkdirs()) return false;
            File[] children = src.listFiles();
            if (children == null) return false;
            for (File child : children) {
                if (!copyRecursive(child, new File(dst, child.getName()))) {
                    return false;
                }
            }
            return true;
        } else {
            return copyStream(src, dst);
        }
    }

    private boolean deleteRecursive(File target) {
        if (target == null || !target.exists()) return true;
        if (target.isDirectory()) {
            File[] children = target.listFiles();
            if (children != null) {
                for (File child : children) {
                    if (!deleteRecursive(child)) return false;
                }
            }
        }
        return target.delete();
    }
















    // rename folder or file -------------------------------------------------------------------------------------------------------------------

    private void startRenameFlow(FileEntryItem targetItem) {
        if (targetItem == null || targetItem.getPath() == null) return;
        File sourceFile = new File(targetItem.getPath());
        if (!sourceFile.exists()) {
            Toast.makeText(this, "Item no longer exists", Toast.LENGTH_SHORT).show();
            return;
        }

        String currentName = sourceFile.getName();
        boolean isFile = sourceFile.isFile();
        int dotIndex = isFile ? currentName.lastIndexOf('.') : -1;
        final String baseName = dotIndex > 0 ? currentName.substring(0, dotIndex) : currentName;
        final String extension = dotIndex > 0 ? currentName.substring(dotIndex) : "";

        android.widget.EditText input = new android.widget.EditText(this);
        input.setText(baseName);
        input.setSelection(baseName.length());
        input.setSingleLine(true);

        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        android.widget.FrameLayout container = new android.widget.FrameLayout(this);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Rename")
                .setMessage(isFile && !extension.isEmpty() ? "Extension: " + extension : null)
                .setView(container)
                .setPositiveButton("Rename", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String rawName = input.getText() != null ? input.getText().toString().trim() : "";
            if (rawName.isEmpty()) {
                input.setError("Name cannot be empty");
                return;
            }
            if (rawName.matches(".*[\\\\/:*?\"<>|].*")) {
                input.setError("Invalid characters in name");
                return;
            }

            String finalName = isFile ? (rawName + extension) : rawName;
            if (finalName.equals(currentName)) {
                dialog.dismiss();
                return;
            }

            File parent = sourceFile.getParentFile();
            if (parent == null || !parent.canWrite()) {
                Toast.makeText(this, "Cannot rename in this folder", Toast.LENGTH_SHORT).show();
                return;
            }

            File destFile = new File(parent, finalName);
            if (destFile.exists()) {
                input.setError("An item with this name already exists");
                return;
            }

            dialog.dismiss();
            performRenameInBackground(sourceFile, destFile);
        }));

        dialog.show();
    }

    private void performRenameInBackground(File sourceFile, File destFile) {
        progressBar.setVisibility(View.VISIBLE);

        ioExecutor.execute(() -> {
            boolean renamed = sourceFile.renameTo(destFile);

            mainHandler.post(() -> {
                progressBar.setVisibility(View.GONE);
                if (renamed) {
                    Toast.makeText(this, "Renamed to " + destFile.getName(), Toast.LENGTH_SHORT).show();
                    clearSelection();
                    loadCurrentDirectory();
                } else {
                    Toast.makeText(this, "Rename failed", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }










// properties code ------------------------------------------------------------------------------------------------------------------------


    private void startPropertiesFlow(FileEntryItem targetItem) {
        if (targetItem == null || targetItem.getPath() == null) return;
        File target = new File(targetItem.getPath());
        if (!target.exists()) {
            Toast.makeText(this, "Item no longer exists", Toast.LENGTH_SHORT).show();
            return;
        }

        boolean isDir = target.isDirectory();
        String modifiedStr = android.text.format.DateFormat.format(
                "dd MMM yyyy, hh:mm a", target.lastModified()
        ).toString();

        String initialMessage = "Name: " + target.getName()
                + "\nType: " + (isDir ? "Folder" : getFileExtensionLabel(target.getName()))
                + "\nSize: " + (isDir ? "Calculating..." : FileFormatHelper.formatBytes(target.length()))
                + "\nLocation: " + (target.getParent() != null ? target.getParent() : target.getAbsolutePath())
                + "\nModified: " + modifiedStr;

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Properties")
                .setMessage(initialMessage)
                .setPositiveButton("OK", null)
                .show();

        if (!isDir) return;

        ioExecutor.execute(() -> {
            FolderStats stats = computeFolderStats(target);
            String updatedMessage = "Name: " + target.getName()
                    + "\nType: Folder"
                    + "\nSize: " + FileFormatHelper.formatBytes(stats.totalBytes)
                    + "\nContains: " + stats.fileCount + " files, " + stats.folderCount + " folders"
                    + "\nLocation: " + (target.getParent() != null ? target.getParent() : target.getAbsolutePath())
                    + "\nModified: " + modifiedStr;

            mainHandler.post(() -> {
                if (dialog.isShowing()) {
                    dialog.setMessage(updatedMessage);
                }
            });
        });
    }

    private String getFileExtensionLabel(String name) {
        int dot = name.lastIndexOf('.');
        if (dot > 0 && dot < name.length() - 1) {
            return name.substring(dot + 1).toUpperCase(java.util.Locale.ROOT) + " file";
        }
        return "File";
    }

    private FolderStats computeFolderStats(File dir) {
        FolderStats stats = new FolderStats();
        File[] children = dir.listFiles();
        if (children == null) return stats;

        for (File child : children) {
            if (child.isDirectory()) {
                stats.folderCount++;
                FolderStats sub = computeFolderStats(child);
                stats.totalBytes += sub.totalBytes;
                stats.fileCount += sub.fileCount;
                stats.folderCount += sub.folderCount;
            } else {
                stats.fileCount++;
                stats.totalBytes += child.length();
            }
        }
        return stats;
    }

    private static class FolderStats {
        long totalBytes = 0L;
        int fileCount = 0;
        int folderCount = 0;
    }









    // delete code ----------------------------------------------------------------------------------------------------------------------


    private void startDeleteFlow(List<FileEntryItem> targets) {
        if (targets == null || targets.isEmpty()) return;

        List<File> filesToDelete = new ArrayList<>();
        for (FileEntryItem item : targets) {
            if (item == null || item.getPath() == null) continue;
            File f = new File(item.getPath());
            if (f.exists()) filesToDelete.add(f);
        }

        if (filesToDelete.isEmpty()) {
            Toast.makeText(this, "No valid items to delete", Toast.LENGTH_SHORT).show();
            return;
        }

        int count = filesToDelete.size();
        String title = count == 1 ? "Delete 1 item?" : "Delete " + count + " items?";
        String message = count == 1
                ? filesToDelete.get(0).getName() + " will be permanently removed."
                : "Selected files and folders will be permanently removed.";

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("Delete", (dialog, which) -> performDeleteInBackground(filesToDelete))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void performDeleteInBackground(List<File> targets) {
        progressBar.setVisibility(View.VISIBLE);

        ioExecutor.execute(() -> {
            int deletedCount = 0;
            int failedCount = 0;

            for (File target : targets) {
                if (!target.exists()) continue;
                if (deleteRecursive(target)) {
                    deletedCount++;
                } else {
                    failedCount++;
                }
            }

            final int finalDeleted = deletedCount;
            final int finalFailed = failedCount;

            mainHandler.post(() -> {
                progressBar.setVisibility(View.GONE);
                if (finalFailed == 0 && finalDeleted > 0) {
                    Toast.makeText(this, "Deleted " + finalDeleted + " item(s)", Toast.LENGTH_SHORT).show();
                } else if (finalDeleted > 0) {
                    Toast.makeText(this, "Deleted " + finalDeleted + ", failed " + finalFailed, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Could not delete selected items", Toast.LENGTH_SHORT).show();
                }
                clearSelection();
                loadCurrentDirectory();
            });
        });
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
        if (!selectedPaths.isEmpty()) {
            clearSelection();
            return;
        }
        if (folderStack.size() > 1) {
            folderStack.remove(folderStack.size() - 1);
            loadCurrentDirectory();
        } else {
            finish();
        }
    }

    private void showSortDialog() {
        String[] labels = {
                "Name (A–Z)",
                "Name (Z–A)",
                "Type (A–Z)",
                "Size (Smallest first)",
                "Size (Largest first)",
                "Date (Oldest first)",
                "Date (Newest first)"
        };

        new AlertDialog.Builder(this)
                .setTitle("Sort by")
                .setItems(labels, (dialog, which) -> {
                    switch (which) {
                        case 0: sortOption = SortOption.NAME; sortOrder = SortOrder.ASC; break;
                        case 1: sortOption = SortOption.NAME; sortOrder = SortOrder.DESC; break;
                        case 2: sortOption = SortOption.TYPE; sortOrder = SortOrder.ASC; break;
                        case 3: sortOption = SortOption.SIZE; sortOrder = SortOrder.ASC; break;
                        case 4: sortOption = SortOption.SIZE; sortOrder = SortOrder.DESC; break;
                        case 5: sortOption = SortOption.DATE; sortOrder = SortOrder.ASC; break;
                        case 6: sortOption = SortOption.DATE; sortOrder = SortOrder.DESC; break;
                    }
                    loadCurrentDirectory();
                })
                .show();
    }

    private void loadCurrentDirectory() {
        if (folderStack.isEmpty()) return;
        File currentDir = folderStack.get(folderStack.size() - 1);

        tvTitle.setText(folderStack.size() == 1 ? "Internal Storage" : currentDir.getName());
        breadcrumbAdapter.submitCrumbs(folderStack);
        rvBreadcrumb.scrollToPosition(Math.max(0, folderStack.size() - 1));

        progressBar.setVisibility(View.VISIBLE);
        emptyStateLayout.setVisibility(View.GONE);

        final boolean hiddenFlag = showHidden;
        final SortOption opt = sortOption;
        final SortOrder ord = sortOrder;
        final Set<String> selSnapshot = new LinkedHashSet<>(selectedPaths);

        ioExecutor.execute(() -> {
            StorageFileManager.ScanResult result =
                    fileManager.listDirectory(currentDir, hiddenFlag, opt, ord, selSnapshot);

            mainHandler.post(() -> {
                progressBar.setVisibility(View.GONE);
                currentItems.clear();
                currentItems.addAll(result.items);

                if (result.accessDenied) {
                    emptyStateLayout.setVisibility(View.VISIBLE);
                    tvEmptyTitle.setText("Restricted folder");
                    tvEmptySubtitle.setText("Android restricts access to this directory.");
                    fileAdapter.submitList(new ArrayList<>(), !selectedPaths.isEmpty());
                } else if (currentItems.isEmpty()) {
                    emptyStateLayout.setVisibility(View.VISIBLE);
                    tvEmptyTitle.setText("This folder is empty");
                    tvEmptySubtitle.setText("No files or subfolders found here.");
                    fileAdapter.submitList(new ArrayList<>(), !selectedPaths.isEmpty());
                } else {
                    emptyStateLayout.setVisibility(View.GONE);
                    refreshSelectionUi();
                }
            });
        });
    }







    private void clearSelection() {
        selectedPaths.clear();
        for (FileEntryItem item : currentItems) {
            item.setSelected(false);
        }
        refreshSelectionUi();
    }

    private void refreshSelectionUi() {
        int count = selectedPaths.size();
        boolean inSelection = count > 0;

        // 1. currentItems-এর প্রতিটা আইটেমের selected state সিঙ্ক করো
        for (FileEntryItem item : currentItems) {
            item.setSelected(selectedPaths.contains(item.getPath()));
        }

        // 2. Top bar ও Bottom panel visibility আপডেট করো
        normalTopBar.setVisibility(inSelection ? View.GONE : View.VISIBLE);
        selectionTopBar.setVisibility(inSelection ? View.VISIBLE : View.GONE);
        bottomActionPanel.setVisibility(inSelection ? View.VISIBLE : View.GONE);

        // 3. Adapter-এ নতুন list snapshot পাঠাও (DiffUtil যেন change ধরে)
        fileAdapter.submitList(new ArrayList<>(currentItems), inSelection);

        if (!inSelection) return;

        String label = count + " selected";
        tvSelectedCount.setText(label);
        tvPanelTitle.setText(label);

        FileEntryItem firstSelected = null;
        int archiveCount = 0;
        int fileCount = 0;

        for (FileEntryItem item : currentItems) {
            if (item.isSelected()) {
                if (firstSelected == null) firstSelected = item;
                if (!item.isDirectory()) fileCount++;
                if (item.isArchive()) archiveCount++;
            }
        }

        tvPanelSubtitle.setText(firstSelected != null ? firstSelected.getName() : "");

        boolean canCompress = count >= 1;
        boolean canExtract = archiveCount > 0;
        boolean canHealth = count == 1 && archiveCount == 1;
        boolean canShare = fileCount > 0;

        setActionEnabled(actionCompress, canCompress);
        setActionEnabled(actionExtract, canExtract);
        setActionEnabled(actionHealth, canHealth);
        setActionEnabled(actionShare, canShare);
        setActionEnabled(actionMore, count >= 1);
    }


    private void setActionEnabled(View actionView, boolean enabled) {
        actionView.setEnabled(enabled);
        actionView.setAlpha(enabled ? 1.0f : 0.38f);
    }

    @Override
    public void onItemOpen(FileEntryItem item) {
        if (item.isDirectory()) {
            if (item.isRestricted()) {
                Toast.makeText(this, "Restricted folder", Toast.LENGTH_SHORT).show();
                return;
            }
            folderStack.add(new File(item.getPath()));
            loadCurrentDirectory();
        } else {
            Toast.makeText(this, "Open: " + item.getName(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onItemToggleSelect(FileEntryItem item) {
        String path = item.getPath();
        if (selectedPaths.contains(path)) {
            selectedPaths.remove(path);
        } else {
            selectedPaths.add(path);
        }
        refreshSelectionUi();
    }

    @Override
    public void onItemLongPress(FileEntryItem item) {
        if (!selectedPaths.contains(item.getPath())) {
            selectedPaths.add(item.getPath());
            refreshSelectionUi();
        }
    }



    @Override
    protected void onDestroy() {
        super.onDestroy();
        ioExecutor.shutdownNow();
    }


}