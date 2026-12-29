package com.learninge.app.ui.home;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.snackbar.Snackbar;
import com.learninge.app.NavMainDirections;
import com.learninge.app.R;
import com.learninge.app.core.Result;
import com.learninge.app.data.model.DeckSummary;
import com.learninge.app.data.model.TodaySummary;
import com.learninge.app.databinding.FragmentHomeBinding;
import com.learninge.app.domain.StudyService;
import com.learninge.app.ui.common.BaseFragment;
import com.learninge.app.ui.common.ErrorMessages;
import com.learninge.app.ui.common.Motion;
import com.learninge.app.ui.common.TopicArt;
import com.learninge.app.ui.study.StudySource;

/**
 * Trang chủ: một hành động chính là "Bắt đầu học".
 */
public class HomeFragment extends BaseFragment {
    private static final int NOON = 12;
    private static final int EVENING = 18;
    private static final long GOAL_ANIM_MILLIS = 400;

    private boolean hasAnimatedGoal;

    public HomeFragment() {
        super(R.layout.fragment_home);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        hasAnimatedGoal = false;
        FragmentHomeBinding binding = FragmentHomeBinding.bind(view);
        padStatusBar(binding.llHome);
        HomeViewModel viewModel = new ViewModelProvider(this).get(HomeViewModel.class);
        viewModel.today().observe(getViewLifecycleOwner(), result -> render(binding, viewModel, result));
        if (!services().sessionStore().isSignedIn()) {
            binding.tvHomeRank.setText(R.string.home_leaderboard_guest);
        }
        viewModel.weekRank().observe(getViewLifecycleOwner(), rank -> {
            if (!services().sessionStore().isSignedIn()) {
                binding.tvHomeRank.setText(R.string.home_leaderboard_guest);
                return;
            }
            binding.tvHomeRank.setText(rank.rank() == 0
                    ? getString(R.string.home_week_xp, rank.xp()) : getString(R.string.home_rank, rank.rank(), rank.xp()));
        });
        binding.cardHomeExam.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(NavMainDirections.actionGlobalExamHub()));
        binding.cardLeaderboard.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(NavMainDirections.actionGlobalLeaderboard()));
        // Dữ liệu vừa kéo về thì hiện ngay; trạng thái đầu tiên luôn là "không chạy" nên cũng là lần tải đầu.
        viewModel.syncStatus().observe(getViewLifecycleOwner(), status -> {
            if (!status.isRunning()) {
                viewModel.load();
            }
        });
    }

    private void render(FragmentHomeBinding binding, HomeViewModel viewModel, Result<TodaySummary> result) {
        if (!result.isOk()) {
            Snackbar.make(binding.getRoot(), ErrorMessages.of(requireContext(), result.error), Snackbar.LENGTH_LONG)
                    .setAction(R.string.common_retry, v -> viewModel.load()).show();
            return;
        }
        TodaySummary today = result.value;
        int hour = viewModel.hour();
        binding.tvGreeting.setText(hour < NOON ? R.string.home_morning
                : hour < EVENING ? R.string.home_afternoon : R.string.home_evening);
        binding.tvName.setText(today.displayName());
        binding.ivStreak.setImageResource(today.streak() > 0 ? R.drawable.px_flame_badge
                : R.drawable.px_flame_badge_off);
        binding.tvStreak.setText(getResources().getQuantityString(R.plurals.days, today.streak(), today.streak()));
        renderSession(binding, today);
        renderLastDeck(binding, today.lastDeck());
    }

    private void renderSession(FragmentHomeBinding binding, TodaySummary today) {
        boolean hasCards = today.cards() > 0;
        binding.tvCards.setText(String.valueOf(today.cards()));
        binding.tvMinutes.setText(hasCards ? getString(R.string.home_minutes, today.estimatedMinutes())
                : getString(R.string.home_nothing_due));
        binding.tvDue.setText(getString(R.string.home_due, today.due()));
        binding.tvDue.setVisibility(today.due() > 0 ? View.VISIBLE : View.GONE);
        binding.tvNewWords.setText(getString(R.string.home_new_words, today.newWords()));
        binding.tvNewWords.setVisibility(today.newWords() > 0 ? View.VISIBLE : View.GONE);
        binding.tvGoal.setText(getString(R.string.home_goal, today.learnedToday(), today.dailyGoal()));
        int goalProgress = Math.min(today.learnedToday(), today.dailyGoal());
        binding.piGoal.setMax(today.dailyGoal());
        if (!hasAnimatedGoal) {
            hasAnimatedGoal = true;
            Motion.animateProgress(binding.piGoal, goalProgress, GOAL_ANIM_MILLIS);
        } else {
            binding.piGoal.setProgress(goalProgress);
        }
        binding.tvGoalNote.setText(today.hasMetGoal() ? R.string.home_goal_met : R.string.home_goal_not_met);
        binding.btnStart.setOnClickListener(v -> start(today));
        // Bấm riêng từng chip: chỉ ôn, hoặc chỉ học từ mới.
        binding.tvDue.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(NavMainDirections.actionGlobalFlashcard(StudySource.REVIEW)));
        binding.tvDue.setContentDescription(getString(R.string.home_due_only, today.due()));
        binding.tvNewWords.setOnClickListener(v -> learnNewOnly(today));
        binding.tvNewWords.setContentDescription(getString(R.string.home_new_only, today.newWords()));
    }

    // Một phiên đúng như thẻ hero báo: thẻ đến hạn rồi từ mới của bộ đang học.
    private void start(TodaySummary today) {
        long deckId = hasNewWordsToContinue(today) ? today.lastDeck().deck().id() : StudyService.NO_DECK;
        if (today.due() == 0 && deckId == StudyService.NO_DECK) {
            openLearnTab();
            return;
        }
        NavHostFragment.findNavController(this)
                .navigate(NavMainDirections.actionGlobalFlashcard(StudySource.TODAY).setDeckId(deckId));
    }

    private void learnNewOnly(TodaySummary today) {
        if (!hasNewWordsToContinue(today)) {
            openLearnTab();
            return;
        }
        NavHostFragment.findNavController(this).navigate(NavMainDirections
                .actionGlobalFlashcard(StudySource.TODAY_NEW).setDeckId(today.lastDeck().deck().id()));
    }

    // Chưa học bộ nào thì chưa biết học bộ nào: để người học chọn ở tab Học. Bộ đang học hết từ mới thì phiên
    // lấy tiếp các chủ đề sau nó, nên chỉ cần Trang chủ còn báo từ mới.
    private static boolean hasNewWordsToContinue(TodaySummary today) {
        return today.newWords() > 0 && today.lastDeck() != null;
    }

    private void renderLastDeck(FragmentHomeBinding binding, DeckSummary deck) {
        binding.cardFirstTopic.setVisibility(deck == null ? View.VISIBLE : View.GONE);
        binding.cardLastDeck.setVisibility(deck == null ? View.GONE : View.VISIBLE);
        binding.tvContinueLabel.setText(deck == null ? R.string.home_first_label : R.string.home_continue_label);
        binding.cardFirstTopic.setOnClickListener(v -> openLearnTab());
        if (deck == null) {
            return;
        }
        binding.ivLastDeck.setImageResource(TopicArt.icon(deck.deck()));
        binding.ivLastDeck.setBackgroundTintList(ColorStateList.valueOf(
                ContextCompat.getColor(requireContext(), TopicArt.tile(deck.deck()))));
        binding.tvLastDeck.setText(deck.deck().name());
        int learned = deck.mastered() + deck.learning();
        binding.tvLastDeckCount.setText(getString(R.string.home_deck_count, learned, deck.total()));
        binding.piLastDeck.setMax(Math.max(1, deck.total()));
        binding.piLastDeck.setProgress(learned);
        binding.cardLastDeck.setOnClickListener(v -> openDeck(deck));
    }

    private void openDeck(DeckSummary deck) {
        NavHostFragment.findNavController(this).navigate(NavMainDirections.actionGlobalWordList(deck.deck().id()));
    }

    private void openLearnTab() {
        BottomNavigationView tabs = requireActivity().findViewById(R.id.bottom_nav);
        NavigationUI.onNavDestinationSelected(tabs.getMenu().findItem(R.id.learn_graph),
                NavHostFragment.findNavController(this));
    }
}
