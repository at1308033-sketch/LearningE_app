package com.learninge.app.ui.practice;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.learninge.app.core.Result;
import com.learninge.app.data.model.QuizAttemptDetail;
import com.learninge.app.ui.common.BaseViewModel;

/**
 * SCR-14 — Tải chi tiết lượt quiz từ DB khi mở theo attemptId.
 */
public class QuizResultViewModel extends BaseViewModel {
    private final MutableLiveData<Result<QuizAttemptDetail>> detail = new MutableLiveData<>();

    public QuizResultViewModel(@NonNull Application application) {
        super(application);
    }

    LiveData<Result<QuizAttemptDetail>> detail() {
        return detail;
    }

    void load(long attemptId) {
        services.executors().dbRead().execute(() ->
                detail.postValue(services.studyService().getQuizAttempt(attemptId)));
    }
}
