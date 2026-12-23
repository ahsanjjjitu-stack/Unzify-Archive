package com.example.unzifyarchive.internal_storage_pack;


import android.graphics.Color;

import com.example.unzifyarchive.R;
import com.example.unzifyarchive.location_pack.FileEntryItem;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class FileFormatHelper {

    private static final SimpleDateFormat DATE_FMT =
            new SimpleDateFormat("MMM d", Locale.getDefault());

    private FileFormatHelper() {}

    public static int getIconRes(FileEntryItem item) {
        if (item == null) return R.drawable.ic_file;
        switch (item.getType()) {
            case FOLDER:
                return R.drawable.ic_folder;
            case ARCHIVE:
                return R.drawable.ic_archive;
            case PDF:
            case DOCUMENT:
                return R.drawable.ic_document;
            case IMAGE:
                return R.drawable.ic_image;
            case VIDEO:
                return R.drawable.ic_video;
            case AUDIO:
                return R.drawable.ic_music;
            case APK:
                return R.drawable.ic_apk;
            case OTHER:
            default:
                return R.drawable.ic_file;
        }
    }

    public static int getTileTintColor(FileEntryItem item) {
        if (item == null) return Color.parseColor("#64748B");
        switch (item.getType()) {
            case FOLDER:
                return Color.parseColor("#E8F0FE");
            case ARCHIVE:
                return Color.parseColor("#2F5BEA");
            case PDF:
            case DOCUMENT:
                return Color.parseColor("#FEF3C7");
            case IMAGE:
                return Color.parseColor("#FCE7F3");
            case VIDEO:
                return Color.parseColor("#EDE9FE");
            case AUDIO:
                return Color.parseColor("#FFEDD5");
            case APK:
                return Color.parseColor("#DCFCE7");
            case OTHER:
            default:
                return Color.parseColor("#F1F5F9");
        }
    }

    public static int getIconTintColor(FileEntryItem item) {
        if (item == null) return Color.parseColor("#475569");
        switch (item.getType()) {
            case FOLDER:
                return Color.parseColor("#2F5BEA");
            case ARCHIVE:
                return Color.WHITE;
            case PDF:
            case DOCUMENT:
                return Color.parseColor("#D97706");
            case IMAGE:
                return Color.parseColor("#DB2777");
            case VIDEO:
                return Color.parseColor("#7C3AED");
            case AUDIO:
                return Color.parseColor("#EA580C");
            case APK:
                return Color.parseColor("#16A34A");
            case OTHER:
            default:
                return Color.parseColor("#475569");
        }
    }

    public static String buildSubtitle(FileEntryItem item) {
        if (item == null) return "";
        if (item.isDirectory()) {
            if (item.isRestricted()) return "Restricted";
            String countText = item.getChildCount() >= 0
                    ? item.getChildCount() + (item.getChildCount() == 1 ? " item" : " items")
                    : "Folder";
            if (item.getLastModifiedMs() > 0) {
                return countText + " · " + DATE_FMT.format(new Date(item.getLastModifiedMs()));
            }
            return countText;
        }

        String ext = getExtensionUpper(item.getName());
        String size = formatBytes(item.getSizeBytes());
        String date = item.getLastModifiedMs() > 0
                ? " · " + DATE_FMT.format(new Date(item.getLastModifiedMs()))
                : "";
        return ext.isEmpty() ? size + date : ext + " · " + size + date;
    }

    private static String getExtensionUpper(String name) {
        if (name == null) return "";
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) return "";
        return name.substring(dot + 1).toUpperCase(Locale.ROOT);
    }

    public static String formatBytes(long bytes) {
        if (bytes < 1024L) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024.0) return String.format(Locale.getDefault(), "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024.0) return String.format(Locale.getDefault(), "%.1f MB", mb);
        double gb = mb / 1024.0;
        return String.format(Locale.getDefault(), "%.1f GB", gb);
    }
}
