package com.learninge.app.ui.learn;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.learninge.app.NavMainDirections;
import com.learninge.app.R;
import com.learninge.app.data.model.DeckSummary;
import com.learninge.app.databinding.FragmentLearnBinding;
import com.learninge.app.domain.rules.TopicStars;
import com.learninge.app.ui.common.BaseFragment;
import com.learninge.app.ui.common.ErrorMessages;
import com.learninge.app.ui.common.TopicArt;

import java.util.Map;

/**
 * Học: lưới chủ đề, chế độ bản đồ pixel-art và lọc cấp độ.
 */
public class LearnFragment extends BaseFragment {
    private static final Map<Integer, String> LEVEL_OF_CHIP = Map.of(R.id.chip_a1, "A1", R.id.chip_a2, "A2",
            R.id.chip_b1, "B1");

    public LearnFragment() {
        super(R.layout.fragment_learn);
    }

    @Override
    protected boolean hasDarkHeader() {
        return true;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentLearnBinding binding = FragmentLearnBinding.bind(view);
        padStatusBar(binding.headerLearn);
        styleViewToggle(binding.btnViewGrid);
        styleViewToggle(binding.btnViewMap);

        TopicAdapter adapter = new TopicAdapter(item -> openWordList(item.deck().id()));
        binding.rvTopics.setAdapter(adapter);

        LearnViewModel viewModel = new ViewModelProvider(this).get(LearnViewModel.class);
        viewModel.state().observe(getViewLifecycleOwner(), state -> render(binding, adapter, viewModel, state));
        binding.tgLearn.addOnButtonCheckedListener((group, id, isChecked) -> {
            if (isChecked) {
                viewModel.showDecks(id == R.id.btn_tab_decks);
            }
        });
        binding.tgLearnView.addOnButtonCheckedListener((group, id, isChecked) -> {
            if (isChecked) {
                boolean isMap = id == R.id.btn_view_map;
                if (!isMap) {
                    binding.topicMapView.resetAutoScroll();
                }
                viewModel.setMapMode(isMap);
            }
        });
        viewModel.isDecksShown().observe(getViewLifecycleOwner(), isDecks -> showTab(binding, viewModel, isDecks));
        viewModel.load();
    }

    private void showTab(FragmentLearnBinding binding, LearnViewModel viewModel, boolean isDecks) {
        binding.tgLearn.check(isDecks ? R.id.btn_tab_decks : R.id.btn_tab_topics);
        binding.fcvDecks.setVisibility(isDecks ? View.VISIBLE : View.GONE);
        binding.flTopics.setVisibility(isDecks ? View.GONE : View.VISIBLE);
        binding.llTopicsToolbar.setVisibility(isDecks ? View.GONE : View.VISIBLE);
        LearnViewModel.State state = viewModel.state().getValue();
        boolean hideHeroArt = !isDecks && state != null && state.isMapMode();
        binding.ivLearnHero.setVisibility(hideHeroArt ? View.GONE : View.VISIBLE);
    }

    private void render(FragmentLearnBinding binding, TopicAdapter adapter, LearnViewModel viewModel,
                        LearnViewModel.State state) {
        boolean isDecks = Boolean.TRUE.equals(viewModel.isDecksShown().getValue());
        boolean isMap = state.isMapMode();

        int targetToggleId = isMap ? R.id.btn_view_map : R.id.btn_view_grid;
        if (binding.tgLearnView.getCheckedButtonId() != targetToggleId) {
            binding.tgLearnView.check(targetToggleId);
        }
        binding.ivLearnHero.setVisibility(!isDecks && isMap ? View.GONE : View.VISIBLE);
        binding.hsLevels.setVisibility(isMap ? View.GONE : View.VISIBLE);
        binding.tvMapSubtitle.setVisibility(isMap ? View.VISIBLE : View.GONE);

        // Đặt chip theo trạng thái trước khi gắn sự kiện, để không tự kích hoạt lọc lại.
        binding.cgLevel.setOnCheckedStateChangeListener(null);
        binding.cgLevel.check(chipOf(state.level()));
        binding.cgLevel.setOnCheckedStateChangeListener((group, ids) ->
                viewModel.chooseLevel(ids.isEmpty() ? null : LEVEL_OF_CHIP.get(ids.get(0))));

        if (isMap) {
            renderMap(binding, viewModel, state);
        } else {
            renderGrid(binding, adapter, viewModel, state);
        }
    }

