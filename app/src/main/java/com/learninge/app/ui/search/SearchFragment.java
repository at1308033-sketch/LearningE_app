package com.learninge.app.ui.search;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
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
 * SCR-18 Tra từ: tìm kiếm và lọc theo Kết quả / Yêu thích / Sổ tay (US-018).
 */
public class SearchFragment extends BaseFragment {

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
        padStatusBar(binding.headerSearch);

        SearchViewModel viewModel = new ViewModelProvider(this).get(SearchViewModel.class);

        WordAdapter adapter = new WordAdapter(
                item -> NavHostFragment.findNavController(this)
                        .navigate(NavMainDirections.actionGlobalWordDetail(item.word().id())),
                viewModel::toggleFavorite);
        binding.rvSearch.setAdapter(adapter);

        binding.cgSearchFilter.setOnCheckedStateChangeListener((group, checkedIds) ->
                viewModel.setFilter(filterOf(checkedIds.isEmpty() ? View.NO_ID : checkedIds.get(0))));

        viewModel.results().observe(getViewLifecycleOwner(), results -> render(binding, adapter, viewModel));

        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.onQueryChanged(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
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

        binding.esSearch.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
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
                    binding.esSearch.setTitle(query.isEmpty()
                            ? R.string.search_empty_title : R.string.search_no_results);
                    binding.esSearch.setMessage(R.string.search_hint);
                    break;
            }
        }
        adapter.submitList(results);

        if (query.isEmpty()) {
            binding.tvSearchResultCount.setText(null);
        } else {
            binding.tvSearchResultCount.setText(empty
                    ? getString(R.string.search_result_count_none)
                    : getString(R.string.search_result_count, results.size()));
        }
    }
}
