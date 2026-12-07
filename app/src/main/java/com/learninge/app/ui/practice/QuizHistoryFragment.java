package com.learninge.app.ui.practice;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.ListAdapter;

import com.learninge.app.NavMainDirections;
import com.learninge.app.R;
import com.learninge.app.data.model.QuizAttemptSummary;
import com.learninge.app.databinding.FragmentQuizHistoryBinding;
import com.learninge.app.databinding.ItemQuizHistoryBinding;
import com.learninge.app.ui.common.BaseFragment;
import com.learninge.app.ui.common.BindingHolder;
import com.learninge.app.ui.common.ErrorMessages;
import com.learninge.app.ui.common.SimpleDiff;
import com.learninge.app.ui.common.TimeText;

/**
 * Lịch sử quiz (mở từ màn Luyện tập).
 */
public class QuizHistoryFragment extends BaseFragment {

    public QuizHistoryFragment() {
        super(R.layout.fragment_quiz_history);
    }

    @Override
    protected boolean hasDarkHeader() {
        return true;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentQuizHistoryBinding binding = FragmentQuizHistoryBinding.bind(view);
        padStatusBar(binding.headerQuizHistory);
        NavController nav = NavHostFragment.findNavController(this);
        binding.toolbarQuizHistory.setNavigationOnClickListener(v -> nav.navigateUp());

        HistoryAdapter adapter = new HistoryAdapter(item -> nav.navigate(
                NavMainDirections.actionGlobalQuizResult()
                        .setAttemptId(item.id())
                        .setDeckId(item.deckId())
                        .setDeckName(item.deckName())
                        .setCorrect(item.correctCount())
                        .setTotal(item.totalCount())));
        binding.rvQuizHistory.setAdapter(adapter);

        QuizHistoryViewModel viewModel = new ViewModelProvider(this).get(QuizHistoryViewModel.class);
        viewModel.attempts().observe(getViewLifecycleOwner(), result -> {
            if (!result.isOk()) {
                binding.rvQuizHistory.setVisibility(View.GONE);
                binding.esQuizHistory.setVisibility(View.VISIBLE);
                binding.esQuizHistory.setTitle(ErrorMessages.of(requireContext(), result.error));
                binding.esQuizHistory.setAction(R.string.common_retry, v -> viewModel.load());
                return;
            }
            if (result.value.isEmpty()) {
                binding.rvQuizHistory.setVisibility(View.GONE);
                binding.esQuizHistory.setVisibility(View.VISIBLE);
                binding.esQuizHistory.setTitle(R.string.quiz_history_empty);
                binding.esQuizHistory.setMessage(R.string.quiz_history_empty_message);
                return;
            }
            binding.esQuizHistory.setVisibility(View.GONE);
            binding.rvQuizHistory.setVisibility(View.VISIBLE);
            int avg = (int) Math.round(result.value.stream()
                    .mapToInt(QuizAttemptSummary::score)
                    .average()
                    .orElse(0));
            binding.toolbarQuizHistory.setSubtitle(
                    getString(R.string.quiz_history_subtitle, result.value.size(), avg));
            adapter.submitList(result.value);
        });
        viewModel.load();
    }

    private static final class HistoryAdapter
            extends ListAdapter<QuizAttemptSummary, BindingHolder<ItemQuizHistoryBinding>> {
        private final java.util.function.Consumer<QuizAttemptSummary> onClick;

        HistoryAdapter(java.util.function.Consumer<QuizAttemptSummary> onClick) {
            super(new SimpleDiff<>(QuizAttemptSummary::id));
            this.onClick = onClick;
        }

        @NonNull
        @Override
        public BindingHolder<ItemQuizHistoryBinding> onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new BindingHolder<>(ItemQuizHistoryBinding.inflate(
                    LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull BindingHolder<ItemQuizHistoryBinding> holder, int position) {
            QuizAttemptSummary item = getItem(position);
            ItemQuizHistoryBinding b = holder.binding;
            android.content.Context ctx = b.getRoot().getContext();

            int score = item.score();
            int fgRes = score >= 80 ? R.color.success : (score >= 50 ? R.color.feat_streak : R.color.error);
            int bgRes = score >= 80 ? R.color.success_container
                    : (score >= 50 ? R.color.feat_streak_container : R.color.error_container);
            b.tvQuizHistScore.setText(ctx.getString(R.string.quiz_history_score, score));
            b.tvQuizHistScore.setContentDescription(ctx.getString(R.string.quiz_history_score_desc, score));
            b.tvQuizHistScore.setTextColor(ContextCompat.getColor(ctx, fgRes));
            b.tvQuizHistScore.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, bgRes)));

            b.tvQuizHistDeck.setText(item.deckName());
            b.tvQuizHistSource.setText(R.string.quiz_source_deck);
            b.tvQuizHistMeta.setText(ctx.getString(R.string.quiz_history_row_meta,
                    TimeText.clock(ctx, item.createdAt()), item.correctCount(), item.totalCount()));
            b.getRoot().setOnClickListener(v -> onClick.accept(item));
        }
    }
}
