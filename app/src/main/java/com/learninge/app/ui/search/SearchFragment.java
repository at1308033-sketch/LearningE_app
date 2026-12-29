package com.learninge.app.ui.search;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavBackStackEntry;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.learninge.app.NavMainDirections;
import com.learninge.app.R;
import com.learninge.app.data.model.WordItem;
import com.learninge.app.databinding.FragmentSearchBinding;
import com.learninge.app.ui.common.BaseFragment;
import com.learninge.app.ui.learn.WordAdapter;

import java.util.Collections;
import java.util.List;

/**
 * Tra từ: tìm kiếm và lọc theo Kết quả / Yêu thích / Sổ tay.
 */
public class SearchFragment extends BaseFragment {
    private boolean isOpeningNotebook;

    public SearchFragment() {
        super(R.layout.fragment_search);
    }

    @Override
    protected boolean hasDarkHeader() {
        return true;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentSearchBinding binding = FragmentSearchBinding.bind(view);
        NavController navController = NavHostFragment.findNavController(this);
        padStatusBar(binding.headerSearch);

        SearchViewModel viewModel = new ViewModelProvider(this).get(SearchViewModel.class);

        NavBackStackEntry currentEntry = navController.getCurrentBackStackEntry();
        if (currentEntry != null) {
            currentEntry.getSavedStateHandle()
                    .<Long>getLiveData("word_saved_deck_id")
                    .observe(getViewLifecycleOwner(), savedDeckId -> {
                        if (savedDeckId == null || savedDeckId <= 0) {
                            return;
                        }
                        currentEntry.getSavedStateHandle().remove("word_saved_deck_id");
                        navController.navigate(NavMainDirections.actionGlobalDeckDetail(savedDeckId));
                    });
        }

        WordAdapter adapter = new WordAdapter(
                item -> navController.navigate(
                        NavMainDirections.actionGlobalWordDetail(item.word().id())),
                viewModel::toggleFavorite);
        binding.rvSearch.setAdapter(adapter);

        binding.cgSearchFilter.setOnCheckedStateChangeListener((group, checkedIds) ->
                viewModel.setFilter(filterOf(checkedIds.isEmpty() ? View.NO_ID : checkedIds.get(0))));

        isOpeningNotebook = false;
        binding.btnAddToNotebook.setOnClickListener(v -> {
            if (isOpeningNotebook) {
                return;
            }
            isOpeningNotebook = true;
            binding.btnAddToNotebook.setEnabled(false);
            viewModel.openAddToNotebook(deckId -> {
                isOpeningNotebook = false;
                if (!isAdded() || getView() == null) {
                    return;
                }
                binding.btnAddToNotebook.setEnabled(true);
                if (deckId <= 0) {
                    return;
                }
                if (navController.getCurrentDestination() != null
                        && navController.getCurrentDestination().getId() == R.id.search_fragment) {
                    navController.navigate(NavMainDirections.actionGlobalWordEdit(deckId));
                }
            });
        });

        viewModel.results().observe(getViewLifecycleOwner(), results -> render(binding, adapter, viewModel));

        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.onQueryChanged(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private static SearchFilter filterOf(int chipId) {
        if (chipId == R.id.chip_search_favorites) {
            return SearchFilter.FAVORITES;
        }
        if (chipId == R.id.chip_search_notebook) {
            return SearchFilter.NOTEBOOK;
        }
        return SearchFilter.RESULTS;
    }

    private void render(FragmentSearchBinding binding, WordAdapter adapter, SearchViewModel viewModel) {
        List<WordItem> results = viewModel.results().getValue();
        SearchFilter filter = viewModel.filter().getValue();
        if (results == null) {
            results = Collections.emptyList();
        }
        if (filter == null) {
            filter = SearchFilter.RESULTS;
        }
        boolean empty = results.isEmpty();
        String query = binding.etSearch.getText() == null ? "" : binding.etSearch.getText().toString().trim();

        binding.layoutSearchEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            boolean hasQuery = !query.isEmpty();

            binding.ivSearchEmpty.setVisibility(hasQuery ? View.VISIBLE : View.GONE);

            boolean showAddToNotebook = hasQuery && filter == SearchFilter.RESULTS;
            binding.btnAddToNotebook.setVisibility(showAddToNotebook ? View.VISIBLE : View.GONE);

            if (hasQuery) {
                switch (filter) {
                    case FAVORITES:
                        binding.esSearch.setTitle(R.string.search_no_favorites_match);
                        break;
                    case NOTEBOOK:
                        binding.esSearch.setTitle(R.string.search_no_notebook_match);
                        break;
                    default:
                        binding.esSearch.setTitle(R.string.search_no_results);
                        break;
                }
                binding.esSearch.setMessage(R.string.search_hint);
            } else {
                switch (filter) {
                    case FAVORITES:
                        binding.esSearch.setTitle(R.string.search_empty_favorites_title);
                        binding.esSearch.setMessage(R.string.search_empty_favorites_message);
                        break;
                    case NOTEBOOK:
                        binding.esSearch.setTitle(R.string.search_empty_notebook_title);
                        binding.esSearch.setMessage(R.string.search_empty_notebook_message);
                        break;
                    default:
                        binding.esSearch.setTitle(R.string.search_empty_title);
                        binding.esSearch.setMessage(R.string.search_hint);
                        break;
                }
            }
        } else {
            binding.ivSearchEmpty.setVisibility(View.GONE);
            binding.btnAddToNotebook.setVisibility(View.GONE);
        }
        adapter.submitList(results);

        boolean showCount = !query.isEmpty() || filter != SearchFilter.RESULTS;
        if (!showCount) {
            binding.tvSearchResultCount.setText(null);
        } else if (empty && query.isEmpty()) {
            binding.tvSearchResultCount.setText(null);
        } else {
            binding.tvSearchResultCount.setText(empty
                    ? getString(R.string.search_result_count_none)
                    : getString(R.string.search_result_count, results.size()));
        }
    }
}