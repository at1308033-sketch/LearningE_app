package com.learninge.app.ui.auth;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.learninge.app.BuildConfig;
import com.learninge.app.R;
import com.learninge.app.core.ErrorCode;

/**
 * Luồng chưa đăng nhập (màn hình chờ, đăng nhập, đăng ký, quên mật khẩu). Tách khỏi {@code MainActivity} để nút back không quay lại màn đăng nhập.
 */
public class AuthActivity extends AppCompatActivity {

    private static final String EXTRA_REASON = "reason";
    public static final String EXTRA_FORCE_LOGIN = "force_login";

    /**
     * Mở lại luồng đăng nhập và xóa ngăn xếp của luồng chính. {@code reason} null = người dùng tự đăng xuất.
     */
    public static Intent newTask(Context context, @Nullable ErrorCode reason) {
        Intent intent = new Intent(context, AuthActivity.class)
                .putExtra(EXTRA_REASON, reason == null ? null : reason.name())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        if (reason != null) {
            intent.putExtra(EXTRA_FORCE_LOGIN, true);
        }
        return intent;
    }

    /**
     * Mở luồng đăng nhập bắt buộc hiển thị màn hình đăng nhập (ví dụ từ trang profile Me).
     */
    public static Intent newLoginTask(Context context) {
        return new Intent(context, AuthActivity.class)
                .putExtra(EXTRA_FORCE_LOGIN, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
    }

    /**
     * Mở màn hình đăng nhập từ chế độ Khách mà không xóa ngăn xếp để nút Back quay lại được chế độ Khách.
     */
    public static Intent newGuestLoginIntent(Context context) {
        return new Intent(context, AuthActivity.class)
                .putExtra(EXTRA_FORCE_LOGIN, true);
    }

    public boolean isForceLogin() {
        return getIntent().getBooleanExtra(EXTRA_FORCE_LOGIN, false);
    }

    /**
     * Vì sao phiên trước kết thúc, null nếu không phải do máy chủ.
     */
    @Nullable
    ErrorCode endReason() {
        String name = getIntent().getStringExtra(EXTRA_REASON);
        return name == null ? null : ErrorCode.valueOf(name);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_auth);
        View root = findViewById(R.id.nav_host_auth);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            view.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });
        requestLocalNetworkForDebug();
    }

    // Android 17 (API 37) chặn mọi kết nối tới mạng nội bộ, kể cả 10.0.2.2 của emulator, nếu chưa có quyền này.
    // Chỉ bản debug gọi máy chủ nội bộ; bản release gọi máy chủ công khai qua TLS nên không cần.
    private void requestLocalNetworkForDebug() {
        String localNetworkPermission = "android.permission.ACCESS_LOCAL_NETWORK";
        boolean isNeeded = BuildConfig.DEBUG && Build.VERSION.SDK_INT >= 37;
        if (isNeeded && checkSelfPermission(localNetworkPermission)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{localNetworkPermission}, 0);
        }
    }
}
