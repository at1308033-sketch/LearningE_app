package com.learninge.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.learninge.app.data.entity.XpEventEntity;
import com.learninge.app.data.model.XpSource;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Bảng {@code xp_events}: chỉ thêm; {@code xp_awarded} do server ghi đè khi đồng bộ.
 */
@Dao
public abstract class XpDao {

    public void insert(long userId, XpSource source, String refUuid, int correct, int wrong, int xp, LocalDate day,
                       long now) {
        XpEventEntity event = new XpEventEntity();
        event.uuid = UUID.randomUUID().toString();
        event.userId = userId;
        event.sourceType = source.name();
        event.refUuid = refUuid;
        event.correctCount = correct;
        event.wrongCount = wrong;
        event.totalCount = correct + wrong;
        event.xpLocal = xp;
        event.occurredAt = now;
        event.localDate = day.toString();
        event.updatedAt = now;
        insert(event);
    }

    @Insert
    abstract void insert(XpEventEntity event);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    public abstract long insertIfAbsent(XpEventEntity event);

    @Query("UPDATE xp_events SET xp_awarded = :xp WHERE uuid = :uuid")
    public abstract void saveAwarded(String uuid, int xp);

    /**
     * Tổng XP từ một ngày trở đi; ưu tiên số server đã tính.
     */
    public int sumFrom(long userId, LocalDate day) {
        return sumFrom(userId, day.toString());
    }

    @Query("SELECT COALESCE(SUM(COALESCE(xp_awarded, xp_local)), 0) FROM xp_events "
            + "WHERE user_id = :userId AND local_date >= :day")
    abstract int sumFrom(long userId, String day);
}
