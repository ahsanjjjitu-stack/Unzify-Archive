package com.example.unzifyarchive.main_pack;

import android.os.Environment;
import android.os.StatFs;

public class StorageStatsHelper {

    public static class StorageStats {
        public final long totalBytes;
        public final long freeBytes;
        public final long usedBytes;
        public final int usedPercent;

        public StorageStats(
                long totalBytes,
                long freeBytes,
                long usedBytes,
                int usedPercent
        ) {
            this.totalBytes = totalBytes;
            this.freeBytes = freeBytes;
            this.usedBytes = usedBytes;
            this.usedPercent = usedPercent;
        }
    }

    public static StorageStats compute() {
        StatFs statFs = new StatFs(Environment.getExternalStorageDirectory().getPath());
        long totalBytes = Math.max(1L, statFs.getTotalBytes());
        long freeBytes = Math.max(0L, statFs.getAvailableBytes());
        long usedBytes = Math.max(0L, totalBytes - freeBytes);
        int usedPercent = (int) Math.min(100, Math.max(0, Math.round((usedBytes * 100.0) / totalBytes)));

        return new StorageStats(totalBytes, freeBytes, usedBytes, usedPercent);
    }
}
