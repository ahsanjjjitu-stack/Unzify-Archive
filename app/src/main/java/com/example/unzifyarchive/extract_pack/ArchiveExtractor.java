package com.example.unzifyarchive.extract_pack;

import com.github.junrar.Archive;
import com.github.junrar.rarfile.FileHeader;

import net.lingala.zip4j.ZipFile;

import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry;
import org.apache.commons.compress.archivers.sevenz.SevenZFile;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

public class ArchiveExtractor {

    public interface ProgressListener {
        void onProgress(int archiveIndex, int archiveCount, String archiveName, String currentEntry, long bytesDone, long bytesTotal, int overallPercent);
        ConflictDecision onConflict(ArchiveConflict conflict);
    }

    public static class ConflictDecision {
        public final ConflictPolicy policy;
        public final boolean applyToAllRemaining;
        public final boolean cancelExtraction;

        public ConflictDecision(ConflictPolicy policy, boolean applyToAllRemaining, boolean cancelExtraction) {
            this.policy = policy;
            this.applyToAllRemaining = applyToAllRemaining;
            this.cancelExtraction = cancelExtraction;
        }
    }

    private static final int BUFFER_SIZE = 128 * 1024;
    private static final long PROGRESS_INTERVAL_MS = 120L;

    public ExtractReport extractAll(
            List<String> archivePaths,
            File destinationDir,
            AtomicBoolean cancelled,
            ProgressListener listener
    ) {
        if (archivePaths == null || archivePaths.isEmpty()) {
            return new ExtractReport(0, 0, 0, 0, 0, false,
                    destinationDir != null ? destinationDir.getAbsolutePath() : "",
                    "No archives selected.");
        }
        if (destinationDir == null || (!destinationDir.exists() && !destinationDir.mkdirs())) {
            return new ExtractReport(0, 0, 0, 0, 0, false, "",
                    "Cannot create destination folder.");
        }

        final File canonicalDest = getCanonicalSafe(destinationDir);
        long totalBytes = 0L;
        for (String path : archivePaths) {
            File f = new File(path);
            if (f.exists()) totalBytes += Math.max(1L, f.length());
        }

        int processed = 0;
        int extracted = 0;
        int skipped = 0;
        int replaced = 0;
        int keptBoth = 0;
        long bytesSoFar = 0L;

        ConflictPolicy stickyPolicy = ConflictPolicy.ASK;
        String errorMessage = null;
        Set<String> createdDirs = new HashSet<>();
        createdDirs.add(canonicalDest.getPath());

        for (int i = 0; i < archivePaths.size(); i++) {
            if (cancelled.get()) break;

            File archiveFile = new File(archivePaths.get(i));
            if (!archiveFile.exists()) {
                errorMessage = "Missing file: " + archiveFile.getName();
                break;
            }

            String lower = archiveFile.getName().toLowerCase(Locale.ROOT);
            Stats stats = new Stats();
            stats.stickyPolicy = stickyPolicy;

            try {
                if (lower.endsWith(".zip")) {
                    extractZip(archiveFile, canonicalDest, createdDirs, i, archivePaths.size(),
                            bytesSoFar, totalBytes, cancelled, listener, stats);
                } else if (lower.endsWith(".rar")) {
                    extractRar(archiveFile, canonicalDest, createdDirs, i, archivePaths.size(),
                            bytesSoFar, totalBytes, cancelled, listener, stats);
                } else if (lower.endsWith(".7z")) {
                    extract7z(archiveFile, canonicalDest, createdDirs, i, archivePaths.size(),
                            bytesSoFar, totalBytes, cancelled, listener, stats);
                } else {
                    errorMessage = "Unsupported format: " + archiveFile.getName();
                    break;
                }

                stickyPolicy = stats.stickyPolicy;
                extracted += stats.extracted;
                skipped += stats.skipped;
                replaced += stats.replaced;
                keptBoth += stats.keptBoth;
                processed++;
            } catch (CancelledException ce) {
                cancelled.set(true);
                break;
            } catch (Exception e) {
                errorMessage = e.getMessage() != null ? e.getMessage() : "Extraction failed.";
                break;
            }

            bytesSoFar += Math.max(1L, archiveFile.length());
        }

        return new ExtractReport(
                processed,
                extracted,
                skipped,
                replaced,
                keptBoth,
                cancelled.get(),
                canonicalDest.getAbsolutePath(),
                errorMessage
        );
    }

