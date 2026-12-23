package com.example.unzifyarchive.location_pack;

import java.io.File;
import java.util.Objects;

public class FileEntryItem {

    private final String name;
    private final String path;
    private final FileEntryType type;
    private final boolean directory;
    private final long sizeBytes;
    private final long lastModifiedMs;
    private final int childCount;
    private final boolean restricted;
    private final boolean hidden;
    private boolean selected;

    public FileEntryItem(String name, String path, FileEntryType type,
            boolean directory,
            long sizeBytes,
            long lastModifiedMs,
            int childCount,
            boolean restricted,
            boolean hidden,
            boolean selected
    ) {
        this.name = name;
        this.path = path;
        this.type = type;
        this.directory = directory;
        this.sizeBytes = sizeBytes;
        this.lastModifiedMs = lastModifiedMs;
        this.childCount = childCount;
        this.restricted = restricted;
        this.hidden = hidden;
        this.selected = selected;
    }

    public static FileEntryItem fromFile(File file) {
        boolean isDir = file.isDirectory();
        String name = file.getName();
        String path = file.getAbsolutePath();
        FileEntryType type = FileEntryType.fromFileName(name, isDir);
        boolean isHidden = name != null && name.startsWith(".");

        boolean isRestricted = false;
        int childCount = -1;
        long size = 0L;

        if (isDir) {
            File[] children = file.listFiles();
            if (children == null) {
                isRestricted = true;
                childCount = -1;
            } else {
                childCount = children.length;
            }
        } else {
            size = file.length();
        }

        return new FileEntryItem(
                name,
                path,
                type,
                isDir,
                size,
                file.lastModified(),
                childCount,
                isRestricted,
                isHidden,
                false
        );
    }

    public String getName() { return name; }
    public String getPath() { return path; }
    public FileEntryType getType() { return type; }
    public boolean isDirectory() { return directory; }
    public long getSizeBytes() { return sizeBytes; }
    public long getLastModifiedMs() { return lastModifiedMs; }
    public int getChildCount() { return childCount; }
    public boolean isRestricted() { return restricted; }
    public boolean isHidden() { return hidden; }
    public boolean isSelected() { return selected; }

    public void setSelected(boolean selected) { this.selected = selected; }

    public boolean isArchive() { return type == FileEntryType.ARCHIVE; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FileEntryItem)) return false;
        FileEntryItem that = (FileEntryItem) o;
        return directory == that.directory
                && sizeBytes == that.sizeBytes
                && lastModifiedMs == that.lastModifiedMs
                && childCount == that.childCount
                && restricted == that.restricted
                && hidden == that.hidden
                && selected == that.selected
                && Objects.equals(name, that.name)
                && Objects.equals(path, that.path)
                && type == that.type;
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, path, type, directory, sizeBytes, lastModifiedMs, childCount, restricted, hidden, selected);
    }
}

