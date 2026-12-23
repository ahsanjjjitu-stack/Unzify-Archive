package com.example.unzifyarchive.location_pack;

import android.os.Environment;


import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class StorageFileManager {

    public static class ScanResult {
        public final List<FileEntryItem> items;
        public final boolean accessDenied;

        public ScanResult(List<FileEntryItem> items, boolean accessDenied) {
            this.items = items;
            this.accessDenied = accessDenied;
        }
    }

    public File getInternalStorageRoot() {
        return Environment.getExternalStorageDirectory();
    }

    public ScanResult listDirectory(
            File directory,
            boolean showHidden,
            SortOption sortOption,
            SortOrder sortOrder,
            Set<String> selectedPaths
    ) {
        if (directory == null || !directory.exists()) {
            return new ScanResult(Collections.emptyList(), true);
        }

        File[] files = directory.listFiles();
        if (files == null) {
            return new ScanResult(Collections.emptyList(), true);
        }

        List<FileEntryItem> result = new ArrayList<>(files.length);
        for (File file : files) {
            if (file == null) continue;
            FileEntryItem item = FileEntryItem.fromFile(file);
            if (!showHidden && item.isHidden()) continue;
            if (selectedPaths != null && selectedPaths.contains(item.getPath())) {
                item.setSelected(true);
            }
            result.add(item);
        }

        sortItems(result, sortOption, sortOrder);
        return new ScanResult(result, false);
    }

    public void sortItems(List<FileEntryItem> items, SortOption option, SortOrder order) {
        if (items == null || items.size() <= 1) return;

        final SortOption safeOption = option == null ? SortOption.NAME : option;
        final SortOrder safeOrder = order == null ? SortOrder.ASC : order;
        final int dirMultiplier = safeOrder == SortOrder.ASC ? 1 : -1;

        Collections.sort(items, new Comparator<FileEntryItem>() {
            @Override
            public int compare(FileEntryItem a, FileEntryItem b) {
                // Folders always come first for clean file browsing
                if (a.isDirectory() != b.isDirectory()) {
                    return a.isDirectory() ? -1 : 1;
                }

                int cmp;
                switch (safeOption) {
                    case TYPE:
                        cmp = a.getType().name().compareTo(b.getType().name());
                        if (cmp == 0) cmp = compareName(a, b);
                        break;
                    case SIZE:
                        cmp = Long.compare(a.getSizeBytes(), b.getSizeBytes());
                        if (cmp == 0) cmp = compareName(a, b);
                        break;
                    case DATE:
                        cmp = Long.compare(a.getLastModifiedMs(), b.getLastModifiedMs());
                        if (cmp == 0) cmp = compareName(a, b);
                        break;
                    case NAME:
                    default:
                        cmp = compareName(a, b);
                        break;
                }
                return cmp * dirMultiplier;
            }

            private int compareName(FileEntryItem a, FileEntryItem b) {
                String n1 = a.getName() == null ? "" : a.getName().toLowerCase(Locale.ROOT);
                String n2 = b.getName() == null ? "" : b.getName().toLowerCase(Locale.ROOT);
                return n1.compareTo(n2);
            }
        });
    }
}

