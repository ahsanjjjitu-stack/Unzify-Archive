package com.example.unzifyarchive.recent_pack;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class RecentActivityManager {

    private static final String PREF_NAME = "unzify_recent_activity_prefs";
    private static final String KEY_ITEMS_JSON = "recent_items_json";
    private static final int MAX_ITEMS = 50;

    private static volatile RecentActivityManager instance;
    private final SharedPreferences prefs;

    private RecentActivityManager(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public static RecentActivityManager getInstance(Context context) {
        if (instance == null) {
            synchronized (RecentActivityManager.class) {
                if (instance == null) {
                    instance = new RecentActivityManager(context);
                }
            }
        }
        return instance;
    }

    public synchronized void recordExtract(File outputOrArchiveFile, int extractedCount, String destinationLabel) {
        if (outputOrArchiveFile == null) return;
        String format = outputOrArchiveFile.isDirectory()
                ? "FOLDER"
                : extractFormat(outputOrArchiveFile.getName());
        long size = outputOrArchiveFile.exists() && !outputOrArchiveFile.isDirectory()
                ? outputOrArchiveFile.length()
                : 0L;
        String status = extractedCount + " files · " + (destinationLabel != null ? destinationLabel : "");
        upsert(new RecentActivityItem(
                buildId(outputOrArchiveFile.getAbsolutePath(), RecentActionType.EXTRACTED),
                outputOrArchiveFile.getName(),
                outputOrArchiveFile.getAbsolutePath(),
                RecentActionType.EXTRACTED,
                format,
                size,
                System.currentTimeMillis(),
                status.trim()
        ));
    }

    public synchronized void recordCompress(File archiveFile, RecentActionType compressType, int itemCount) {
        if (archiveFile == null || compressType == null) return;
        String format = extractFormat(archiveFile.getName());
        long size = archiveFile.exists() ? archiveFile.length() : 0L;
        String status = itemCount > 0 ? itemCount + " items" : "Archived";
        upsert(new RecentActivityItem(
                buildId(archiveFile.getAbsolutePath(), compressType),
                archiveFile.getName(),
                archiveFile.getAbsolutePath(),
                compressType,
                format,
                size,
                System.currentTimeMillis(),
                status
        ));
    }

    public synchronized void recordHealthCheck(File archiveFile, String healthStatus) {
        if (archiveFile == null) return;
        String format = extractFormat(archiveFile.getName());
        long size = archiveFile.exists() ? archiveFile.length() : 0L;
        upsert(new RecentActivityItem(
                buildId(archiveFile.getAbsolutePath(), RecentActionType.HEALTH_CHECKED),
                archiveFile.getName(),
                archiveFile.getAbsolutePath(),
                RecentActionType.HEALTH_CHECKED,
                format,
                size,
                System.currentTimeMillis(),
                healthStatus != null ? healthStatus : "Checked"
        ));
    }

    public synchronized void recordFolderOpened(File folder) {
        if (folder == null) return;
        upsert(new RecentActivityItem(
                buildId(folder.getAbsolutePath(), RecentActionType.OPENED_FOLDER),
                folder.getName().isEmpty() ? "Internal Storage" : folder.getName(),
                folder.getAbsolutePath(),
                RecentActionType.OPENED_FOLDER,
                "FOLDER",
                0L,
                System.currentTimeMillis(),
                "Folder"
        ));
    }

    public synchronized List<RecentActivityItem> getRecentItems() {
        List<RecentActivityItem> list = readAllLocked();
        return list;
    }

    public synchronized void removeByPath(String path) {
        if (path == null) return;
        List<RecentActivityItem> current = readAllLocked();
        List<RecentActivityItem> filtered = new ArrayList<>();
        for (RecentActivityItem item : current) {
            if (!path.equals(item.path)) {
                filtered.add(item);
            }
        }
        writeAllLocked(filtered);
    }

    public synchronized void clearAll() {
        prefs.edit().remove(KEY_ITEMS_JSON).apply();
    }

    private void upsert(RecentActivityItem newItem) {
        List<RecentActivityItem> current = readAllLocked();
        List<RecentActivityItem> updated = new ArrayList<>();
        updated.add(newItem);

        for (RecentActivityItem existing : current) {
            if (!existing.id.equals(newItem.id)) {
                updated.add(existing);
            }
            if (updated.size() >= MAX_ITEMS) break;
        }
        writeAllLocked(updated);
    }

    private List<RecentActivityItem> readAllLocked() {
        List<RecentActivityItem> result = new ArrayList<>();
        String raw = prefs.getString(KEY_ITEMS_JSON, null);
        if (raw == null || raw.isEmpty()) return result;

        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                RecentActivityItem item = RecentActivityItem.fromJson(array.optJSONObject(i));
                if (item != null && !item.path.isEmpty()) {
                    result.add(item);
                }
            }
        } catch (JSONException ignored) {
        }
        return result;
    }

    private void writeAllLocked(List<RecentActivityItem> items) {
        JSONArray array = new JSONArray();
        for (RecentActivityItem item : items) {
            try {
                array.put(item.toJson());
            } catch (JSONException ignored) {
            }
        }
        prefs.edit().putString(KEY_ITEMS_JSON, array.toString()).apply();
    }

    private String buildId(String path, RecentActionType type) {
        return type.name() + "::" + path;
    }

    private String extractFormat(String name) {
        if (name == null) return "FILE";
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) return "FILE";
        return name.substring(dot + 1).toUpperCase(Locale.ROOT);
    }
}

