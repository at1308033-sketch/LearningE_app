package com.learninge.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.learninge.app.R;
import com.learninge.app.core.ErrorCode;
import com.learninge.app.core.ServiceLocator;
import com.learninge.app.databinding.FragmentLoginBinding;
import com.learninge.app.domain.AuthService;
import com.learninge.app.domain.rules.AccountRules.Field;
import com.learninge.app.ui.common.FeedbackBannerView;
import com.learninge.app.ui.main.MainActivity;

/**
 * Đăng nhập.
 */
public class LoginFragment extends AuthFormFragment {

    public LoginFragment() {
        super(R.layout.fragment_login);
    }

    @Override
    protected boolean hasDarkHeader() {
        return true;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentLoginBinding binding = FragmentLoginBinding.bind(view);
        padStatusBar(binding.headerLogin);
        AuthFormViewModel viewModel = new ViewModelProvider(this).get(AuthFormViewModel.class);
        viewModel.state().observe(getViewLifecycleOwner(), state -> render(binding, state));
        services().networkMonitor().online().observe(getViewLifecycleOwner(), viewModel::onNetworkChanged);
        viewModel.switchWarning().observe(getViewLifecycleOwner(), loss -> confirmSwitch(viewModel, loss));
        viewModel.lastEmail().observe(getViewLifecycleOwner(), email -> {
            if (email != null && text(binding.tilEmail).isEmpty()) {
                binding.etEmail.setText(email);
            }
        });
        if (savedInstanceState == null) {
            viewModel.loadLastEmail();
        }
        binding.btnLogin.setOnClickListener(v -> submit(binding, viewModel));
        binding.etPassword.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_DONE && binding.btnLogin.isEnabled()) {
                submit(binding, viewModel);
            }
            return false;
        });
        setUpGoogleButton(binding.btnGoogle, binding.llGoogleDivider, viewModel);
        binding.btnToRegister.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(LoginFragmentDirections.actionLoginToRegister()));
        binding.btnForgotPassword.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(LoginFragmentDirections.actionLoginToForgotPassword()));
        binding.btnGuestMode.setOnClickListener(v -> {
            binding.btnGuestMode.setEnabled(false);
            FragmentActivity activity = requireActivity();
            ServiceLocator appServices = services();
            appServices.executors().dbWrite().execute(() -> {
                appServices.authService().enterGuestMode();
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) {
                        return;
                    }
                    activity.startActivity(new Intent(activity, MainActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                    activity.finish();
                });
            });
        });
        binding.btnAbout.setOnClickListener(v -> new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.about_title)
                .setMessage(R.string.about_data_source_detail)
                .setPositiveButton(android.R.string.ok, null)
                .show());
    }

    private void submit(FragmentLoginBinding binding, AuthFormViewModel viewModel) {
        viewModel.login(text(binding.tilEmail), text(binding.tilPassword));
    }

    private void confirmSwitch(AuthFormViewModel viewModel, AuthService.SwitchLoss loss) {
        if (loss == null) {
            return;
        }
        int count = loss.pendingCount();
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(loss.isGuest() ? R.string.login_switch_guest_title : R.string.login_switch_title)
                .setMessage(getResources().getQuantityString(
                        loss.isGuest() ? R.plurals.login_switch_guest_message : R.plurals.login_switch_message,
                        count, count))
                .setNegativeButton(R.string.login_switch_stay, (dialog, which) -> viewModel.cancelSwitch())
                .setPositiveButton(loss.isGuest()
                                ? R.string.login_switch_guest_continue : R.string.login_switch_continue,
                        (dialog, which) -> viewModel.continueSwitch())
                .setCancelable(false)
                .show();
    }

    private void render(FragmentLoginBinding binding, AuthFormState state) {
        renderForm(state, binding.btnLogin, R.string.login_submit, binding.bannerLogin);
        showEndReason(binding, state);
        showFieldError(binding.tilEmail, state.fieldErrors().contains(Field.EMAIL), R.string.register_error_email);
        showFieldError(binding.tilPassword, state.fieldErrors().contains(Field.PASSWORD),
                R.string.login_error_password_empty);
        setFieldsEnabled(!state.isLoading(), binding.tilEmail, binding.tilPassword);
        binding.btnGoogle.setEnabled(!state.isLoading());
        if (state.error() == ErrorCode.INVALID_CREDENTIALS) {
            // Không nói rõ sai email hay mật khẩu.
            binding.tilPassword.requestFocus();
        }
    }

    // Chỉ hiện lý do khi người dùng chưa gửi form lần nào.
    private void showEndReason(FragmentLoginBinding binding, AuthFormState state) {
        ErrorCode reason = ((AuthActivity) requireActivity()).endReason();
        if (state != AuthFormState.IDLE || reason == null) {
            return;
        }
        binding.bannerLogin.show(FeedbackBannerView.Kind.INFO, getString(reason == ErrorCode.ACCOUNT_DELETED
                ? R.string.error_account_deleted : R.string.login_session_expired));
    }
}
