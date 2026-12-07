package com.learninge.app.ui.deck;

import android.content.ActivityNotFoundException;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.learninge.app.BuildConfig;
import com.learninge.app.NavMainDirections;
import com.learninge.app.R;
import com.learninge.app.core.Result;
import com.learninge.app.data.model.DeckSummary;
import com.learninge.app.databinding.FragmentMyDecksBinding;
import com.learninge.app.domain.DeckService;
import com.learninge.app.domain.StudyService;
import com.learninge.app.ui.common.ErrorMessages;

import java.util.List;

/**
 * Bộ của tôi, nằm trong tab Học.
 */
public class MyDecksFragment extends Fragment {
    // Một số trình quản lý tệp gắn CSV là text/plain hoặc application/vnd.ms-excel.
    // Tệp .csv/.tsv/.txt của Quizlet, Anki, Excel; vài máy gắn kiểu chung application/octet-stream.
    private static final String[] CSV_TYPES = {"text/*", "application/csv", "application/vnd.ms-excel",
            "application/octet-stream"};

    private final ActivityResultLauncher<String[]> picker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), this::openImport);

    public MyDecksFragment() {
        super(R.layout.fragment_my_decks);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentMyDecksBinding binding = FragmentMyDecksBinding.bind(view);
        NavController nav = NavHostFragment.findNavController(this);
        DeckAdapter adapter = new DeckAdapter(deck ->
                nav.navigate(NavMainDirections.actionGlobalDeckDetail(deck.deck().id())));
        binding.rvDecks.setAdapter(adapter);
        // Người dùng thường không có sẵn tệp đúng dạng: nút nhập chỉ dành cho dev (BuildConfig.DEV_TOOLS).
        binding.btnImportDeck.setVisibility(BuildConfig.DEV_TOOLS ? View.VISIBLE : View.GONE);
        binding.btnImportDeck.setOnClickListener(v -> {
            try {
                picker.launch(CSV_TYPES);
            } catch (ActivityNotFoundException noFileApp) {
                Snackbar.make(view, R.string.error_no_file_app, Snackbar.LENGTH_LONG).show();
            }
        });
        binding.btnMyDecksHint.setOnClickListener(v ->
                nav.navigate(NavMainDirections.actionGlobalDeckEdit().setDeckId(StudyService.NO_DECK)));
        binding.btnCreateDeck.setOnClickListener(v ->
                nav.navigate(NavMainDirections.actionGlobalDeckEdit().setDeckId(StudyService.NO_DECK)));
        MyDecksViewModel viewModel = new ViewModelProvider(this).get(MyDecksViewModel.class);
        viewModel.decks().observe(getViewLifecycleOwner(),
                result -> render(binding, adapter, nav, viewModel, result));
        viewModel.load();
    }

    private void openImport(Uri file) {
        if (file != null) {
            NavHostFragment.findNavController(this)
                    .navigate(NavMainDirections.actionGlobalImport(file.toString()));
        }
    }

    private void render(FragmentMyDecksBinding binding, DeckAdapter adapter, NavController nav,
                        MyDecksViewModel viewModel, Result<List<DeckSummary>> result) {
        binding.piMyDecks.setVisibility(View.GONE);
        if (!result.isOk()) {
            binding.cardMyDecksHint.setVisibility(View.GONE);
            binding.rvDecks.setVisibility(View.GONE);
            binding.esMyDecks.setVisibility(View.VISIBLE);
            binding.esMyDecks.setTitle(ErrorMessages.of(requireContext(), result.error));
            binding.esMyDecks.setMessage(R.string.my_decks_error_message);
            binding.esMyDecks.setAction(R.string.common_retry, v -> retry(binding, viewModel));
            Snackbar.make(binding.getRoot(), ErrorMessages.of(requireContext(), result.error), Snackbar.LENGTH_LONG)
                    .show();
            return;
        }
        adapter.submitList(result.value);
        // Danh sách luôn có "Yêu thích", "Sổ tay của tôi" (mặc định) và bộ có sẵn, nên "chưa có bộ" nghĩa là chưa tự tạo bộ riêng nào.
        boolean hasOwned = result.value != null && result.value.stream().anyMatch(item ->
                item.deck().id() != DeckService.FAVORITES && !item.deck().isBuiltin() && !item.deck().isDefault());
        binding.cardMyDecksHint.setVisibility(hasOwned ? View.GONE : View.VISIBLE);
        boolean isEmpty = result.value == null || result.value.isEmpty();
        binding.rvDecks.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        binding.esMyDecks.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        if (isEmpty) {
            binding.esMyDecks.setTitle(R.string.misc_my_decks_empty_title);
            binding.esMyDecks.setMessage(R.string.my_decks_empty_message);
            binding.esMyDecks.setAction(R.string.misc_my_decks_empty_action, v -> nav.navigate(
                    NavMainDirections.actionGlobalDeckEdit().setDeckId(StudyService.NO_DECK)));
        }
    }

    private void retry(FragmentMyDecksBinding binding, MyDecksViewModel viewModel) {
        binding.esMyDecks.setVisibility(View.GONE);
        binding.piMyDecks.setVisibility(View.VISIBLE);
        viewModel.load();
    }
}
