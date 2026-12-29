package com.learninge.app.ui.auth;

import android.app.Application;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.learninge.app.core.ErrorCode;
import com.learninge.app.core.Result;
import com.learninge.app.data.model.User;
import com.learninge.app.domain.AuthService;
import com.learninge.app.domain.rules.AccountRules;
import com.learninge.app.domain.rules.RegisterForm;
import com.learninge.app.ui.common.BaseViewModel;

import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Gửi form đăng nhập/đăng ký trên luồng {@code io}; chặn bấm đúp khi đang gửi.
 */
public class AuthFormViewModel extends BaseViewModel {
    private final MutableLiveData<String> lastEmail = new MutableLiveData<>();
    private final MutableLiveData<AuthService.SwitchLoss> switchWarning = new MutableLiveData<>();
    private final MutableLiveData<AuthFormState> state = new MutableLiveData<>(AuthFormState.IDLE);
    /** Token Cloudflare Turnstile đang có ở màn Đăng ký; null = chưa có hoặc đã dùng. */
    private final MutableLiveData<String> turnstileToken = new MutableLiveData<>();
    /** Thao tác gửi đang chờ người dùng đồng ý mất thay đổi chưa đồng bộ; null = không chờ. */
    private Runnable pendingSwitch;

    public AuthFormViewModel(@NonNull Application application) {
        super(application);
    }

    LiveData<AuthFormState> state() {
        return state;
    }

    LiveData<String> lastEmail() {
        return lastEmail;
    }

    /**
     * Số thay đổi sẽ mất nếu đăng nhập/đăng ký tài khoản khác; null khi không cần hỏi.
     */
    LiveData<AuthService.SwitchLoss> switchWarning() {
        return switchWarning;
    }

    void loadLastEmail() {
        services.executors().dbRead().execute(() -> lastEmail.postValue(services.authService().lastEmail()));
    }

    /**
     * Đăng nhập, kiểm tra trường trước rồi mới hỏi nếu máy còn thay đổi chưa đồng bộ của tài khoản khác.
     */
    void login(String email, String password) {
        if (isLoading()) {
            return;
        }
        Set<AccountRules.Field> errors = AccountRules.checkLogin(email, password);
        if (!errors.isEmpty()) {
            state.setValue(AuthFormState.failed(invalid(errors), SystemClock.elapsedRealtime()));
            return;
        }
        guardSwitch(email, () -> submit(() -> services.authService().login(email, password)));
    }

    /**
     * Đăng nhập với Google bằng ID token đã lấy. {@code email} là email Google người dùng chọn, dùng để hỏi
     * như đăng nhập thường.
     */
    void signInWithGoogle(String idToken, String email) {
        guardSwitch(email, () -> submit(() -> services.authService().signInWithGoogle(idToken)));
    }

    /** Người dùng chọn tiếp tục ở hộp thoại đổi tài khoản. */
    void continueSwitch() {
        Runnable action = pendingSwitch;
        pendingSwitch = null;
        switchWarning.setValue(null);
        if (action != null) {
            action.run();
        }
    }

    /** Đang gửi thì không mở thêm bảng chọn Google. */
    boolean isLoading() {
        return state.getValue() != null && state.getValue().isLoading();
    }

    void cancelSwitch() {
        pendingSwitch = null;
        switchWarning.setValue(null);
    }

    private void guardSwitch(String email, Runnable action) {
        services.executors().dbRead().execute(() -> {
            AuthService.SwitchLoss loss = services.authService().switchLossFor(email);
            services.executors().main().execute(() -> {
                pendingSwitch = action;
                if (loss.pendingCount() > 0) {
                    switchWarning.setValue(loss);
                } else {
                    continueSwitch();
                }
            });
        });
    }

    /**
     * Có mạng trở lại thì bỏ cảnh báo mất mạng, giữ nguyên dữ liệu đã nhập.
     */
    void onNetworkChanged(boolean isOnline) {
        AuthFormState current = state.getValue();
        if (isOnline && current != null && current.error() == ErrorCode.NETWORK_OFFLINE) {
            state.setValue(AuthFormState.IDLE);
        }
    }

    LiveData<String> turnstileToken() {
        return turnstileToken;
    }

    /** Widget cấp token mới, hoặc {@code null} khi token cũ hết hiệu lực. */
    void setTurnstileToken(String token) {
        turnstileToken.setValue(token);
    }

    /**
     * {@code isTurnstileEnabled}: bản build bật Turnstile, khi đó gửi kèm token hiện có.
     */
    void register(RegisterForm form, boolean isTurnstileEnabled) {
        if (isLoading()) {
            return;
        }
        Set<AccountRules.Field> errors = AccountRules.checkRegister(form);
        if (!errors.isEmpty()) {
            state.setValue(AuthFormState.failed(invalid(errors), SystemClock.elapsedRealtime()));
            return;
        }
        guardSwitch(form.email(), () -> {
            String token = TurnstileRules.tokenToSend(isTurnstileEnabled, turnstileToken.getValue());
            submit(() -> services.authService().register(form, token));
            // Token chỉ dùng được một lần: gửi đi là bỏ, lỗi thì màn hình reset widget để lấy token mới. Bỏ sau
            // submit để màn hình đã thấy trạng thái đang gửi.
            turnstileToken.setValue(null);
        });
    }

    private static Result<User> invalid(Set<AccountRules.Field> errors) {
        return Result.error(ErrorCode.VALIDATION, errors.stream().map(Enum::name).collect(Collectors.joining(",")));
    }

    private void submit(Supplier<Result<User>> request) {
        if (state.getValue() != null && state.getValue().isLoading()) {
            return;
        }
        state.setValue(AuthFormState.LOADING);
        services.executors().io().execute(() -> {
            Result<User> result = request.get();
            if (result.isOk()) {
                // Máy thứ hai kéo dữ liệu về ngay (bỏ qua khi email chưa xác thực).
                services.syncScheduler().onSignedIn();
            }
            state.postValue(result.isOk() ? AuthFormState.done(services.authService().needsEmailVerification())
                    : AuthFormState.failed(result, SystemClock.elapsedRealtime()));
        });
    }
}