    private void extractZip(
            File archiveFile,
            File canonicalDest,
            Set<String> createdDirs,
            int archiveIndex,
            int archiveCount,
            long baseBytes,
            long totalBytes,
            AtomicBoolean cancelled,
            ProgressListener listener,
            Stats stats
    ) throws Exception {
        try (ZipFile zipFile = new ZipFile(archiveFile)) {
            if (zipFile.isEncrypted()) {
                throw new IllegalStateException("Password-protected ZIP is not supported yet.");
            }
            List<net.lingala.zip4j.model.FileHeader> headers = zipFile.getFileHeaders();
            long archiveSize = Math.max(1L, archiveFile.length());
            long entryBytes = 0L;
            byte[] buf = new byte[BUFFER_SIZE];

            for (int idx = 0; idx < headers.size(); idx++) {
                net.lingala.zip4j.model.FileHeader header = headers.get(idx);
                checkCancelled(cancelled);
                String entryName = header.getFileName();
                File target = resolveSafeTarget(canonicalDest, entryName);

                if (header.isDirectory()) {
                    ensureDir(target, createdDirs);
                    continue;
                }

                ensureDir(target.getParentFile(), createdDirs);

                ConflictResult conflictResult = handleConflictIfNeeded(
                        archiveFile.getName(), entryName, target, header.getUncompressedSize(),
                        cancelled, listener, stats
                );
                if (conflictResult.skip) {
                    stats.skipped++;
                    continue;
                }

                try (InputStream in = zipFile.getInputStream(header);
                     OutputStream out = new BufferedOutputStream(new FileOutputStream(conflictResult.targetFile), BUFFER_SIZE)) {
                    copyStream(in, out, buf, cancelled);
                }

                recordWriteStat(conflictResult, stats);

                entryBytes += Math.max(0L, header.getCompressedSize());
                long currentDone = baseBytes + Math.min(archiveSize, entryBytes);
                int overall = calcPercent(currentDone, totalBytes);
                notifyProgressThrottled(listener, archiveIndex, archiveCount, archiveFile.getName(),
                        entryName, currentDone, totalBytes, overall, stats, idx == headers.size() - 1);
            }
        }
    }

    private void extractRar(
            File archiveFile,
            File canonicalDest,
            Set<String> createdDirs,
            int archiveIndex,
            int archiveCount,
            long baseBytes,
            long totalBytes,
            AtomicBoolean cancelled,
            ProgressListener listener,
            Stats stats
    ) throws Exception {
        try (Archive archive = new Archive(archiveFile)) {
            if (archive.isEncrypted()) {
                throw new IllegalStateException("Password-protected RAR is not supported yet.");
            }
            FileHeader fh;
            long archiveSize = Math.max(1L, archiveFile.length());
            long done = 0L;
            int idx = 0;

            while ((fh = archive.nextFileHeader()) != null) {
                checkCancelled(cancelled);
                String entryName = fh.getFileName();
                File target = resolveSafeTarget(canonicalDest, entryName);

                if (fh.isDirectory()) {
                    ensureDir(target, createdDirs);
                    continue;
                }

                ensureDir(target.getParentFile(), createdDirs);

                ConflictResult conflictResult = handleConflictIfNeeded(
                        archiveFile.getName(), entryName, target, fh.getFullUnpackSize(),
                        cancelled, listener, stats
                );
                if (conflictResult.skip) {
                    stats.skipped++;
                    continue;
                }

                try (OutputStream out = new BufferedOutputStream(new FileOutputStream(conflictResult.targetFile), BUFFER_SIZE)) {
                    archive.extractFile(fh, out);
                }

                recordWriteStat(conflictResult, stats);

                done += Math.max(0L, fh.getFullPackSize());
                long currentDone = baseBytes + Math.min(archiveSize, done);
                int overall = calcPercent(currentDone, totalBytes);
                notifyProgressThrottled(listener, archiveIndex, archiveCount, archiveFile.getName(),
                        entryName, currentDone, totalBytes, overall, stats, false);
                idx++;
            }
            if (idx > 0) {
                notifyProgressThrottled(listener, archiveIndex, archiveCount, archiveFile.getName(),
                        "", baseBytes + archiveSize, totalBytes, calcPercent(baseBytes + archiveSize, totalBytes), stats, true);
            }
        }
    }

