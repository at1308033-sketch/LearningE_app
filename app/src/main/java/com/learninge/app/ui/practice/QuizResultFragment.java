package com.learninge.app.ui.practice;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavBackStackEntry;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.learninge.app.R;
import com.learninge.app.data.model.QuizAttemptDetail;
import com.learninge.app.data.model.QuizAttemptSummary;
import com.learninge.app.data.model.QuizWrongAnswer;
import com.learninge.app.databinding.FragmentQuizResultBinding;
import com.learninge.app.databinding.ItemQuizWrongBinding;
import com.learninge.app.domain.DeckService;
import com.learninge.app.ui.common.BaseFragment;
import com.learninge.app.ui.common.ErrorMessages;
import com.learninge.app.ui.common.Motion;

import java.util.List;

/**
 * Kết quả quiz (mở sau khi làm quiz hoặc từ lịch sử quiz).
 */
public class QuizResultFragment extends BaseFragment {
    private static final long SCORE_ANIM_MILLIS = 600;
    private static final int SCORE_MAX = 100;

    private boolean isFirstRender = true;

    public QuizResultFragment() {
        super(R.layout.fragment_quiz_result);
    }

    @Override
    protected boolean hasDarkHeader() {
        return true;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        isFirstRender = true;
        FragmentQuizResultBinding binding = FragmentQuizResultBinding.bind(view);
        padStatusBar(binding.headerQuizResult);
        QuizResultFragmentArgs args = QuizResultFragmentArgs.fromBundle(requireArguments());
        NavController nav = NavHostFragment.findNavController(this);

        binding.btnQuizBack.setOnClickListener(v -> {
            NavBackStackEntry prev = nav.getPreviousBackStackEntry();
            if (prev != null && prev.getDestination().getId() == R.id.quiz_history_fragment) {
                nav.navigateUp();
            } else if (!nav.popBackStack(R.id.practice_fragment, false)) {
                nav.navigateUp();
            }
        });

        long attemptId = args.getAttemptId();
        if (attemptId > 0) {
            QuizResultViewModel viewModel = new ViewModelProvider(this).get(QuizResultViewModel.class);
            viewModel.detail().observe(getViewLifecycleOwner(), result -> {
                if (result.isOk()) {
                    QuizAttemptDetail data = result.value;
                    QuizAttemptSummary s = data.summary();
                    renderResult(binding, nav, s.deckId(), s.deckName(), s.score(),
                            s.correctCount(), s.totalCount(), s.durationSec(), data.wrongAnswers());
                } else if (args.getTotal() > 0) {
                    int pct = (int) Math.round(args.getCorrect() * 100.0 / args.getTotal());
                    renderResult(binding, nav, args.getDeckId(), args.getDeckName(), pct,
                            args.getCorrect(), args.getTotal(), 0, List.of());
                } else {
                    Snackbar.make(view, ErrorMessages.of(requireContext(), result.error), Snackbar.LENGTH_LONG).show();
                    nav.navigateUp();
                }
            });
            viewModel.load(attemptId);
        } else {
            int correct = args.getCorrect();
            int total = args.getTotal();
            int pct = total > 0 ? (int) Math.round(correct * 100.0 / total) : 0;
            renderResult(binding, nav, args.getDeckId(), args.getDeckName(), pct,
                    correct, total, 0, List.of());
        }
    }

    private void renderResult(FragmentQuizResultBinding binding, NavController nav,
                              long deckId, String deckName, int score,
                              int correct, int total, int durationSec,
                              List<QuizWrongAnswer> wrongAnswers) {
        int pct = total > 0 ? (int) Math.round(correct * 100.0 / total) : score;
        String safeName = deckName != null && !deckName.isBlank() ? deckName : getString(R.string.quiz_button_label);
        binding.tvQuizResultTitle.setText(getString(R.string.quiz_result_header, safeName));
        binding.tvQuizResultHeadline.setText(pct >= 70
                ? R.string.quiz_result_great
                : (pct >= 40 ? R.string.quiz_result_good : R.string.quiz_result_keep_going));

        int indicatorColor = pct >= 80 ? R.color.success : (pct >= 50 ? R.color.feat_streak : R.color.error);
        binding.piQuizResult.setIndicatorColor(ContextCompat.getColor(requireContext(), indicatorColor));

        if (isFirstRender) {
            isFirstRender = false;
            Motion.animateScoreRing(binding.piQuizResult, binding.tvQuizResultScoreNum, pct, SCORE_ANIM_MILLIS);
            Motion.appear(binding.ivQuizCelebration);
        } else {
            binding.piQuizResult.setMax(SCORE_MAX);
            binding.piQuizResult.setProgress(pct);
            binding.tvQuizResultScoreNum.setText(String.valueOf(pct));
        }

        binding.flQuizScoreRing.setContentDescription(getString(R.string.quiz_result_score_a11y, pct, correct, total));
        binding.tvQuizResultScore.setText(durationSec > 0
                ? getString(R.string.quiz_result_summary_duration, correct, total, durationSec / 60, durationSec % 60)
                : getString(R.string.quiz_result_score, correct, total));

        binding.llQuizWrong.removeAllViews();
        if (wrongAnswers == null || wrongAnswers.isEmpty()) {
            binding.llQuizWrongSection.setVisibility(View.GONE);
        } else {
            binding.llQuizWrongSection.setVisibility(View.VISIBLE);
            binding.tvQuizWrongHeader.setText(getString(R.string.quiz_wrong_section_title, wrongAnswers.size()));
            LayoutInflater inflater = LayoutInflater.from(binding.llQuizWrong.getContext());
            for (QuizWrongAnswer wrong : wrongAnswers) {
                ItemQuizWrongBinding item = ItemQuizWrongBinding.inflate(inflater, binding.llQuizWrong, true);
                item.tvWrongPrompt.setText(wrong.prompt());
                item.tvWrongUser.setText(getString(R.string.quiz_wrong_user_answer, wrong.userAnswer()));
                item.tvWrongCorrect.setText(getString(R.string.quiz_wrong_correct_answer, wrong.correctAnswer()));
            }
        }

        boolean canRetry = deckId > 0 || deckId == DeckService.FAVORITES;
        binding.btnQuizRetry.setVisibility(canRetry ? View.VISIBLE : View.GONE);
        if (canRetry) {
            binding.btnQuizRetry.setOnClickListener(v -> {
                if (nav.getCurrentDestination() != null
                        && nav.getCurrentDestination().getId() == R.id.quiz_result_fragment) {
                    nav.navigate(QuizResultFragmentDirections.actionQuizResultToQuiz(deckId, safeName));
                }
            });
        } else {
            binding.btnQuizRetry.setOnClickListener(null);
        }
    }
}
