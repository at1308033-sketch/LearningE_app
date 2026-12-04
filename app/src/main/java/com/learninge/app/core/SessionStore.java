package com.learninge.app.core;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Người dùng cục bộ đang đăng nhập. Token nằm ở {@code data.remote.TokenStore}.
 */
public final class SessionStore {
    public static final long NO_USER = -1;

    private static final String FILE = "session";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_IS_GUEST = "is_guest";
    /** EP-10: id cần xoá lại dữ liệu cục bộ khi lần xoá trước đó lỗi (BR-005). */
    private static final String KEY_CLEANUP_PENDING = "cleanup_pending_user_id";

    private final Context context;

    public SessionStore(Context context) {
        this.context = context.getApplicationContext();
    }

    public long userId() {
        return prefs().getLong(KEY_USER_ID, NO_USER);
    }

    public boolean isSignedIn() {
        return userId() != NO_USER && !isGuest();
    }

    public boolean isGuest() {
        return prefs().getBoolean(KEY_IS_GUEST, false);
    }

    public boolean hasSession() {
        return userId() != NO_USER;
    }

    public void signIn(long userId) {
        prefs().edit().putLong(KEY_USER_ID, userId).putBoolean(KEY_IS_GUEST, false).apply();
    }

    public void enterGuest(long guestUserId) {
        prefs().edit().putLong(KEY_USER_ID, guestUserId).putBoolean(KEY_IS_GUEST, true).apply();
    }

    public void signOut() {
        prefs().edit().remove(KEY_USER_ID).remove(KEY_IS_GUEST).apply();
    }

    public void markCleanupPending(long userId) {
        prefs().edit().putLong(KEY_CLEANUP_PENDING, userId).apply();
    }

    public long cleanupPendingUserId() {
        return prefs().getLong(KEY_CLEANUP_PENDING, NO_USER);
    }

    public void clearCleanupPending() {
        prefs().edit().remove(KEY_CLEANUP_PENDING).apply();
    }

    public boolean isLearnMapMode() {
        return prefs().getBoolean("learn_map_mode_" + userId(), false);
    }

    public void setLearnMapMode(boolean isMap) {
        prefs().edit().putBoolean("learn_map_mode_" + userId(), isMap).apply();
    }

    private SharedPreferences prefs() {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