    private void renderGrid(FragmentLearnBinding binding, TopicAdapter adapter, LearnViewModel viewModel,
                            LearnViewModel.State state) {
        binding.topicMapView.setVisibility(View.GONE);
        binding.cardMapCurrent.setVisibility(View.GONE);
        boolean isEmpty = !state.topics().isOk() || state.topics().value.isEmpty();
        binding.rvTopics.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        binding.esLearn.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        if (state.topics().isOk()) {
            binding.esLearn.setTitle(R.string.learn_empty_title);
            binding.esLearn.setMessage(R.string.learn_empty_message);
            adapter.submitList(state.topics().value);
        } else {
            binding.esLearn.setTitle(ErrorMessages.of(requireContext(), state.topics().error));
            binding.esLearn.setAction(R.string.common_retry, v -> viewModel.load());
        }
    }

    private void renderMap(FragmentLearnBinding binding, LearnViewModel viewModel, LearnViewModel.State state) {
        binding.rvTopics.setVisibility(View.GONE);
        boolean isEmpty = !state.allTopics().isOk() || state.allTopics().value.isEmpty();
        binding.topicMapView.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        binding.esLearn.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        if (state.allTopics().isOk() && !state.allTopics().value.isEmpty()) {
            binding.topicMapView.render(state.allTopics().value, state.userLevel(), state.activeTopic(),
                    item -> onMapTopicClick(binding, state.userLevel(), item));
            renderDockedActiveCard(binding, state.activeTopic());
        } else if (!state.allTopics().isOk()) {
            binding.cardMapCurrent.setVisibility(View.GONE);
            binding.esLearn.setTitle(ErrorMessages.of(requireContext(), state.allTopics().error));
            binding.esLearn.setAction(R.string.common_retry, v -> viewModel.load());
        } else {
            binding.cardMapCurrent.setVisibility(View.GONE);
            binding.esLearn.setTitle(R.string.learn_empty_title);
            binding.esLearn.setMessage(R.string.learn_empty_message);
        }
    }

    private void renderDockedActiveCard(FragmentLearnBinding binding, @Nullable DeckSummary active) {
        if (active == null) {
            binding.cardMapCurrent.setVisibility(View.GONE);
            return;
        }
        binding.cardMapCurrent.setVisibility(View.VISIBLE);
        int tile = ContextCompat.getColor(requireContext(), TopicArt.tile(active.deck()));
        binding.ivMapCurrentIcon.setImageResource(TopicArt.icon(active.deck()));
        binding.ivMapCurrentIcon.setBackgroundTintList(ColorStateList.valueOf(tile));
        binding.tvMapCurrentName.setText(active.deck().name());
        int learned = active.mastered() + active.learning();
        int stars = TopicStars.stars(learned, active.total());
        binding.tvMapCurrentMeta.setText(getString(R.string.learn_map_dock_meta,
                learned, active.total(), stars));
        View.OnClickListener openActive = v -> openWordList(active.deck().id());
        binding.cardMapCurrent.setOnClickListener(openActive);
        binding.btnMapContinue.setOnClickListener(openActive);
    }

    private void onMapTopicClick(FragmentLearnBinding binding, @Nullable String userLevel, DeckSummary item) {
        if (TopicStars.isUnlocked(item.deck().level(), userLevel)) {
            openWordList(item.deck().id());
            return;
        }
        Snackbar snackbar = Snackbar.make(binding.getRoot(),
                getString(R.string.learn_map_locked_snackbar, item.deck().level()),
                Snackbar.LENGTH_LONG);
        if (binding.cardMapCurrent.getVisibility() == View.VISIBLE) {
            snackbar.setAnchorView(binding.cardMapCurrent);
        }
        snackbar.show();
    }

    private void openWordList(long deckId) {
        NavHostFragment.findNavController(this).navigate(NavMainDirections.actionGlobalWordList(deckId));
    }

    private void styleViewToggle(MaterialButton button) {
        int[][] states = new int[][]{{android.R.attr.state_checked}, {}};
        int checkedBg = ContextCompat.getColor(requireContext(), R.color.feat_learn_container);
        int uncheckedBg = ContextCompat.getColor(requireContext(), R.color.surface);
        button.setBackgroundTintList(new ColorStateList(states, new int[]{checkedBg, uncheckedBg}));

        int checkedIcon = ContextCompat.getColor(requireContext(), R.color.feat_learn);
        int uncheckedIcon = ContextCompat.getColor(requireContext(), R.color.on_surface_variant);
        button.setIconTint(new ColorStateList(states, new int[]{checkedIcon, uncheckedIcon}));
    }

    private static int chipOf(String level) {
        return LEVEL_OF_CHIP.entrySet().stream()
                .filter(entry -> entry.getValue().equals(level))
                .map(Map.Entry::getKey)
                .findFirst().orElse(R.id.chip_all);
    }
}
