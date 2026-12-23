package com.example.unzifyarchive.recent_pack;


import org.json.JSONException;
import org.json.JSONObject;

public class RecentActivityItem {

    public final String id;
    public final String name;
    public final String path;
    public final RecentActionType actionType;
    public final String format;
    public final long sizeBytes;
    public final long timestampMs;
    public final String statusText;

    public RecentActivityItem(
            String id,
            String name,
            String path,
            RecentActionType actionType,
            String format,
            long sizeBytes,
            long timestampMs,
            String statusText
    ) {
        this.id = id;
        this.name = name;
        this.path = path;
        this.actionType = actionType;
        this.format = format;
        this.sizeBytes = sizeBytes;
        this.timestampMs = timestampMs;
        this.statusText = statusText;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("name", name);
        obj.put("path", path);
        obj.put("actionType", actionType.name());
        obj.put("format", format);
        obj.put("sizeBytes", sizeBytes);
        obj.put("timestampMs", timestampMs);
        obj.put("statusText", statusText != null ? statusText : "");
        return obj;
    }

    public static RecentActivityItem fromJson(JSONObject obj) {
        if (obj == null) return null;
        String actionName = obj.optString("actionType", RecentActionType.EXTRACTED.name());
        RecentActionType type;
        try {
            type = RecentActionType.valueOf(actionName);
        } catch (IllegalArgumentException e) {
            type = RecentActionType.EXTRACTED;
        }
        return new RecentActivityItem(
                obj.optString("id", ""),
                obj.optString("name", ""),
                obj.optString("path", ""),
                type,
                obj.optString("format", ""),
                obj.optLong("sizeBytes", 0L),
                obj.optLong("timestampMs", 0L),
                obj.optString("statusText", "")
        );
    }
}

