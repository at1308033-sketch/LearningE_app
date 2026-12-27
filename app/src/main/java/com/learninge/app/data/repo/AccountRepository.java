package com.learninge.app.data.repo;

import com.learninge.app.data.dao.DeckDao;
import com.learninge.app.data.dao.SettingsDao;
import com.learninge.app.data.dao.SyncStateDao;
import com.learninge.app.data.dao.UserDao;
import com.learninge.app.data.db.AppDatabase;
import com.learninge.app.data.entity.DeckEntity;
import com.learninge.app.data.model.Settings;
import com.learninge.app.data.model.User;
import com.learninge.app.data.remote.RemoteSession;
import com.learninge.app.domain.rules.NotebookId;
import com.learninge.app.domain.rules.TextNormalizer;

/**
 * Dữ liệu tài khoản trên máy; mỗi phương thức ghi là một giao dịch. Gọi trên luồng {@code dbWrite}.
 */
public final class AccountRepository {
    public static final String NOTEBOOK_NAME = "Sổ tay của tôi";

    private final AppDatabase database;
    private final UserDao users;
    private final SettingsDao settings;
    private final SyncStateDao syncState;
    private final DeckDao decks;

    public AccountRepository(AppDatabase database) {
        this.database = database;
        users = database.userDao();
        settings = database.settingsDao();
        syncState = database.syncStateDao();
        decks = database.deckDao();
    }

    public static final String GUEST_UUID = "guest";
    public static final String GUEST_EMAIL = "guest@learninge.local";
    public static final String GUEST_NAME = "Khách";

    /**
     * Tạo hoặc lấy tài khoản Khách dùng cục bộ (không cần đăng nhập, hỗ trợ học offline).
     */
    public User ensureGuestUser(long now) {
        return database.runInTransaction(() -> {
            User existing = users.findByServerUuid(GUEST_UUID);
            if (existing != null) {
                return existing;
            }
            long userId = users.save(GUEST_UUID, GUEST_EMAIL, "guest", GUEST_NAME, now);
            settings.insertDefaults(userId);
            syncState.insertIfAbsent(userId);
            insertNotebook(userId, GUEST_UUID, now);
            return users.findById(userId);
        });
    }

    /**
     * Lưu tài khoản vừa đăng nhập. Dữ liệu của tài khoản khác trên máy bị xóa (đã hỏi người dùng trước đó).
     */
    public User signIn(RemoteSession session, long now) {
        return database.runInTransaction(() -> {
            User last = users.findLast();
            if (last != null && !last.serverUuid().equals(session.userId())) {
                users.delete(last.id());
            }
            long userId = users.save(session.userId(), session.email(), session.nickname(), session.displayName(), now);
            settings.insertDefaults(userId);
            syncState.insertIfAbsent(userId);
            insertNotebook(userId, session.userId(), session.createdAtMillis());
            return users.findById(userId);
        });
    }

    public void updatePreferences(long userId, String level, int dailyGoal, boolean reminderEnabled,
                                  int reminderMinute, long now) {
        settings.updatePreferences(userId, level, dailyGoal, reminderEnabled, reminderMinute, now);
    }

    public void updateProfile(long userId, String nickname, String displayName) {
        users.updateProfile(userId, nickname, displayName);
    }

    public User findById(long userId) {
        return users.findById(userId);
    }

    /**
     * Cài đặt học của tài khoản, null nếu chưa có.
     */
    public Settings findSettings(long userId) {
        return settings.find(userId);
    }

    public User findLast() {
        return users.findLast();
    }

    public int countPending(long userId) {
        return syncState.countDirty(userId);
    }

    public void delete(long userId) {
        users.delete(userId);
    }

    // Server tự tạo bộ này khi đăng ký nên bản trên máy chưa cần đẩy; lần đồng bộ đầu kéo trước, nếu server
    // chưa có thì SyncOutbox.queueMissingNotebook mới đẩy.
    private void insertNotebook(long userId, String serverUuid, long createdAt) {
        DeckEntity notebook = new DeckEntity();
        notebook.uuid = NotebookId.of(serverUuid);
        notebook.ownerUserId = userId;
        notebook.name = NOTEBOOK_NAME;
        notebook.nameNorm = TextNormalizer.normalize(NOTEBOOK_NAME);
        notebook.languageCode = "en";
        notebook.isDefault = true;
        notebook.createdAt = createdAt;
        notebook.updatedAt = createdAt;
        notebook.dirty = false;
        decks.insertIfAbsent(notebook);
    }
}
