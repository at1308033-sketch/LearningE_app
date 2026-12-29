package com.learninge.app.ui.me;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.learninge.app.core.ErrorCode;
import com.learninge.app.core.Result;
import com.learninge.app.ui.common.BaseViewModel;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Đổi mật khẩu.
 */
public class ChangePasswordViewModel extends BaseViewModel {

    private final MutableLiveData<Result<Void>> result = new MutableLiveData<>();
    private final AtomicBoolean isBusy = new AtomicBoolean();

    public ChangePasswordViewModel(@NonNull Application application) {
        super(application);
    }

    LiveData<Result<Void>> result() {
        return result;
    }

    void consumeResult() {
        result.setValue(null);
    }

    void change(String current, String newPwd, String confirm) {
        if (!isBusy.compareAndSet(false, true)) {
            return;
        }
        if (current.isEmpty() || newPwd.isEmpty() || confirm.isEmpty()) {
            isBusy.set(false);
            result.setValue(Result.error(ErrorCode.VALIDATION, "EMPTY"));
            return;
        }
        if (!newPwd.equals(confirm)) {
            isBusy.set(false);
            result.setValue(Result.error(ErrorCode.VALIDATION, "MISMATCH"));
            return;
        }
        services.executors().io().execute(() -> {
            try {
                Result<Void> r = services.authService().changePassword(current, newPwd);
                result.postValue(r);
            } finally {
                isBusy.set(false);
            }
        });
    }
}
