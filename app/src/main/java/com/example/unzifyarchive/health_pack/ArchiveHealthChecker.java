package com.example.unzifyarchive.health_pack;


import com.github.junrar.Archive;
import com.github.junrar.rarfile.FileHeader;

import net.lingala.zip4j.ZipFile;

import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry;
import org.apache.commons.compress.archivers.sevenz.SevenZFile;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

public class ArchiveHealthChecker {

    public interface ProgressListener {
        void onProgress(
                int index,
                int total,
                String archiveName,
                String format,
                long sizeBytes,
                String stepText,
                int percent
        );
    }

    private static final int BUFFER_SIZE = 128 * 1024;
    private static final long PROGRESS_INTERVAL_MS = 120L;

    public List<HealthReport> checkAll(
            List<String> archivePaths,
            AtomicBoolean cancelled,
            ProgressListener listener
    ) {
        List<HealthReport> reports = new ArrayList<>();
        if (archivePaths == null || archivePaths.isEmpty()) return reports;

        int total = archivePaths.size();
        for (int i = 0; i < total; i++) {
            if (cancelled != null && cancelled.get()) {
                File f = new File(archivePaths.get(i));
                reports.add(cancelledReport(f));
                break;
            }
            reports.add(checkSingle(new File(archivePaths.get(i)), i, total, cancelled, listener));
        }
        return reports;
    }

    public HealthReport checkSingle(
            File file,
            int index,
            int total,
            AtomicBoolean cancelled,
            ProgressListener listener
    ) {
        String name = file != null ? file.getName() : "Archive";
        String path = file != null ? file.getAbsolutePath() : "";
        String format = detectFormat(name);
        long size = (file != null && file.exists()) ? file.length() : 0L;

        if (file == null || !file.exists() || size <= 0L) {
            List<HealthIssue> issues = new ArrayList<>();
            issues.add(new HealthIssue(name, "File missing or empty", "Cannot read archive from storage."));
            return new HealthReport(path, name, format, size, HealthStatus.CORRUPT,
                    "Corrupt archive", "Archive file is missing or 0 bytes.", issues);
        }

        List<String> missingParts = findMissingSplitParts(file);
        if (!missingParts.isEmpty()) {
            List<HealthIssue> issues = new ArrayList<>();
            issues.add(new HealthIssue(
                    String.join(", ", missingParts),
                    "Part files not found",
                    "Missing split volume(s) in this folder."
            ));
            notifyProgress(listener, index, total, name, format, size, "Missing split parts", 100, true, new long[]{0L});
            return new HealthReport(path, name, format, size, HealthStatus.MISSING_SPLIT_PARTS,
                    "Missing split parts", "Only part of this split archive was found.", issues);
        }

        long[] lastNotify = new long[]{0L};
        notifyProgress(listener, index, total, name, format, size, "Reading headers", 5, true, lastNotify);

        String lower = name.toLowerCase(Locale.ROOT);
        try {
            if (lower.endsWith(".zip") || lower.matches(".*\\.z\\d{2}$")) {
                return checkZip(file, index, total, name, size, cancelled, listener, lastNotify);
            } else if (lower.endsWith(".rar") || lower.matches(".*\\.part\\d+\\.rar$")) {
                return checkRar(file, index, total, name, size, cancelled, listener, lastNotify);
            } else if (lower.endsWith(".7z") || lower.matches(".*\\.7z\\.\\d{3}$")) {
                return check7z(file, index, total, name, size, cancelled, listener, lastNotify);
            } else {
                List<HealthIssue> issues = new ArrayList<>();
                issues.add(new HealthIssue(name, "Unsupported format", "Only ZIP, RAR, and 7Z are supported."));
                return new HealthReport(path, name, format, size, HealthStatus.UNSUPPORTED,
                        "Unsupported archive", "Cannot verify this archive format.", issues);
            }
        } catch (CancelledException e) {
            return cancelledReport(file);
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : "Archive header or stream is damaged.";
            List<HealthIssue> issues = new ArrayList<>();
            issues.add(new HealthIssue(name, "Integrity check failed", msg));
            return new HealthReport(path, name, format, size, HealthStatus.CORRUPT,
                    "Corrupt archive", "Problems were found while checking this archive.", issues);
        }
    }

