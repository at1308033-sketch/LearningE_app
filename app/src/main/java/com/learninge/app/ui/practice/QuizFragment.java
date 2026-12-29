package com.learninge.app.ui.practice;

import android.animation.Animator;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.learninge.app.R;
import com.learninge.app.databinding.FragmentQuizBinding;
import com.learninge.app.databinding.ItemOptionBinding;
import com.learninge.app.domain.rules.QuizGenerator;
import com.learninge.app.domain.rules.QuizQuestionType;
import com.learninge.app.ui.common.BaseFragment;
import com.learninge.app.ui.common.Motion;
import com.learninge.app.ui.common.TtsHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * Làm quiz chủ đề: trắc nghiệm Anh→Việt, Việt→Anh, nghe chọn từ, điền từ, sắp xếp câu.
 */
public class QuizFragment extends BaseFragment {
    private static final String[] LETTERS = {"A", "B", "C", "D"};
    private static final long COLOR_ANIM_MS = 200;
    private static final String STATE_RENDERED_INDEX = "rendered_index";
    private static final String STATE_LAST_ANIMATED_INDEX = "last_animated_index";
    private static final String STATE_LAST_SPOKEN_INDEX = "last_spoken_index";
    private static final String STATE_BANK = "bank";
    private static final String STATE_PLACED = "placed";

    private final List<Animator> optionAnimators = new ArrayList<>();
    private final List<String> bank = new ArrayList<>();
    private final List<String> placed = new ArrayList<>();
    private TtsHelper tts;
    private Dialog exitDialog;
    private int lastAnimatedIndex = -1;
    private int renderedIndex = -1;
    private int lastSpokenIndex = -1;