    private void extract7z(
            File archiveFile,
            File canonicalDest,
            Set<String> createdDirs,
            int archiveIndex,
            int archiveCount,
            long baseBytes,
            long totalBytes,
            AtomicBoolean cancelled,
            ProgressListener listener,
            Stats stats
    ) throws Exception {
        try (SevenZFile sevenZFile = SevenZFile.builder().setFile(archiveFile).get()) {
            long archiveSize = Math.max(1L, archiveFile.length());
            long done = 0L;
            SevenZArchiveEntry entry;
            byte[] buf = new byte[BUFFER_SIZE];
            boolean anyEntry = false;

            while ((entry = sevenZFile.getNextEntry()) != null) {
                anyEntry = true;
                checkCancelled(cancelled);
                String entryName = entry.getName();
                File target = resolveSafeTarget(canonicalDest, entryName);

                if (entry.isDirectory()) {
                    ensureDir(target, createdDirs);
                    continue;
                }

                ensureDir(target.getParentFile(), createdDirs);

                ConflictResult conflictResult = handleConflictIfNeeded(
                        archiveFile.getName(), entryName, target, entry.getSize(),
                        cancelled, listener, stats
                );
                if (conflictResult.skip) {
                    stats.skipped++;
                    continue;
                }

                try (OutputStream out = new BufferedOutputStream(new FileOutputStream(conflictResult.targetFile), BUFFER_SIZE)) {
                    long remaining = entry.getSize();
                    while (remaining > 0) {
                        checkCancelled(cancelled);
                        int toRead = (int) Math.min(buf.length, remaining);
                        int read = sevenZFile.read(buf, 0, toRead);
                        if (read <= 0) break;
                        out.write(buf, 0, read);
                        remaining -= read;
                    }
                }

                recordWriteStat(conflictResult, stats);

                done += Math.max(0L, entry.getSize());
                long currentDone = baseBytes + Math.min(archiveSize, done);
                int overall = calcPercent(currentDone, totalBytes);
                notifyProgressThrottled(listener, archiveIndex, archiveCount, archiveFile.getName(),
                        entryName, currentDone, totalBytes, overall, stats, false);
            }
            if (anyEntry) {
                notifyProgressThrottled(listener, archiveIndex, archiveCount, archiveFile.getName(),
                        "", baseBytes + archiveSize, totalBytes, calcPercent(baseBytes + archiveSize, totalBytes), stats, true);
            }
        }
    }

    private ConflictResult handleConflictIfNeeded(
            String archiveName,
            String entryName,
            File target,
            long incomingSize,
            AtomicBoolean cancelled,
            ProgressListener listener,
            Stats stats
    ) throws CancelledException {
        if (!target.exists()) {
            return ConflictResult.write(target, false, false);
        }

        ConflictPolicy policy = stats.stickyPolicy;
        if (policy == ConflictPolicy.ASK && listener != null) {
            ConflictDecision decision = listener.onConflict(
                    new ArchiveConflict(archiveName, entryName, target, incomingSize)
            );
            if (decision == null || decision.cancelExtraction) {
                throw new CancelledException();
            }
            policy = decision.policy;
            if (decision.applyToAllRemaining) {
                stats.stickyPolicy = policy;
            }
        }

        switch (policy) {
            case SKIP:
                return ConflictResult.skip();
            case KEEP_BOTH:
                return ConflictResult.write(uniqueFileName(target), false, true);

            case REPLACE:
            case ASK:
            default:
                return ConflictResult.write(target, true, false);

        }
    }

