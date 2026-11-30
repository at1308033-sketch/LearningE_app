package com.learninge.app.ui.me;

import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.learninge.app.NavMainDirections;
import com.learninge.app.R;
import com.learninge.app.databinding.FragmentMeBinding;
import com.learninge.app.ui.common.BaseFragment;

/**
 * SCR-22 Tôi. Hồ sơ và cài đặt làm ở T-024; hiện có lối vào các màn tiến độ.
 */
public class MeFragment extends BaseFragment {

    public MeFragment() {
        super(R.layout.fragment_me);
    }

    @Override
    protected boolean hasDarkHeader() {
        return true;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentMeBinding binding = FragmentMeBinding.bind(view);
        padStatusBar(binding.headerMe);

        boolean signedIn = services().sessionStore().isSignedIn();
        binding.cardMeGuest.setVisibility(signedIn ? View.GONE : View.VISIBLE);
        binding.rowChangePassword.setVisibility(signedIn ? View.VISIBLE : View.GONE);
        binding.rowSessions.setVisibility(signedIn ? View.VISIBLE : View.GONE);

        binding.btnMeLogin.setOnClickListener(v -> {
            startActivity(com.learninge.app.ui.auth.AuthActivity.newTask(requireContext(), null));
        });

        binding.rowProgress.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(NavMainDirections.actionGlobalProgress()));
        binding.rowSync.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(NavMainDirections.actionGlobalSync()));
        binding.rowSessions.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(NavMainDirections.actionGlobalSessions()));
        binding.rowLeaderboard.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(NavMainDirections.actionGlobalLeaderboard()));
        binding.rowChangePassword.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(NavMainDirections.actionGlobalChangePassword()));
        binding.rowAbout.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(NavMainDirections.actionGlobalAbout()));
    }
}
