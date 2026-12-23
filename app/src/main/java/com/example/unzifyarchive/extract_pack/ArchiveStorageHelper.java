package com.example.unzifyarchive.extract_pack;

import android.os.Environment;
import android.os.StatFs;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class ArchiveStorageHelper {

    private ArchiveStorageHelper() {}

    public static List<File> getCommonDestinations() {
        File root = Environment.getExternalStorageDirectory();
        List<File> list = new ArrayList<>();
        String[] names = {"Download", "DCIM", "Documents", "Music", "Movies"};
        for (String name : names) {
            File dir = new File(root, name);
            if (dir.exists() && dir.isDirectory()) {
                list.add(dir);
            }
        }
        return list;
    }

    public static File getDefaultDestination(List<String> archivePaths) {
        if (archivePaths != null && !archivePaths.isEmpty()) {
            File first = new File(archivePaths.get(0));
            File parent = first.getParentFile();
            if (parent != null && parent.exists() && parent.canWrite()) {
                return parent;
            }
        }
        File download = new File(Environment.getExternalStorageDirectory(), "Download");
        return download.exists() ? download : Environment.getExternalStorageDirectory();
    }

    public static File createFolderInside(File parentDir, String folderName) {
        if (parentDir == null || folderName == null) return null;
        String clean = folderName.trim().replaceAll("[\\\\/:*?\"<>|]", "_");
        if (clean.isEmpty()) return null;
        File target = new File(parentDir, clean);
        if (!target.exists() && !target.mkdirs()) {
            return null;
        }
        return target;
    }

    public static long getAvailableBytes(File directory) {
        File target = (directory != null && directory.exists())
                ? directory
                : Environment.getExternalStorageDirectory();
        try {
            StatFs statFs = new StatFs(target.getAbsolutePath());
            return statFs.getAvailableBytes();
        } catch (Exception e) {
            return 0L;
        }
    }

    public static ArchiveSummary summarizeArchives(List<String> archivePaths) {
        long compressedTotal = 0L;
        long estimatedUncompressed = 0L;
        Set<String> formats = new LinkedHashSet<>();

        if (archivePaths != null) {
            for (String path : archivePaths) {
                File f = new File(path);
                long size = f.exists() ? f.length() : 0L;
                compressedTotal += size;

                String ext = getExtensionUpper(f.getName());
                if (!ext.isEmpty()) formats.add(ext);

                // Conservative estimate when headers aren't pre-read
                estimatedUncompressed += (long) (size * 1.45);
            }
        }

        StringBuilder sb = new StringBuilder();
        for (String fmt : formats) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(fmt);
        }

        return new ArchiveSummary(
                archivePaths,
                compressedTotal,
                estimatedUncompressed,
                sb.toString()
        );
    }

    public static String getExtensionUpper(String name) {
        if (name == null) return "";
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) return "";
        return name.substring(dot + 1).toUpperCase(Locale.ROOT);
    }
}

