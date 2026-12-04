package com.learninge.app.data.remote;

/**
 * Hồ sơ máy chủ trả sau khi sửa (UpdateMe), dạng model của app.
 */
public record RemoteProfile(String email, String nickname, String displayName) {
}
