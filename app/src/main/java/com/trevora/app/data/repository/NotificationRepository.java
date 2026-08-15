package com.trevora.app.data.repository;

import android.content.Context;

/**
 * Convenience alias / facade for NotificationHistoryRepository.
 */
public class NotificationRepository {

    public static NotificationHistoryRepository getInstance(Context context) {
        return NotificationHistoryRepository.getInstance(context);
    }
}
