package com.learninge.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.learninge.app.data.entity.SyncStateEntity;
import com.learninge.app.data.model.SyncState;

import java.util.UUID;

/**
 * Bảng {@code sync_state} và số bản ghi chờ đẩy của mọi bảng đồng bộ.
 */
@Dao
public abstract class SyncStateDao {

    /**
     * Cấp mã máy cho người dùng ở lần đăng nhập đầu trên máy này.
     */
    public void insertIfAbsent(long userId) {
        SyncStateEntity state = new SyncStateEntity();
        state.userId = userId;
        state.deviceId = UUID.randomUUID().toString();
        insertIfAbsent(state);
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract void insertIfAbsent(SyncStateEntity state);

    @Query("SELECT device_id AS deviceId, pull_cursor AS cursor, last_sync_at AS lastSyncAt, "
            + "last_error_code AS lastErrorCode, last_error_at AS lastErrorAt, data_epoch AS dataEpoch "
            + "FROM sync_state WHERE user_id = :userId")
    public abstract SyncState find(long userId);

    @Query("UPDATE sync_state SET pull_cursor = :cursor WHERE user_id = :userId")
    public abstract void saveCursor(long userId, long cursor);

    @Query("UPDATE sync_state SET data_epoch = :epoch WHERE user_id = :userId")
    public abstract void saveEpoch(long userId, long epoch);

    @Query("UPDATE sync_state SET last_sync_at = :now, last_attempt_at = :now WHERE user_id = :userId")
    public abstract void saveSuccess(long userId, long now);

    @Query("UPDATE sync_state SET last_attempt_at = :now, last_error_code = :code, last_error_at = :now "
            + "WHERE user_id = :userId")
    public abstract void saveError(long userId, String code, long now);

    /**
     * Từ của người dùng đếm theo chủ bộ; các bảng khác có sẵn {@code user_id}.
     */
    @Query("SELECT (SELECT COUNT(*) FROM user_settings WHERE user_id = :userId AND dirty = 1) + "
            + "(SELECT COUNT(*) FROM decks WHERE owner_user_id = :userId AND dirty = 1) + "
            + "(SELECT COUNT(*) FROM words w JOIN decks d ON d.id = w.deck_id "
            + "WHERE d.owner_user_id = :userId AND w.dirty = 1) + "
            + "(SELECT COUNT(*) FROM card_progress WHERE user_id = :userId AND dirty = 1) + "
            + "(SELECT COUNT(*) FROM favorites WHERE user_id = :userId AND dirty = 1) + "
            + "(SELECT COUNT(*) FROM study_log WHERE user_id = :userId AND dirty = 1) + "
            + "(SELECT COUNT(*) FROM quiz_attempts WHERE user_id = :userId AND dirty = 1) + "
            + "(SELECT COUNT(*) FROM exam_attempts WHERE user_id = :userId AND dirty = 1) + "
            + "(SELECT COUNT(*) FROM xp_events WHERE user_id = :userId AND dirty = 1)")
    public abstract int countDirty(long userId);
}
