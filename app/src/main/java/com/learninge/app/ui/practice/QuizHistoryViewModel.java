package com.learninge.app.ui.practice;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.learninge.app.core.Result;
import com.learninge.app.data.model.QuizAttemptSummary;
import com.learninge.app.ui.common.BaseViewModel;

import java.util.List;

/**
 * SCR-15 — Tải lịch sử các lượt làm quiz của người dùng.
 */
public class QuizHistoryViewModel extends BaseViewModel {
    private final MutableLiveData<Result<List<QuizAttemptSummary>>> attempts = new MutableLiveData<>();

    public QuizHistoryViewModel(@NonNull Application application) {
        super(application);
    }

    LiveData<Result<List<QuizAttemptSummary>>> attempts() {
        return attempts;
    }

    void load() {
        services.executors().dbRead().execute(() ->
                attempts.postValue(services.studyService().listQuizHistory()));
    }
}