    public QuizFragment() {
        super(R.layout.fragment_quiz);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        if (savedInstanceState != null) {
            renderedIndex = savedInstanceState.getInt(STATE_RENDERED_INDEX, -1);
            lastAnimatedIndex = savedInstanceState.getInt(STATE_LAST_ANIMATED_INDEX, -1);
            lastSpokenIndex = savedInstanceState.getInt(STATE_LAST_SPOKEN_INDEX, -1);
            ArrayList<String> savedBank = savedInstanceState.getStringArrayList(STATE_BANK);
            ArrayList<String> savedPlaced = savedInstanceState.getStringArrayList(STATE_PLACED);
            bank.clear();
            if (savedBank != null) {
                bank.addAll(savedBank);
            }
            placed.clear();
            if (savedPlaced != null) {
                placed.addAll(savedPlaced);
            }
        }
        FragmentQuizBinding binding = FragmentQuizBinding.bind(view);
        QuizFragmentArgs args = QuizFragmentArgs.fromBundle(requireArguments());
        QuizViewModel viewModel = new ViewModelProvider(this).get(QuizViewModel.class);
        tts = new TtsHelper(requireContext(), getViewLifecycleOwner());
        padStatusBar(binding.headerQuiz);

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
            dismissExitDialog();
            if (!isAdded()) {
                return;
            }
            NavController nav = NavHostFragment.findNavController(this);
            if (nav.getCurrentDestination() != null
                    && nav.getCurrentDestination().getId() == R.id.quiz_fragment) {
                nav.navigate(QuizFragmentDirections.actionQuizToResult()
                        .setDeckId(args.getDeckId())
                        .setDeckName(fin.deckName())
                        .setCorrect(fin.correct())
                        .setTotal(fin.total())
                        .setAttemptId(fin.attemptId()));
            }
        });

        viewModel.start(args.getDeckId(), args.getDeckName());
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_RENDERED_INDEX, renderedIndex);
        outState.putInt(STATE_LAST_ANIMATED_INDEX, lastAnimatedIndex);
        outState.putInt(STATE_LAST_SPOKEN_INDEX, lastSpokenIndex);
        outState.putStringArrayList(STATE_BANK, new ArrayList<>(bank));
        outState.putStringArrayList(STATE_PLACED, new ArrayList<>(placed));
    }

    private void render(FragmentQuizBinding binding, QuizViewModel viewModel, QuizViewModel.State state) {
        QuizQuestionType type = state.type();
        boolean isChoice = type == QuizQuestionType.MCQ_TERM_MEANING
                || type == QuizQuestionType.MCQ_MEANING_TERM
                || type == QuizQuestionType.LISTEN;

        int progress = state.index() + 1;
        binding.piQuiz.setMax(state.total());
        binding.piQuiz.setProgress(progress);
        binding.tvQuizPosition.setText(getString(R.string.study_position, progress, state.total()));

        binding.tvQuizHint.setVisibility(state.hint() == null ? View.GONE : View.VISIBLE);
        binding.tvQuizHint.setText(state.hint());
        binding.tvQuizHint.setContentDescription(state.hint());

        renderPrompt(binding, state, type);

        binding.llQuizOptions.setVisibility(isChoice ? View.VISIBLE : View.GONE);
        binding.llQuizFill.setVisibility(type == QuizQuestionType.FILL ? View.VISIBLE : View.GONE);
        binding.llQuizOrder.setVisibility(type == QuizQuestionType.REORDER ? View.VISIBLE : View.GONE);

        boolean animateAnswer = state.answered() && lastAnimatedIndex != state.index();
        if (state.answered()) {
            lastAnimatedIndex = state.index();
        }
        renderFeedback(binding, state, animateAnswer);
        if (isChoice) {
            renderOptions(binding, viewModel, state, animateAnswer);
        } else if (type == QuizQuestionType.FILL) {
            renderFill(binding, viewModel, state);
        } else {
            renderOrder(binding, viewModel, state);
        }
    }

    private void renderPrompt(FragmentQuizBinding binding, QuizViewModel.State state, QuizQuestionType type) {
        boolean listen = type == QuizQuestionType.LISTEN;
        binding.tvQuizTerm.setVisibility(listen ? View.GONE : View.VISIBLE);
        binding.tvQuizTerm.setText(listen ? null : state.prompt());

        // Dòng gợi ý: phiên âm (Anh → Việt), nghĩa và độ dài từ (điền từ).
        binding.tvQuizReading.setVisibility(state.clue() == null ? View.GONE : View.VISIBLE);
        binding.tvQuizReading.setText(state.clue());

        boolean showSpeak = listen || type == QuizQuestionType.MCQ_TERM_MEANING;
        binding.btnQuizSpeak.setVisibility(showSpeak ? View.VISIBLE : View.GONE);
        binding.btnQuizSpeak.setOnClickListener(v -> speak(state));

        // Nghe chọn từ: tự phát âm một lần cho mỗi câu, không phát lại sau khi đã trả lời.
        if (listen && !state.answered() && lastSpokenIndex != state.index()) {
            lastSpokenIndex = state.index();
            speak(state);
        }
    }

    private void speak(QuizViewModel.State state) {
        if (state.ttsLocale() != null && state.term() != null && !state.term().isBlank()) {
            tts.speak(state.term(), state.ttsLocale(), () -> { });
        }
    }

    private void renderFeedback(FragmentQuizBinding binding, QuizViewModel.State state, boolean shouldAnimate) {
        if (!state.answered()) {
            binding.cardQuizFeedback.setVisibility(View.GONE);
            return;
        }
        binding.cardQuizFeedback.setVisibility(View.VISIBLE);
        if (shouldAnimate && Motion.isEnabled(requireContext())) {
            Motion.appear(binding.cardQuizFeedback);
        }
        if (state.correct()) {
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
            String heading = getString(R.string.quiz_feedback_wrong_prefix) + " " + state.correctAnswer();
            if (state.userAnswer() != null && !state.userAnswer().isBlank()) {
                heading += "\n" + getString(R.string.quiz_answer_your) + ": " + state.userAnswer().trim();
            }
            binding.tvQuizFeedbackTitle.setText(heading);
        }

        if (state.example() != null && !state.example().isBlank()) {
            String example = state.example();
            if (state.exampleTranslation() != null && !state.exampleTranslation().isBlank()) {
                example += "\n" + state.exampleTranslation();
            }
            binding.tvQuizFeedbackExample.setText(example);
            binding.tvQuizFeedbackExample.setVisibility(View.VISIBLE);
        } else {
            binding.tvQuizFeedbackExample.setVisibility(View.GONE);
        }
    }

    private void renderOptions(FragmentQuizBinding binding, QuizViewModel viewModel, QuizViewModel.State state,
                               boolean animateAnswer) {
        boolean answered = state.answered();
        boolean shouldAnimate = animateAnswer && Motion.isEnabled(requireContext())
                && state.selectedIndex() != null;
        cancelOptionAnimators();
        binding.llQuizOptions.removeAllViews();
        int startBg = ContextCompat.getColor(requireContext(), R.color.surface);
        int startStroke = ContextCompat.getColor(requireContext(), R.color.outline_strong);
        for (int i = 0; i < state.options().size(); i++) {
            ItemOptionBinding item = ItemOptionBinding.inflate(
                    LayoutInflater.from(binding.llQuizOptions.getContext()), binding.llQuizOptions, true);
            final int idx = i;
            item.tvLetter.setText(LETTERS[i]);
            item.tvOption.setText(state.options().get(i));
            boolean isCorrectOption = state.options().get(i).equals(state.correctAnswer());

            if (answered) {
                boolean isSelected = state.selectedIndex() != null && state.selectedIndex() == i;
                int cardColor;
                int strokeColor;
                int letterBg;
                int letterColor;
                if (isCorrectOption) {
                    cardColor = R.color.success_container;
                    strokeColor = R.color.success;
                    letterBg = R.color.success;
                    letterColor = R.color.on_primary;
                } else if (isSelected) {
                    cardColor = R.color.error_container;
                    strokeColor = R.color.error;
                    letterBg = R.color.error;
                    letterColor = R.color.on_primary;
                } else {
                    cardColor = R.color.surface;
                    strokeColor = R.color.outline_strong;
                    letterBg = R.color.surface_variant;
                    letterColor = R.color.on_surface;
                }
                int targetBg = ContextCompat.getColor(requireContext(), cardColor);
                int targetStroke = ContextCompat.getColor(requireContext(), strokeColor);
                if (shouldAnimate && (isCorrectOption || isSelected)) {
                    animateCardColor(item, startBg, targetBg, startStroke, targetStroke);
                } else {
                    item.cardOption.setCardBackgroundColor(targetBg);
                    item.cardOption.setStrokeColor(targetStroke);
                }
                item.cardOption.setStrokeWidth(getResources().getDimensionPixelSize(
                        isCorrectOption || isSelected ? R.dimen.stroke_selected : R.dimen.stroke_card));
                item.tvLetter.setBackgroundTintList(ColorStateList.valueOf(
                        ContextCompat.getColor(requireContext(), letterBg)));
                item.tvLetter.setTextColor(ContextCompat.getColor(requireContext(), letterColor));
                item.ivOptionCheck.setVisibility(isCorrectOption ? View.VISIBLE : View.INVISIBLE);
                item.cardOption.setClickable(false);
            } else {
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

    private void renderFill(FragmentQuizBinding binding, QuizViewModel viewModel, QuizViewModel.State state) {
        boolean answered = state.answered();
        if (renderedIndex != state.index()) {
            renderedIndex = state.index();
            binding.etQuizAnswer.setText(null);
        }
        binding.tilQuizAnswer.setError(null);
        binding.etQuizAnswer.setEnabled(!answered);
        binding.tilQuizAnswer.setEnabled(!answered);
        binding.btnQuizFillSubmit.setEnabled(!answered);
        if (answered) {
            binding.etQuizAnswer.setText(state.userAnswer());
            binding.btnQuizFillSubmit.setOnClickListener(null);
            binding.etQuizAnswer.setOnEditorActionListener(null);
            return;
        }
        binding.btnQuizFillSubmit.setOnClickListener(v -> submitFill(binding, viewModel));
        binding.etQuizAnswer.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitFill(binding, viewModel);
                return true;
            }
            return false;
        });
    }

    private void submitFill(FragmentQuizBinding binding, QuizViewModel viewModel) {
        String text = binding.etQuizAnswer.getText() == null ? "" : binding.etQuizAnswer.getText().toString();
        if (text.trim().isEmpty()) {
            binding.tilQuizAnswer.setError(getString(R.string.quiz_fill_empty));
            return;
        }
        binding.tilQuizAnswer.setError(null);
        viewModel.submitText(text);
    }

    private void renderOrder(FragmentQuizBinding binding, QuizViewModel viewModel, QuizViewModel.State state) {
        if (renderedIndex != state.index()) {
            renderedIndex = state.index();
            bank.clear();
            bank.addAll(state.tokens());
            placed.clear();
        }
        if (state.answered()) {
            List<String> answeredTokens = split(state.userAnswer());
            bank.clear();
            placed.clear();
            placed.addAll(answeredTokens);
        }
        drawOrder(binding, viewModel, state, state.answered());
    }

    private void drawOrder(FragmentQuizBinding binding, QuizViewModel viewModel, QuizViewModel.State state,
                           boolean answered) {
        binding.cgQuizBank.removeAllViews();
        binding.cgQuizAnswer.removeAllViews();

        for (int i = 0; i < placed.size(); i++) {
            final int index = i;
            View.OnClickListener onClick = answered ? null : v -> {
                if (index < placed.size()) {
                    bank.add(placed.remove(index));
                    drawOrder(binding, viewModel, state, false);
                }
            };
            binding.cgQuizAnswer.addView(tokenChip(placed.get(i), answered, onClick));
        }
        for (int i = 0; i < bank.size(); i++) {
            final int index = i;
            View.OnClickListener onClick = answered ? null : v -> {
                if (index < bank.size()) {
                    placed.add(bank.remove(index));
                    drawOrder(binding, viewModel, state, false);
                }
            };
            binding.cgQuizBank.addView(tokenChip(bank.get(i), answered, onClick));
        }
        binding.btnQuizOrderSubmit.setEnabled(
                QuizGenerator.canSubmitOrder(answered, placed.size(), bank.size()));
        binding.btnQuizOrderSubmit.setOnClickListener(answered ? null : v -> {
            if (!QuizGenerator.canSubmitOrder(false, placed.size(), bank.size())) {
                return;
            }
            List<String> tokens = new ArrayList<>(placed);
            placed.clear();
            viewModel.submitOrder(tokens);
        });
    }

    private Chip tokenChip(String text, boolean answered, View.OnClickListener onClick) {
        Chip chip = new Chip(requireContext());
        chip.setText(text);
        chip.setCheckable(false);
        chip.setClickable(!answered && onClick != null);
        chip.setEnsureMinTouchTargetSize(true);
        if (onClick != null && !answered) {
            chip.setOnClickListener(onClick);
        }
        return chip;
    }

    private static List<String> split(String sentence) {
        List<String> tokens = new ArrayList<>();
        if (sentence == null) {
            return tokens;
        }
        for (String token : sentence.trim().split("\\s+")) {
            if (!token.isEmpty()) {
                tokens.add(token);
            }
        }
        return tokens;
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
        dismissExitDialog();
        cancelOptionAnimators();
        super.onDestroyView();
    }

    private void confirmExit() {
        dismissExitDialog();
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.quiz_exit_title)
                .setMessage(R.string.quiz_exit_message)
                .setNegativeButton(R.string.exam_exit_stay, null)
                .setPositiveButton(R.string.exam_exit_leave, (d, w) -> {
                    if (isAdded()) {
                        NavHostFragment.findNavController(this).navigateUp();
                    }
                })
                .show();
        exitDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (exitDialog == d) {
                exitDialog = null;
            }
        });
    }

    private void dismissExitDialog() {
        if (exitDialog != null) {
            exitDialog.dismiss();
            exitDialog = null;
        }
    }
}
