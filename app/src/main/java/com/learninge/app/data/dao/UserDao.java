package com.learninge.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;

import com.learninge.app.data.entity.UserEntity;
import com.learninge.app.data.model.User;

/**
 * Bảng {@code users}: hồ sơ của các tài khoản đã đăng nhập trên máy.
 */
@Dao
public abstract class UserDao {
    private static final String SELECT = "SELECT id, server_uuid AS serverUuid, email, nickname, "
            + "display_name AS displayName, onboarded AS isOnboarded FROM users ";

    @Query(SELECT + "WHERE id = :id")
    public abstract User findById(long id);

    @Query(SELECT + "WHERE server_uuid = :uuid")
    public abstract User findByServerUuid(String uuid);

    /**
     * Tài khoản còn dữ liệu trên máy (nhiều nhất một vì đăng nhập tài khoản khác sẽ xóa tài khoản cũ), hoặc null.
     */
    @Query(SELECT + "ORDER BY id DESC LIMIT 1")
    public abstract User findLast();

    /**
     * Thêm hoặc cập nhật hồ sơ theo mã máy chủ; trả khóa cục bộ.
     */
    @Transaction
    public long save(String serverUuid, String email, String nickname, String displayName, long now) {
        User existing = findByServerUuid(serverUuid);
        if (existing != null) {
            updateAccount(existing.id(), email, nickname, displayName);
            return existing.id();
        }
        UserEntity user = new UserEntity();
        user.serverUuid = serverUuid;
        user.email = email;
        user.nickname = nickname;
        user.displayName = displayName;
        user.createdAt = now;
        return insert(user);
    }

    @Insert
    abstract long insert(UserEntity user);

    @Query("UPDATE users SET email = :email, nickname = :nickname, display_name = :displayName WHERE id = :id")
    abstract void updateAccount(long id, String email, String nickname, String displayName);

    /**
     * Cập nhật hồ sơ hiển thị; email và mã máy chủ không đổi.
     */
    @Query("UPDATE users SET nickname = :nickname, display_name = :displayName WHERE id = :id")
    public abstract void updateProfile(long id, String nickname, String displayName);

    /**
     * Xóa người dùng cùng toàn bộ dữ liệu của họ trên máy (CASCADE).
     */
    @Query("DELETE FROM users WHERE id = :id")
    public abstract void delete(long id);
}
