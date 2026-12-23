package com.example.unzifyarchive.health_pack;


import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class HealthReport {
    public final String archivePath;
    public final String archiveName;
    public final String format;
    public final long fileSizeBytes;
    public final HealthStatus status;
    public final String headline;
    public final String summary;
    public final List<HealthIssue> issues;

    public HealthReport(
            String archivePath,
            String archiveName,
            String format,
            long fileSizeBytes,
            HealthStatus status,
            String headline,
            String summary,
            List<HealthIssue> issues
    ) {
        this.archivePath = archivePath;
        this.archiveName = archiveName;
        this.format = format;
        this.fileSizeBytes = fileSizeBytes;
        this.status = status;
        this.headline = headline;
        this.summary = summary;
        this.issues = issues != null
                ? Collections.unmodifiableList(new ArrayList<>(issues))
                : Collections.emptyList();
    }

    public boolean isHealthy() {
        return status == HealthStatus.HEALTHY && issues.isEmpty();
    }
}

