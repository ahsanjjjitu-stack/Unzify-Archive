package com.example.unzifyarchive.compress_pack;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class ZipCompressor {

    public interface ProgressListener {
        void onProgress(String currentEntry, long bytesDone, long bytesTotal, int percent);
    }

    private static final int BUFFER_SIZE = 128 * 1024;
    private static final long PROGRESS_INTERVAL_MS = 120L;

    public CompressReport compress(
            List<String> sourcePaths,
            File destinationDir,
            String baseArchiveName,
            int compressionLevel,
            AtomicBoolean cancelled,
            ProgressListener listener
    ) {
        if (sourcePaths == null || sourcePaths.isEmpty()) {
            return new CompressReport(null, 0, 0L, false, "No items selected.");
        }
        if (destinationDir == null || (!destinationDir.exists() && !destinationDir.mkdirs())) {
            return new CompressReport(null, 0, 0L, false, "Cannot create destination folder.");
        }

        String safeBase = sanitizeName(baseArchiveName);
        if (safeBase.isEmpty()) safeBase = "Archive";

        File finalZip = allocateUniqueZipFile(destinationDir, safeBase + ".zip");
        File tempZip = new File(destinationDir, "." + finalZip.getName() + ".tmp");

        List<EntryTask> tasks = new ArrayList<>();
        long totalBytes = 0L;

        for (String path : sourcePaths) {
            File src = new File(path);
            if (!src.exists()) continue;
            if (src.isDirectory()) {
                String rootPrefix = src.getName() + "/";
                collectDirectory(src, rootPrefix, tasks);
            } else {
                tasks.add(new EntryTask(src, src.getName(), false));
            }
        }

        if (tasks.isEmpty()) {
            return new CompressReport(null, 0, 0L, false, "Selected items are empty or missing.");
        }

        for (EntryTask t : tasks) {
            if (!t.isDir && t.file.exists()) {
                totalBytes += Math.max(1L, t.file.length());
            }
        }

        int fileCount = 0;
        long bytesDone = 0L;
        long lastNotifyMs = 0L;
        int lastPercent = -1;

        int level = clampDeflaterLevel(compressionLevel);

        try (ZipOutputStream zos = new ZipOutputStream(
                new BufferedOutputStream(new FileOutputStream(tempZip), BUFFER_SIZE))) {
            zos.setLevel(level);

            byte[] buffer = new byte[BUFFER_SIZE];

            for (int i = 0; i < tasks.size(); i++) {
                if (cancelled != null && cancelled.get()) {
                    cleanupTemp(tempZip);
                    return new CompressReport(null, fileCount, 0L, true, null);
                }

                EntryTask task = tasks.get(i);
                if (task.isDir) {
                    String dirName = task.entryName.endsWith("/") ? task.entryName : task.entryName + "/";
                    zos.putNextEntry(new ZipEntry(dirName));
                    zos.closeEntry();
                    continue;
                }

                ZipEntry entry = new ZipEntry(task.entryName);
                entry.setTime(task.file.lastModified());
                zos.putNextEntry(entry);

                try (InputStream in = new BufferedInputStream(new FileInputStream(task.file), BUFFER_SIZE)) {
                    int n;
                    while ((n = in.read(buffer)) != -1) {
                        if (cancelled != null && cancelled.get()) {
                            zos.closeEntry();
                            break;
                        }
                        zos.write(buffer, 0, n);
                        bytesDone += n;

                        long now = System.currentTimeMillis();
                        int pct = calcPercent(bytesDone, totalBytes);
                        if (listener != null && (pct != lastPercent || (now - lastNotifyMs) >= PROGRESS_INTERVAL_MS)) {
                            lastPercent = pct;
                            lastNotifyMs = now;
                            listener.onProgress(task.entryName, Math.min(bytesDone, totalBytes), totalBytes, pct);
                        }
                    }
                }
                zos.closeEntry();

                if (cancelled != null && cancelled.get()) {
                    cleanupTemp(tempZip);
                    return new CompressReport(null, fileCount, 0L, true, null);
                }

                fileCount++;
                int pct = (i == tasks.size() - 1) ? 100 : calcPercent(bytesDone, totalBytes);
                if (listener != null) {
                    listener.onProgress(task.entryName, Math.min(bytesDone, totalBytes), totalBytes, pct);
                    lastPercent = pct;
                    lastNotifyMs = System.currentTimeMillis();
                }
            }

            zos.flush();
        } catch (Exception e) {
            cleanupTemp(tempZip);
            String msg = e.getMessage() != null ? e.getMessage() : "Compression failed.";
            return new CompressReport(null, fileCount, 0L, false, msg);
        }

        if (!tempZip.renameTo(finalZip)) {
            cleanupTemp(tempZip);
            return new CompressReport(null, fileCount, 0L, false, "Could not finalize archive file.");
        }

        return new CompressReport(
                finalZip.getAbsolutePath(),
                fileCount,
                finalZip.length(),
                false,
                null
        );
    }

    private void collectDirectory(File dir, String prefix, List<EntryTask> out) {
        File[] children = dir.listFiles();
        if (children == null || children.length == 0) {
            out.add(new EntryTask(dir, prefix, true));
            return;
        }
        for (File child : children) {
            String entryName = prefix + child.getName();
            if (child.isDirectory()) {
                collectDirectory(child, entryName + "/", out);
            } else {
                out.add(new EntryTask(child, entryName, false));
            }
        }
    }

    private File allocateUniqueZipFile(File dir, String fileName) {
        File candidate = new File(dir, fileName);
        if (!candidate.exists()) return candidate;

        int dot = fileName.lastIndexOf('.');
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        String ext = dot > 0 ? fileName.substring(dot) : "";
        int index = 1;
        while (candidate.exists()) {
            candidate = new File(dir, base + " (" + index + ")" + ext);
            index++;
        }
        return candidate;
    }

    private String sanitizeName(String name) {
        if (name == null) return "";
        String cleaned = name.trim().replaceAll("[\\\\/:*?\"<>|]", "_");
        if (cleaned.toLowerCase().endsWith(".zip")) {
            cleaned = cleaned.substring(0, cleaned.length() - 4);
        }
        return cleaned.trim();
    }

    private int clampDeflaterLevel(int level) {
        if (level < Deflater.NO_COMPRESSION || level > Deflater.BEST_COMPRESSION) {
            return Deflater.DEFAULT_COMPRESSION;
        }
        return level;
    }

    private int calcPercent(long done, long total) {
        if (total <= 0L) return 0;
        return (int) Math.max(0L, Math.min(100L, (done * 100L) / total));
    }

    private void cleanupTemp(File temp) {
        if (temp != null && temp.exists()) {
            //noinspection ResultOfMethodCallIgnored
            temp.delete();
        }
    }

    private static class EntryTask {
        final File file;
        final String entryName;
        final boolean isDir;

        EntryTask(File file, String entryName, boolean isDir) {
            this.file = file;
            this.entryName = entryName;
            this.isDir = isDir;
        }
    }
}