    private HealthReport checkZip(
            File file,
            int index,
            int total,
            String name,
            long size,
            AtomicBoolean cancelled,
            ProgressListener listener,
            long[] lastNotify
    ) throws Exception {
        try (ZipFile zipFile = new ZipFile(file)) {
            if (zipFile.isEncrypted()) {
                List<HealthIssue> issues = new ArrayList<>();
                issues.add(new HealthIssue(name, "Password protected", "Encrypted ZIP cannot be checksum-verified without password."));
                return new HealthReport(file.getAbsolutePath(), name, "ZIP", size, HealthStatus.ENCRYPTED,
                        "Encrypted archive", "Archive is protected with a password.", issues);
            }

            List<net.lingala.zip4j.model.FileHeader> headers = zipFile.getFileHeaders();
            if (headers == null || headers.isEmpty()) {
                List<HealthIssue> issues = new ArrayList<>();
                issues.add(new HealthIssue(name, "Empty or invalid central directory", "No entries found in ZIP."));
                return new HealthReport(file.getAbsolutePath(), name, "ZIP", size, HealthStatus.CORRUPT,
                        "Corrupt archive", "ZIP structure appears empty or damaged.", issues);
            }

            byte[] buf = new byte[BUFFER_SIZE];
            int count = headers.size();
            List<HealthIssue> issues = new ArrayList<>();

            for (int i = 0; i < count; i++) {
                checkCancelled(cancelled);
                net.lingala.zip4j.model.FileHeader h = headers.get(i);
                int pct = 10 + (int) (((i + 1) * 88L) / count);
                notifyProgress(listener, index, total, name, "ZIP", size, "Verifying checksums", pct, false, lastNotify);

                if (h.isDirectory()) continue;
                try (InputStream in = zipFile.getInputStream(h)) {
                    while (in.read(buf) != -1) {
                        checkCancelled(cancelled);
                    }
                } catch (Exception entryEx) {
                    issues.add(new HealthIssue(
                            h.getFileName(),
                            "CRC / stream error",
                            entryEx.getMessage() != null ? entryEx.getMessage() : "Corrupted entry data."
                    ));
                }
            }

            notifyProgress(listener, index, total, name, "ZIP", size, "Finishing report", 100, true, lastNotify);

            if (!issues.isEmpty()) {
                return new HealthReport(file.getAbsolutePath(), name, "ZIP", size, HealthStatus.CORRUPT,
                        "Corrupt archive", issues.size() + " damaged entry(s) detected.", issues);
            }
            return new HealthReport(file.getAbsolutePath(), name, "ZIP", size, HealthStatus.HEALTHY,
                    "Archive healthy", "No problems found in this archive.", issues);
        }
    }

    private HealthReport checkRar(
            File file,
            int index,
            int total,
            String name,
            long size,
            AtomicBoolean cancelled,
            ProgressListener listener,
            long[] lastNotify
    ) throws Exception {
        try (Archive archive = new Archive(file)) {
            if (archive.isEncrypted()) {
                List<HealthIssue> issues = new ArrayList<>();
                issues.add(new HealthIssue(name, "Password protected", "Encrypted RAR cannot be verified without password."));
                return new HealthReport(file.getAbsolutePath(), name, "RAR", size, HealthStatus.ENCRYPTED,
                        "Encrypted archive", "Archive is protected with a password.", issues);
            }

            List<HealthIssue> issues = new ArrayList<>();
            FileHeader fh;
            int scanned = 0;

            while ((fh = archive.nextFileHeader()) != null) {
                checkCancelled(cancelled);
                scanned++;
                int pct = Math.min(96, 15 + (scanned % 80));
                notifyProgress(listener, index, total, name, "RAR", size, "Verifying headers", pct, false, lastNotify);

                if (fh.isEncrypted()) {
                    issues.add(new HealthIssue(fh.getFileName(), "Encrypted entry", "Entry is password-protected."));
                }
            }

            notifyProgress(listener, index, total, name, "RAR", size, "Finishing report", 100, true, lastNotify);

            if (!issues.isEmpty()) {
                return new HealthReport(file.getAbsolutePath(), name, "RAR", size, HealthStatus.ENCRYPTED,
                        "Encrypted entries", "Some entries in this RAR are protected.", issues);
            }
            if (scanned == 0) {
                issues.add(new HealthIssue(name, "No entries readable", "RAR headers could not be read."));
                return new HealthReport(file.getAbsolutePath(), name, "RAR", size, HealthStatus.CORRUPT,
                        "Corrupt archive", "RAR archive appears empty or damaged.", issues);
            }
            return new HealthReport(file.getAbsolutePath(), name, "RAR", size, HealthStatus.HEALTHY,
                    "Archive healthy", "No problems found in this archive.", issues);
        }
    }

