package com.example.unzifyarchive.browse_pack;

import android.content.ContentResolver;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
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
import com.example.unzifyarchive.compress_pack.Compress_Activity;
import com.example.unzifyarchive.extract_pack.ChooseDestinationBottomSheet;
import com.example.unzifyarchive.extract_pack.Extract_Activity;
import com.example.unzifyarchive.health_pack.Health_Activity;
import com.example.unzifyarchive.internal_storage_pack.FileEntryAdapter;
import com.example.unzifyarchive.internal_storage_pack.FileFormatHelper;
import com.example.unzifyarchive.location_pack.FileEntryItem;
import com.example.unzifyarchive.more_pack.MoreActionsBottomSheet;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BrowseCategoryActivity extends AppCompatActivity implements FileEntryAdapter.Listener {

    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private BrowseCategory category = BrowseCategory.ARCHIVES;

    // Top bars
    private LinearLayout topBarNormal;
    private LinearLayout topBarSelection;
    private TextView tvCategoryTitle;
    private TextView tvSelectionCountTop;
    private ImageButton btnBack;
    private ImageButton btnSortMenu;
    private ImageButton btnCloseSelection;
    private TextView btnSelectionMenu;

    // List & states
    private ProgressBar progressBar;
    private RecyclerView rvFiles;
    private TextView tvEmpty;

    // Bottom action panel
    private LinearLayout bottomActionPanel;
    private TextView tvPanelTitle;
    private TextView tvPanelSubtitle;
    private TextView btnClearSelection;
    private LinearLayout actionCompress;
    private LinearLayout actionExtract;
    private LinearLayout actionHealth;
    private LinearLayout actionShare;
    private LinearLayout actionMore;

    private FileEntryAdapter adapter;
    private final List<FileEntryItem> currentItems = new ArrayList<>();
    private final Set<String> selectedPaths = new HashSet<>();

    private boolean sortByName = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_browse_category);

        category = BrowseCategory.fromExtra(getIntent().getStringExtra(BrowseCategory.EXTRA_CATEGORY));

        bindViews();
        setupRecyclerView();
        setupClicks();

        tvCategoryTitle.setText(category.getTitle());
        loadCategoryFiles();



    }


    @Override
    protected void onResume() {
        super.onResume();
        if (!currentItems.isEmpty()) {
            loadCategoryFiles();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        ioExecutor.shutdownNow();
    }



    private void bindViews() {
        topBarNormal = findViewById(R.id.topBarNormal);
        topBarSelection = findViewById(R.id.topBarSelection);
        tvCategoryTitle = findViewById(R.id.tvCategoryTitle);
        tvSelectionCountTop = findViewById(R.id.tvSelectionCountTop);
        btnBack = findViewById(R.id.btnBack);
        btnSortMenu = findViewById(R.id.btnSortMenu);
        btnCloseSelection = findViewById(R.id.btnCloseSelection);
        btnSelectionMenu = findViewById(R.id.btnSelectAll);

        progressBar = findViewById(R.id.progressBar);
        rvFiles = findViewById(R.id.rvFiles);
        tvEmpty = findViewById(R.id.tvEmpty);

        bottomActionPanel = findViewById(R.id.bottomActionPanel);
        tvPanelTitle = findViewById(R.id.tvPanelTitle);
        tvPanelSubtitle = findViewById(R.id.tvPanelSubtitle);
        btnClearSelection = findViewById(R.id.btnClearSelection);

        actionCompress = findViewById(R.id.actionCompress);
        actionExtract = findViewById(R.id.actionExtract);
        actionHealth = findViewById(R.id.actionHealth);
        actionShare = findViewById(R.id.actionShare);
        actionMore = findViewById(R.id.actionMore);
    }

    private void setupRecyclerView() {
        adapter = new FileEntryAdapter(this);
        rvFiles.setLayoutManager(new LinearLayoutManager(this));
        rvFiles.setAdapter(adapter);
    }




    private void setupClicks() {
        btnBack.setOnClickListener(v -> finish());
        btnCloseSelection.setOnClickListener(v -> clearSelection());
        btnClearSelection.setOnClickListener(v -> clearSelection());

        btnSortMenu.setOnClickListener(v -> {
            sortByName = !sortByName;
            Toast.makeText(this, sortByName ? "Sorted by name" : "Sorted by newest", Toast.LENGTH_SHORT).show();
            sortAndSubmit();
        });

        btnSelectionMenu.setOnClickListener(v -> {
            if (selectedPaths.size() == currentItems.size() && !currentItems.isEmpty()) {
                clearSelection();
            } else {
                selectedPaths.clear();
                for (FileEntryItem item : currentItems) {
                    if (item.getPath() != null) selectedPaths.add(item.getPath());
                }
                syncSelectionAndUi();
            }
        });

        actionCompress.setOnClickListener(v -> {
            ArrayList<String> pathsToCompress = new ArrayList<>();
            for (FileEntryItem item : getSelectedItems()) {
                if (item != null && item.getPath() != null && !item.getPath().isEmpty()) {
                    pathsToCompress.add(item.getPath());
                }
            }

            if (pathsToCompress.isEmpty()) {
                Toast.makeText(BrowseCategoryActivity.this, "Select at least one file or folder", Toast.LENGTH_SHORT).show();
                return;
            }

            Intent intent = new Intent(BrowseCategoryActivity.this, Compress_Activity.class);
            intent.putStringArrayListExtra(Compress_Activity.EXTRA_SOURCE_PATHS, pathsToCompress);
            startActivity(intent);
        });

        actionExtract.setOnClickListener(v -> {
            List<String> selectedArchives = new ArrayList<>();
            for (FileEntryItem item : getSelectedItems()) {
                if (item != null && item.isArchive() && item.getPath() != null && !item.getPath().isEmpty()) {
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
            for (FileEntryItem item : getSelectedItems()) {
                if (item != null && item.isArchive() && item.getPath() != null && !item.getPath().isEmpty()) {
                    selectedArchives.add(item.getPath());
                }
            }

            if (selectedArchives.isEmpty()) {
                Toast.makeText(this, "Select at least one archive", Toast.LENGTH_SHORT).show();
                return;
            }

            Health_Activity.start(this, selectedArchives);
        });

        actionShare.setOnClickListener(v -> shareSelectedItems());

        actionMore.setOnClickListener(v -> {
            List<FileEntryItem> selected = getSelectedItems();
            if (selected.isEmpty()) return;

            MoreActionsBottomSheet sheet = MoreActionsBottomSheet.newInstance(selected);
            sheet.setOnActionSelectedListener(this::handleMoreAction);
            sheet.show(getSupportFragmentManager(), "browse_more_actions");
        });
    }









    private void loadCategoryFiles() {
        progressBar.setVisibility(View.VISIBLE);

        ioExecutor.execute(() -> {
            Map<String, FileEntryItem> uniqueByPath = new LinkedHashMap<>();

            switch (category) {
                case DOWNLOADS:
                    collectFromFolder(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), uniqueByPath, false);
                    break;

                case PICTURES:
                    collectFromMediaStore(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, uniqueByPath);
                    collectFromFolder(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), uniqueByPath, true);
                    collectFromFolder(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM), uniqueByPath, true);
                    break;

                case VIDEOS:
                    collectFromMediaStore(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, uniqueByPath);
                    collectFromFolder(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), uniqueByPath, true);
                    break;

                case AUDIO:
                    collectFromMediaStore(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, uniqueByPath);
                    collectFromFolder(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), uniqueByPath, true);
                    break;

                case ARCHIVES:
                case DOCUMENTS:
                case APKS:
                case OTHER:
                default:
                    collectFromMediaStoreFiles(uniqueByPath);
                    collectFromFolder(Environment.getExternalStorageDirectory(), uniqueByPath, true);
                    break;
            }

            List<FileEntryItem> filtered = new ArrayList<>();
            for (FileEntryItem item : uniqueByPath.values()) {
                if (item.isDirectory()) continue;
                if (matchesCategory(item.getName())) {
                    filtered.add(item);
                }
            }

            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                progressBar.setVisibility(View.GONE);
                currentItems.clear();
                currentItems.addAll(filtered);
                sortAndSubmit();
            });
        });
    }





    private boolean matchesCategory(String name) {
        if (name == null) return false;
        switch (category) {
            case DOWNLOADS:
                return true;
            case OTHER:
                return !BrowseCategory.isKnownCategorizedFile(name);
            default:
                return category.matchesExtension(name);
        }
    }

    private void collectFromMediaStore(Uri contentUri, Map<String, FileEntryItem> out) {
        ContentResolver resolver = getContentResolver();
        String[] projection = new String[]{MediaStore.MediaColumns.DATA};
        try (Cursor cursor = resolver.query(contentUri, projection, null, null, null)) {
            if (cursor == null) return;
            int dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA);
            if (dataIdx < 0) return;
            while (cursor.moveToNext()) {
                String path = cursor.getString(dataIdx);
                addFileIfValid(path, out);
            }
        } catch (Exception ignored) {
        }
    }

    private void collectFromMediaStoreFiles(Map<String, FileEntryItem> out) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return;
        ContentResolver resolver = getContentResolver();
        Uri filesUri = MediaStore.Files.getContentUri("external");
        String[] projection = new String[]{MediaStore.MediaColumns.DATA};
        try (Cursor cursor = resolver.query(filesUri, projection, null, null, null)) {
            if (cursor == null) return;
            int dataIdx = cursor.getColumnIndex(MediaStore.MediaColumns.DATA);
            if (dataIdx < 0) return;
            while (cursor.moveToNext()) {
                String path = cursor.getString(dataIdx);
                addFileIfValid(path, out);
            }
        } catch (Exception ignored) {
        }
    }




    private void collectFromFolder(File dir, Map<String, FileEntryItem> out, boolean recursive) {
        if (dir == null || !dir.exists() || !dir.isDirectory()) return;
        File[] children = dir.listFiles();
        if (children == null) return;

        for (File child : children) {
            if (child.isDirectory()) {
                if (recursive && !child.getName().startsWith(".")) {
                    collectFromFolder(child, out, true);
                }
            } else {
                addFileIfValid(child.getAbsolutePath(), out);
            }
        }
    }

    private void addFileIfValid(String path, Map<String, FileEntryItem> out) {
        if (path == null || path.isEmpty() || out.containsKey(path)) return;
        File f = new File(path);
        if (!f.exists() || !f.isFile()) return;
        out.put(path, FileEntryItem.fromFile(f));
    }

    private void sortAndSubmit() {
        Comparator<FileEntryItem> comparator = sortByName
                ? (a, b) -> a.getName().compareToIgnoreCase(b.getName())
                : (a, b) -> Long.compare(b.getLastModifiedMs(), a.getLastModifiedMs());
        Collections.sort(currentItems, comparator);
        syncSelectionAndUi();
    }






    private void syncSelectionAndUi() {
        for (FileEntryItem item : currentItems) {
            item.setSelected(item.getPath() != null && selectedPaths.contains(item.getPath()));
        }

        boolean inSelection = !selectedPaths.isEmpty();
        adapter.submitList(currentItems, inSelection);

        tvEmpty.setVisibility(currentItems.isEmpty() ? View.VISIBLE : View.GONE);
        topBarNormal.setVisibility(inSelection ? View.GONE : View.VISIBLE);
        topBarSelection.setVisibility(inSelection ? View.VISIBLE : View.GONE);
        bottomActionPanel.setVisibility(inSelection ? View.VISIBLE : View.GONE);

        if (inSelection) {
            List<FileEntryItem> selected = getSelectedItems();
            int count = selected.size();
            tvSelectionCountTop.setText(count + " selected");
            tvPanelTitle.setText(count + " selected");
            tvPanelSubtitle.setText(count == 1 ? selected.get(0).getName() : count + " items selected");

            boolean hasArchive = false;
            for (FileEntryItem item : selected) {
                if (item.isArchive()) {
                    hasArchive = true;
                    break;
                }
            }
            actionExtract.setEnabled(hasArchive);
            actionExtract.setAlpha(hasArchive ? 1f : 0.4f);
            actionHealth.setEnabled(hasArchive);
            actionHealth.setAlpha(hasArchive ? 1f : 0.4f);
        }
    }

    private void clearSelection() {
        selectedPaths.clear();
        syncSelectionAndUi();
    }

    private List<FileEntryItem> getSelectedItems() {
        List<FileEntryItem> list = new ArrayList<>();
        for (FileEntryItem item : currentItems) {
            if (item.getPath() != null && selectedPaths.contains(item.getPath())) {
                list.add(item);
            }
        }
        return list;
    }

    @Override
    public void onItemOpen(FileEntryItem item) {
        if (item == null || item.getPath() == null) return;
        File f = new File(item.getPath());
        if (!f.exists()) return;

        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "*/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, "Open with"));
        } catch (Exception e) {
            Toast.makeText(this, "Cannot open file", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onItemToggleSelect(FileEntryItem item) {
        if (item == null || item.getPath() == null) return;
        if (selectedPaths.contains(item.getPath())) {
            selectedPaths.remove(item.getPath());
        } else {
            selectedPaths.add(item.getPath());
        }
        syncSelectionAndUi();
    }

    @Override
    public void onItemLongPress(FileEntryItem item) {
        onItemToggleSelect(item);
    }

    private void shareSelectedItems() {
        List<FileEntryItem> selected = getSelectedItems();
        if (selected.isEmpty()) return;

        ArrayList<Uri> uris = new ArrayList<>();
        for (FileEntryItem item : selected) {
            File f = new File(item.getPath());
            if (f.exists()) {
                uris.add(FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f));
            }
        }
        if (uris.isEmpty()) return;

        Intent intent = new Intent(uris.size() == 1 ? Intent.ACTION_SEND : Intent.ACTION_SEND_MULTIPLE);
        intent.setType("*/*");
        if (uris.size() == 1) {
            intent.putExtra(Intent.EXTRA_STREAM, uris.get(0));
        } else {
            intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
        }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(intent, "Share files"));
    }

    private void handleMoreAction(MoreActionsBottomSheet.Action action, List<FileEntryItem> items) {
        if (items == null || items.isEmpty()) return;

        switch (action) {
            case COPY:
                startCopyFlow(items);
                break;
            case MOVE:
                startMoveFlow(items);
                break;
            case RENAME:
                renameSingleFile(new File(items.get(0).getPath()));
                break;
            case PROPERTIES:
                showPropertiesDialog(new File(items.get(0).getPath()));
                break;
            case DELETE:
                confirmDeleteItems(items);
                break;
        }
    }








    private void startCopyFlow(List<FileEntryItem> targets) {
        List<File> sources = collectExistingFiles(targets);
        if (sources.isEmpty()) {
            Toast.makeText(this, "No valid items to copy", Toast.LENGTH_SHORT).show();
            return;
        }

        File initialDir = Environment.getExternalStorageDirectory();
        ChooseDestinationBottomSheet sheet = ChooseDestinationBottomSheet.newInstance(
                initialDir,
                destDir -> performCopyInBackground(sources, destDir)
        );
        sheet.show(getSupportFragmentManager(), "browse_copy_dest");
    }

    private void performCopyInBackground(List<File> sources, File destDir) {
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
            int copied = 0;
            int failed = 0;

            for (File src : sources) {
                if (!src.exists()) {
                    failed++;
                    continue;
                }
                File target = resolveUniqueTargetFile(destDir, src.getName());
                if (copyRecursive(src, target)) {
                    copied++;
                } else {
                    if (target.exists()) deleteRecursive(target);
                    failed++;
                }
            }

            final int okCount = copied;
            final int failCount = failed;

            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                progressBar.setVisibility(View.GONE);
                if (failCount == 0 && okCount > 0) {
                    Toast.makeText(this, "Copied " + okCount + " item(s)", Toast.LENGTH_SHORT).show();
                } else if (okCount > 0) {
                    Toast.makeText(this, "Copied " + okCount + ", failed " + failCount, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Copy failed", Toast.LENGTH_SHORT).show();
                }
                clearSelection();
                loadCategoryFiles();
            });
        });
    }







    private void startMoveFlow(List<FileEntryItem> targets) {
        List<File> sources = collectExistingFiles(targets);
        if (sources.isEmpty()) {
            Toast.makeText(this, "No valid items to move", Toast.LENGTH_SHORT).show();
            return;
        }

        File initialDir = Environment.getExternalStorageDirectory();
        ChooseDestinationBottomSheet sheet = ChooseDestinationBottomSheet.newInstance(
                initialDir,
                destDir -> performMoveInBackground(sources, destDir)
        );
        sheet.show(getSupportFragmentManager(), "browse_move_dest");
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
            int moved = 0;
            int failed = 0;

            for (File src : sources) {
                if (!src.exists()) {
                    failed++;
                    continue;
                }
                if (isSameOrDescendant(destDir, src)) {
                    failed++;
                    continue;
                }
                File srcParent = src.getParentFile();
                if (srcParent != null && sameCanonicalPath(srcParent, destDir)) {
                    continue;
                }

                File target = resolveUniqueTargetFile(destDir, src.getName());
                if (src.renameTo(target)) {
                    moved++;
                    continue;
                }

                if (copyRecursive(src, target) && deleteRecursive(src)) {
                    moved++;
                } else {
                    if (target.exists()) deleteRecursive(target);
                    failed++;
                }
            }

            final int okCount = moved;
            final int failCount = failed;

            mainHandler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                progressBar.setVisibility(View.GONE);
                if (failCount == 0 && okCount > 0) {
                    Toast.makeText(this, "Moved " + okCount + " item(s)", Toast.LENGTH_SHORT).show();
                } else if (okCount > 0) {
                    Toast.makeText(this, "Moved " + okCount + ", failed/skipped " + failCount, Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Move failed or skipped", Toast.LENGTH_SHORT).show();
                }
                clearSelection();
                loadCategoryFiles();
            });
        });
    }











    private List<File> collectExistingFiles(List<FileEntryItem> targets) {
        List<File> out = new ArrayList<>();
        if (targets == null) return out;
        for (FileEntryItem item : targets) {
            if (item == null || item.getPath() == null) continue;
            File f = new File(item.getPath());
            if (f.exists()) out.add(f);
        }
        return out;
    }

    private File resolveUniqueTargetFile(File destDir, String name) {
        File candidate = new File(destDir, name);
        if (!candidate.exists()) return candidate;

        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        int idx = 1;
        while (candidate.exists()) {
            candidate = new File(destDir, base + " (" + idx + ")" + ext);
            idx++;
        }
        return candidate;
    }

    private boolean copyRecursive(File src, File dst) {
        if (src.isDirectory()) {
            if (!dst.exists() && !dst.mkdirs()) return false;
            File[] children = src.listFiles();
            if (children == null) return false;
            for (File child : children) {
                if (!copyRecursive(child, new File(dst, child.getName()))) return false;
            }
            return true;
        }
        return copyStream(src, dst);
    }

    private boolean copyStream(File src, File dst) {
        byte[] buffer = new byte[8192];
        try (java.io.InputStream in = new java.io.BufferedInputStream(new java.io.FileInputStream(src));
             java.io.OutputStream out = new java.io.BufferedOutputStream(new java.io.FileOutputStream(dst))) {
            int len;
            while ((len = in.read(buffer)) != -1) {
                out.write(buffer, 0, len);
            }
            out.flush();
            return true;
        } catch (Exception e) {
            return false;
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






    private void renameSingleFile(File src) {
        if (!src.exists()) return;
        String currentName = src.getName();
        int dot = currentName.lastIndexOf('.');
        String base = dot > 0 ? currentName.substring(0, dot) : currentName;
        String ext = dot > 0 ? currentName.substring(dot) : "";

        android.widget.EditText input = new android.widget.EditText(this);
        input.setText(base);
        input.setSelection(base.length());
        input.setSingleLine(true);

        new AlertDialog.Builder(this)
                .setTitle("Rename")
                .setView(input)
                .setPositiveButton("Rename", (d, w) -> {
                    String newBase = input.getText().toString().trim();
                    if (newBase.isEmpty()) return;
                    File dest = new File(src.getParentFile(), newBase + ext);
                    if (dest.exists()) {
                        Toast.makeText(this, "Name already exists", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (src.renameTo(dest)) {
                        clearSelection();
                        loadCategoryFiles();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showPropertiesDialog(File f) {
        if (!f.exists()) return;
        String msg = "Name: " + f.getName()
                + "\nSize: " + FileFormatHelper.formatBytes(f.length())
                + "\nPath: " + f.getAbsolutePath();
        new AlertDialog.Builder(this)
                .setTitle("Properties")
                .setMessage(msg)
                .setPositiveButton("OK", null)
                .show();
    }

    private void confirmDeleteItems(List<FileEntryItem> items) {
        new AlertDialog.Builder(this)
                .setTitle("Delete " + items.size() + " item(s)?")
                .setMessage("Selected files will be permanently removed.")
                .setPositiveButton("Delete", (d, w) -> ioExecutor.execute(() -> {
                    for (FileEntryItem item : items) {
                        File f = new File(item.getPath());
                        if (f.exists()) {
                            //noinspection ResultIgnored
                            f.delete();
                        }
                    }
                    mainHandler.post(() -> {
                        clearSelection();
                        loadCategoryFiles();
                    });
                }))
                .setNegativeButton("Cancel", null)
                .show();
    }




}