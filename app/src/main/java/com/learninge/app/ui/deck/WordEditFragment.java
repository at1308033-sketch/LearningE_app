package com.learninge.app.ui.deck;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavBackStackEntry;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;
import com.learninge.app.R;
import com.learninge.app.core.ErrorCode;
import com.learninge.app.core.Result;
import com.learninge.app.databinding.FragmentWordEditBinding;
import com.learninge.app.domain.rules.DeckRules.Field;
import com.learninge.app.domain.rules.WordInput;
import com.learninge.app.ui.common.BaseFragment;
import com.learninge.app.ui.common.ErrorMessages;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Thêm/sửa từ trong bộ của người dùng.
 */
public class WordEditFragment extends BaseFragment {
    private static final String STATE_PHONETIC_EDITED = "state_phonetic_edited";
    private static final String STATE_LAST_AUTO_PHONETIC = "state_last_auto_phonetic";

    private boolean isPhoneticManuallyEdited;
    private boolean isApplyingSuggestedPhonetic;
    private boolean isPopulatingForm;
    private boolean isSaving;
    private boolean hasLeft;
    private String lastAutoFilledPhonetic = "";
    @Nullable
    private FragmentWordEditBinding binding;
    @Nullable
    private WordEditViewModel viewModel;

    public WordEditFragment() {
        super(R.layout.fragment_word_edit);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        if (savedInstanceState != null) {
            isPhoneticManuallyEdited = savedInstanceState.getBoolean(STATE_PHONETIC_EDITED, false);
            lastAutoFilledPhonetic = savedInstanceState.getString(STATE_LAST_AUTO_PHONETIC, "");
        }
        FragmentWordEditBinding localBinding = FragmentWordEditBinding.bind(view);
        binding = localBinding;
        padStatusBar(localBinding.headerWordEdit);
        WordEditFragmentArgs args = WordEditFragmentArgs.fromBundle(requireArguments());
        localBinding.toolbarWordEdit.setTitle(args.getWordId() == WordEditViewModel.NEW_WORD ? R.string.word_add_title
                : R.string.word_edit_title);
        localBinding.toolbarWordEdit.setNavigationOnClickListener(
                v -> NavHostFragment.findNavController(this).navigateUp());
        WordEditViewModel localViewModel = new ViewModelProvider(this).get(WordEditViewModel.class);
        viewModel = localViewModel;
        localViewModel.form().observe(getViewLifecycleOwner(),
                form -> fill(localBinding, form, savedInstanceState == null));
        localViewModel.saved().observe(getViewLifecycleOwner(), result -> onSaved(localBinding, result));
        localViewModel.suggestedPhonetic().observe(getViewLifecycleOwner(),
                phonetic -> applySuggestedPhonetic(localBinding, phonetic));
        isSaving = false;
        hasLeft = false;
        localBinding.btnSaveWord.setOnClickListener(v -> {
            if (isSaving || hasLeft) {
                return;
            }
            isSaving = true;
            localBinding.btnSaveWord.setEnabled(false);
            localViewModel.save(args.getDeckId(), args.getWordId(),
                    new WordInput(textOf(localBinding.tilTerm), textOf(localBinding.tilReading),
                            textOf(localBinding.tilMeaning), textOf(localBinding.tilExample),
                            textOf(localBinding.tilTranslation)));
        });
        localViewModel.load(args.getDeckId(), args.getWordId());
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        if (binding == null || viewModel == null) {
            return;
        }
        binding.etTerm.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (!isPopulatingForm && viewModel != null) {
                    viewModel.onTermChanged(s == null ? "" : s.toString());
                }
            }
        });
        binding.etReading.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (isApplyingSuggestedPhonetic || isPopulatingForm) {
                    return;
                }
                String current = s == null ? "" : s.toString().trim();
                if (current.isEmpty()) {
                    isPhoneticManuallyEdited = false;
                    lastAutoFilledPhonetic = "";
                } else {
                    isPhoneticManuallyEdited = !current.equals(lastAutoFilledPhonetic);
                }
            }
        });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_PHONETIC_EDITED, isPhoneticManuallyEdited);
        outState.putString(STATE_LAST_AUTO_PHONETIC, lastAutoFilledPhonetic);
    }

    @Override
    public void onDestroyView() {
        binding = null;
        super.onDestroyView();
    }

    private void fill(FragmentWordEditBinding binding, WordEditViewModel.Form form, boolean isFirstTime) {
        binding.toolbarWordEdit.setSubtitle(getString(R.string.word_edit_subtitle, form.deck().deck().name(),
                form.deck().deck().languageCode().toUpperCase(Locale.ROOT)));
        // Nhãn cách đọc theo ngôn ngữ của bộ: IPA / kana-romaji / Pinyin / Romaja.
        String readingLabel = form.language() == null ? null : form.language().readingLabel();
        binding.tilReading.setHint(readingLabel == null || readingLabel.isBlank()
                ? getString(R.string.word_reading) : readingLabel);
        if (isFirstTime && form.word() != null) {
            isPopulatingForm = true;
            try {
                binding.etTerm.setText(form.word().term());
                binding.etReading.setText(form.word().reading());
                binding.etMeaning.setText(form.word().meaning());
                binding.etExample.setText(form.word().example());
                binding.etTranslation.setText(form.word().exampleTranslation());
                String existingReading = form.word().reading();
                isPhoneticManuallyEdited = existingReading != null && !existingReading.trim().isEmpty();
            } finally {
                isPopulatingForm = false;
            }
        }
    }

    private void applySuggestedPhonetic(FragmentWordEditBinding binding, @Nullable String suggested) {
        String current = textOf(binding.tilReading).trim();
        boolean canFill = current.isEmpty()
                || (!isPhoneticManuallyEdited && current.equals(lastAutoFilledPhonetic));
        if (!canFill) {
            return;
        }
        String next = suggested == null ? "" : suggested.trim();
        if (current.equals(next)) {
            lastAutoFilledPhonetic = next;
            return;
        }
        isApplyingSuggestedPhonetic = true;
        try {
            binding.etReading.setText(next);
            lastAutoFilledPhonetic = next;
        } finally {
            isApplyingSuggestedPhonetic = false;
        }
    }

    private void onSaved(FragmentWordEditBinding binding, Result<Void> result) {
        if (result == null) {
            return;
        }
        isSaving = false;
        if (result.isOk()) {
            if (hasLeft) {
                return;
            }
            NavController navController = NavHostFragment.findNavController(this);
            if (navController.getCurrentDestination() != null
                    && navController.getCurrentDestination().getId() == R.id.word_edit_fragment) {
                hasLeft = true;
                NavBackStackEntry previousEntry = navController.getPreviousBackStackEntry();
                if (previousEntry != null) {
                    long deckId = WordEditFragmentArgs.fromBundle(requireArguments()).getDeckId();
                    previousEntry.getSavedStateHandle().set("word_saved_deck_id", deckId);
                }
                navController.navigateUp();
            }
            return;
        }
        binding.btnSaveWord.setEnabled(true);
        List<String> wrong = result.error == ErrorCode.VALIDATION && result.detail != null
                ? Arrays.asList(result.detail.split(",")) : List.of();
        showError(binding.tilTerm, wrong, Field.TERM, R.string.word_error_term);
        showError(binding.tilReading, wrong, Field.READING, R.string.word_error_reading);
        showError(binding.tilMeaning, wrong, Field.MEANING, R.string.word_error_meaning);
        showError(binding.tilExample, wrong, Field.EXAMPLE, R.string.word_error_example);
        showError(binding.tilTranslation, wrong, Field.EXAMPLE_TRANSLATION, R.string.word_error_example);
        if (result.error == ErrorCode.DUPLICATE) {
            binding.tilTerm.setError(getString(R.string.word_error_duplicate));
        } else if (result.error != ErrorCode.VALIDATION) {
            Snackbar.make(binding.getRoot(), ErrorMessages.of(requireContext(), result.error), Snackbar.LENGTH_LONG)
                    .show();
        }
    }

    private void showError(TextInputLayout field, List<String> wrong, Field name, @StringRes int message) {
        field.setError(wrong.contains(name.name()) ? getString(message) : null);
    }

    private static String textOf(TextInputLayout field) {
        return field.getEditText() == null ? "" : field.getEditText().getText().toString();
    }
}
