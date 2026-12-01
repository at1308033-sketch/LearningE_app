package com.learninge.app.ui.practice;

import android.animation.Animator;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.learninge.app.R;
import com.learninge.app.databinding.FragmentQuizBinding;
import com.learninge.app.databinding.ItemOptionBinding;
import com.learninge.app.ui.common.BaseFragment;
import com.learninge.app.ui.common.Motion;
import com.learninge.app.ui.common.TtsHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * SCR-13 Làm quiz chủ đề.
 */
public class QuizFragment extends BaseFragment {
    private static final String[] LETTERS = {"A", "B", "C", "D"};
    private static final long COLOR_ANIM_MS = 200;

    private final List<Animator> optionAnimators = new ArrayList<>();
    private TtsHelper tts;
    private int lastAnimatedIndex = -1;

    public QuizFragment() {
        super(R.layout.fragment_quiz);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentQuizBinding binding = FragmentQuizBinding.bind(view);
        QuizFragmentArgs args = QuizFragmentArgs.fromBundle(requireArguments());
        QuizViewModel viewModel = new ViewModelProvider(this).get(QuizViewModel.class);
        tts = new TtsHelper(requireContext(), this);

        binding.btnQuizClose.setOnClickListener(v -> confirmExit());
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        confirmExit();
                    }
                });

        viewModel.state().observe(getViewLifecycleOwner(), state -> render(binding, viewModel, state));
        viewModel.error().observe(getViewLifecycleOwner(), resId -> {
            if (resId == null) return;
            Toast.makeText(requireContext(), resId, Toast.LENGTH_LONG).show();
            NavHostFragment.findNavController(this).navigateUp();
        });
        viewModel.finished().observe(getViewLifecycleOwner(), fin -> {
            NavHostFragment.findNavController(this).navigate(
                    QuizFragmentDirections.actionQuizToResult()
                            .setDeckId(args.getDeckId())
                            .setDeckName(fin.deckName())
                            .setCorrect(fin.correct())
                            .setTotal(fin.total())
                            .setAttemptId(fin.attemptId()));
        });

        viewModel.start(args.getDeckId(), args.getDeckName());
    }

    private void render(FragmentQuizBinding binding, QuizViewModel viewModel, QuizViewModel.State state) {
        QuizViewModel.Question q = state.question();
        binding.tvQuizTerm.setText(q.term());
        boolean hasReading = q.reading() != null && !q.reading().isBlank();
        binding.tvQuizReading.setVisibility(hasReading ? View.VISIBLE : View.GONE);
        binding.tvQuizReading.setText(hasReading ? q.reading() : null);

        binding.btnQuizSpeak.setOnClickListener(v ->
                tts.speak(q.term(), "en", () -> {}));

        int progress = state.index() + 1;
        binding.piQuiz.setMax(state.total());
        binding.piQuiz.setProgress(progress);
        binding.tvQuizPosition.setText(getString(R.string.study_position, progress, state.total()));

        // Feedback / Explanation Card
        boolean hasResult = state.selectedIndex() != null;
        boolean shouldAnimate = false;
        if (hasResult) {
            shouldAnimate = (lastAnimatedIndex != state.index()) && Motion.isEnabled(requireContext());
            lastAnimatedIndex = state.index();
            binding.cardQuizFeedback.setVisibility(View.VISIBLE);
            if (shouldAnimate) {
                Motion.appear(binding.cardQuizFeedback);
            }
            String correctMeaning = q.options().get(q.correctIndex());
            if (Boolean.TRUE.equals(state.isCorrect())) {
                binding.cardQuizFeedback.setCardBackgroundColor(
                        ContextCompat.getColor(requireContext(), R.color.success_container));
                binding.tvQuizFeedbackTitle.setTextColor(
                        ContextCompat.getColor(requireContext(), R.color.success));
                binding.tvQuizFeedbackTitle.setText(R.string.quiz_feedback_correct);
            } else {
                binding.cardQuizFeedback.setCardBackgroundColor(
                        ContextCompat.getColor(requireContext(), R.color.error_container));
                binding.tvQuizFeedbackTitle.setTextColor(
                        ContextCompat.getColor(requireContext(), R.color.error));
                binding.tvQuizFeedbackTitle.setText(
                        getString(R.string.quiz_feedback_wrong_prefix) + " " + correctMeaning);
            }

            if (q.example() != null && !q.example().isBlank()) {
                String ex = q.example();
                if (q.exampleTranslation() != null && !q.exampleTranslation().isBlank()) {
                    ex += "\n" + q.exampleTranslation();
                }
                binding.tvQuizFeedbackExample.setText(ex);
                binding.tvQuizFeedbackExample.setVisibility(View.VISIBLE);
            } else {
                binding.tvQuizFeedbackExample.setVisibility(View.GONE);
            }
        } else {
            binding.cardQuizFeedback.setVisibility(View.GONE);
        }

        cancelOptionAnimators();
        binding.llQuizOptions.removeAllViews();
        int startBg = ContextCompat.getColor(requireContext(), R.color.surface);
        int startStroke = ContextCompat.getColor(requireContext(), R.color.outline_strong);
        for (int i = 0; i < q.options().size(); i++) {
            ItemOptionBinding item = ItemOptionBinding.inflate(
                    LayoutInflater.from(binding.llQuizOptions.getContext()), binding.llQuizOptions, true);
            final int idx = i;
            item.tvLetter.setText(LETTERS[i]);
            item.tvOption.setText(q.options().get(i));

            if (hasResult) {
                // Show result colors
                boolean isCorrect = i == q.correctIndex();
                boolean isSelected = state.selectedIndex() == i;
                int cardColor, strokeColor, letterColor, letterBg;
                if (isCorrect) {
                    cardColor = R.color.success_container;
                    strokeColor = R.color.success;
                    letterBg = R.color.success;
                    letterColor = R.color.on_hero;
                } else if (isSelected) {
                    cardColor = R.color.error_container;
                    strokeColor = R.color.error;
                    letterBg = R.color.error;
                    letterColor = R.color.on_hero;
                } else {
                    cardColor = R.color.surface;
                    strokeColor = R.color.outline_strong;
                    letterBg = R.color.surface_variant;
                    letterColor = R.color.on_surface;
                }
                int targetBg = ContextCompat.getColor(requireContext(), cardColor);
                int targetStroke = ContextCompat.getColor(requireContext(), strokeColor);
                if (shouldAnimate && (isCorrect || isSelected)) {
                    animateCardColor(item, startBg, targetBg, startStroke, targetStroke);
                } else {
                    item.cardOption.setCardBackgroundColor(targetBg);
                    item.cardOption.setStrokeColor(targetStroke);
                }
                item.cardOption.setStrokeWidth(getResources().getDimensionPixelSize(
                        isCorrect || isSelected ? R.dimen.stroke_selected : R.dimen.stroke_card));
                item.tvLetter.setBackgroundTintList(ColorStateList.valueOf(
                        ContextCompat.getColor(requireContext(), letterBg)));
                item.tvLetter.setTextColor(ContextCompat.getColor(requireContext(), letterColor));
                item.ivOptionCheck.setVisibility(isCorrect ? View.VISIBLE : View.INVISIBLE);
                item.cardOption.setClickable(false);
            } else {
                // Normal unselected state
                item.cardOption.setCardBackgroundColor(startBg);
                item.cardOption.setStrokeColor(startStroke);
                item.cardOption.setStrokeWidth(getResources().getDimensionPixelSize(R.dimen.stroke_card));
                item.tvLetter.setBackgroundTintList(ColorStateList.valueOf(
                        ContextCompat.getColor(requireContext(), R.color.surface_variant)));
                item.tvLetter.setTextColor(ContextCompat.getColor(requireContext(), R.color.on_surface));
                item.ivOptionCheck.setVisibility(View.INVISIBLE);
                item.cardOption.setOnClickListener(v -> viewModel.select(idx));
            }
        }
    }

    private void animateCardColor(ItemOptionBinding item, int fromBg, int toBg, int fromStroke, int toStroke) {
        ValueAnimator bgAnim = ValueAnimator.ofObject(new ArgbEvaluator(), fromBg, toBg);
        bgAnim.setDuration(COLOR_ANIM_MS);
        bgAnim.addUpdateListener(anim -> item.cardOption.setCardBackgroundColor((int) anim.getAnimatedValue()));
        optionAnimators.add(bgAnim);
        bgAnim.start();

        ValueAnimator strokeAnim = ValueAnimator.ofObject(new ArgbEvaluator(), fromStroke, toStroke);
        strokeAnim.setDuration(COLOR_ANIM_MS);
        strokeAnim.addUpdateListener(anim -> item.cardOption.setStrokeColor((int) anim.getAnimatedValue()));
        optionAnimators.add(strokeAnim);
        strokeAnim.start();
    }

    private void cancelOptionAnimators() {
        for (Animator anim : optionAnimators) {
            anim.cancel();
        }
        optionAnimators.clear();
    }

    @Override
    public void onDestroyView() {
        cancelOptionAnimators();
        super.onDestroyView();
    }

    private void confirmExit() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.quiz_exit_title)
                .setMessage(R.string.quiz_exit_message)
                .setNegativeButton(R.string.exam_exit_stay, null)
                .setPositiveButton(R.string.exam_exit_leave, (d, w) ->
                        NavHostFragment.findNavController(this).navigateUp())
                .show();
    }
}