    private void recordWriteStat(ConflictResult result, Stats stats) {
        if (result.replacedExisting) {
            stats.replaced++;
        } else if (result.keptBoth) {
            stats.keptBoth++;
        } else {
            stats.extracted++;
        }
    }

    private void ensureDir(File dir, Set<String> createdDirs) {
        if (dir == null) return;
        String path = dir.getPath();
        if (createdDirs.contains(path)) return;
        if (!dir.exists()) {
            dir.mkdirs();
        }
        createdDirs.add(path);
    }

    private File uniqueFileName(File target) {
        File parent = target.getParentFile();
        String name = target.getName();
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";

        int index = 1;
        File candidate = new File(parent, base + " (" + index + ")" + ext);
        while (candidate.exists()) {
            index++;
            candidate = new File(parent, base + " (" + index + ")" + ext);
        }
        return candidate;
    }

    private File resolveSafeTarget(File canonicalDest, String entryName) throws Exception {
        String normalized = entryName.replace('\\', '/');
        File target = new File(canonicalDest, normalized);
        File canonicalTarget = target.getCanonicalFile();
        String destPath = canonicalDest.getPath() + File.separator;
        if (!canonicalTarget.getPath().startsWith(destPath)
                && !canonicalTarget.getPath().equals(canonicalDest.getPath())) {
            throw new SecurityException("Blocked Zip Slip entry: " + entryName);
        }
        return canonicalTarget;
    }

    private File getCanonicalSafe(File dir) {
        try {
            return dir.getCanonicalFile();
        } catch (Exception e) {
            return dir;
        }
    }

    private void copyStream(InputStream in, OutputStream out, byte[] buf, AtomicBoolean cancelled) throws Exception {
        int n;
        while ((n = in.read(buf)) != -1) {
            checkCancelled(cancelled);
            out.write(buf, 0, n);
        }
        out.flush();
    }

    private void checkCancelled(AtomicBoolean cancelled) throws CancelledException {
        if (cancelled != null && cancelled.get()) {
            throw new CancelledException();
        }
    }

    private int calcPercent(long done, long total) {
        if (total <= 0L) return 0;
        return (int) Math.max(0L, Math.min(100L, (done * 100L) / total));
    }

    private void notifyProgressThrottled(
            ProgressListener listener,
            int index,
            int count,
            String archiveName,
            String entry,
            long done,
            long total,
            int percent,
            Stats stats,
            boolean force
    ) {
        if (listener == null) return;
        long now = System.currentTimeMillis();
        if (!force && percent == stats.lastPercent && (now - stats.lastProgressMs) < PROGRESS_INTERVAL_MS) {
            return;
        }
        stats.lastPercent = percent;
        stats.lastProgressMs = now;
        listener.onProgress(index, count, archiveName, entry, done, total, percent);
    }

    private static class ConflictResult {
        final boolean skip;
        final File targetFile;
        final boolean replacedExisting;
        final boolean keptBoth;

        private ConflictResult(boolean skip, File targetFile, boolean replacedExisting, boolean keptBoth) {
            this.skip = skip;
            this.targetFile = targetFile;
            this.replacedExisting = replacedExisting;
            this.keptBoth = keptBoth;
        }

        static ConflictResult skip() {
            return new ConflictResult(true, null, false, false);
        }


        /*
        static ConflictResult write(File file, boolean replacedExisting) {
            boolean keptBoth = !replacedExisting && file != null && file.getName().matches(".* \\(\\d+\\)(\\.[^.]+)?$");
            return new ConflictResult(false, file, replacedExisting, keptBoth);
        }

         */

        static ConflictResult write(File file, boolean replacedExisting, boolean keptBoth) {
            return new ConflictResult(false, file, replacedExisting, keptBoth);
        }

    }

    private static class Stats {
        ConflictPolicy stickyPolicy = ConflictPolicy.ASK;
        int extracted = 0;
        int skipped = 0;
        int replaced = 0;
        int keptBoth = 0;
        int lastPercent = -1;
        long lastProgressMs = 0L;
    }

    private static class CancelledException extends Exception {}
}