    private HealthReport check7z(
            File file,
            int index,
            int total,
            String name,
            long size,
            AtomicBoolean cancelled,
            ProgressListener listener,
            long[] lastNotify
    ) throws Exception {
        try (SevenZFile sevenZFile = SevenZFile.builder().setFile(file).get()) {
            byte[] buf = new byte[BUFFER_SIZE];
            List<HealthIssue> issues = new ArrayList<>();
            SevenZArchiveEntry entry;
            int scanned = 0;

            while ((entry = sevenZFile.getNextEntry()) != null) {
                checkCancelled(cancelled);
                scanned++;
                int pct = Math.min(96, 15 + (scanned % 80));
                notifyProgress(listener, index, total, name, "7Z", size, "Verifying checksums", pct, false, lastNotify);

                if (entry.hasStream()) {
                    long remaining = entry.getSize();
                    try {
                        while (remaining > 0) {
                            checkCancelled(cancelled);
                            int toRead = (int) Math.min(buf.length, remaining);
                            int read = sevenZFile.read(buf, 0, toRead);
                            if (read <= 0) break;
                            remaining -= read;
                        }
                    } catch (Exception ex) {
                        issues.add(new HealthIssue(
                                entry.getName(),
                                "Checksum mismatch",
                                ex.getMessage() != null ? ex.getMessage() : "Corrupted 7Z stream."
                        ));
                    }
                }
            }

            notifyProgress(listener, index, total, name, "7Z", size, "Finishing report", 100, true, lastNotify);

            if (!issues.isEmpty()) {
                return new HealthReport(file.getAbsolutePath(), name, "7Z", size, HealthStatus.CORRUPT,
                        "Corrupt archive", issues.size() + " damaged entry(s) detected.", issues);
            }
            return new HealthReport(file.getAbsolutePath(), name, "7Z", size, HealthStatus.HEALTHY,
                    "Archive healthy", "No problems found in this archive.", issues);
        }
    }

    private List<String> findMissingSplitParts(File file) {
        List<String> missing = new ArrayList<>();
        File parent = file.getParentFile();
        if (parent == null) return missing;

        String name = file.getName();
        String lower = name.toLowerCase(Locale.ROOT);

        // .7z.001 check
        if (lower.endsWith(".7z.001")) {
            String base = name.substring(0, name.length() - 3);
            for (int part = 2; part <= 99; part++) {
                String suffix = String.format(Locale.ROOT, "%03d", part);
                File expected = new File(parent, base + suffix);
                if (!expected.exists()) {
                    if (part == 2) missing.add(base + suffix);
                    break;
                }
            }
        }
        // .part1.rar check
        else if (lower.endsWith(".part1.rar")) {
            String prefix = name.substring(0, name.length() - ".part1.rar".length());
            File part2 = new File(parent, prefix + ".part2.rar");
            if (!part2.exists()) {
                missing.add(part2.getName());
            }
        }
        return missing;
    }

    private HealthReport cancelledReport(File file) {
        String name = file != null ? file.getName() : "Archive";
        String path = file != null ? file.getAbsolutePath() : "";
        long size = (file != null && file.exists()) ? file.length() : 0L;
        return new HealthReport(path, name, detectFormat(name), size, HealthStatus.CANCELLED,
                "Check cancelled", "Health check was stopped before completion.", new ArrayList<>());
    }

    private String detectFormat(String name) {
        if (name == null) return "ARCHIVE";
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.contains(".7z")) return "7Z";
        if (lower.contains(".rar")) return "RAR";
        if (lower.contains(".zip") || lower.matches(".*\\.z\\d{2}$")) return "ZIP";
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(dot + 1).toUpperCase(Locale.ROOT) : "ARCHIVE";
    }

    private void notifyProgress(
            ProgressListener listener,
            int index,
            int total,
            String name,
            String format,
            long size,
            String step,
            int percent,
            boolean force,
            long[] lastNotify
    ) {
        if (listener == null) return;
        long now = System.currentTimeMillis();
        if (!force && (now - lastNotify[0]) < PROGRESS_INTERVAL_MS) return;
        lastNotify[0] = now;
        listener.onProgress(index, total, name, format, size, step, Math.max(0, Math.min(100, percent)));
    }

    private void checkCancelled(AtomicBoolean cancelled) throws CancelledException {
        if (cancelled != null && cancelled.get()) {
            throw new CancelledException();
        }
    }

    private static class CancelledException extends Exception {}
}

