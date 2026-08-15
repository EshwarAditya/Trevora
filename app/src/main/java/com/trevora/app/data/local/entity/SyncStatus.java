package com.trevora.app.data.local.entity;

/** Sync status constants shared across all entities. */
public final class SyncStatus {
    public static final String SYNCED         = "SYNCED";
    public static final String PENDING_UPDATE = "PENDING_UPDATE";
    public static final String PENDING_DELETE = "PENDING_DELETE";
    public static final String FAILED         = "FAILED";

    private SyncStatus() {} // no instances
}
