package com.learninge.app.ui.auth;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.SQLException;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;
import androidx.transition.TransitionManager;

import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;
import com.google.android.material.transition.MaterialSharedAxis;
import com.learninge.app.R;
import com.learninge.app.core.ServiceLocator;
import com.learninge.app.core.SessionStore;
import com.learninge.app.databinding.FragmentSetupBinding;
import com.learninge.app.reminder.ReminderScheduler;
import com.learninge.app.ui.common.BaseFragment;
import com.learninge.app.ui.common.Motion;
import com.learninge.app.ui.main.MainActivity;

import java.util.Locale;

/**
 * Thiết lập lần đầu (3 bước): cấp độ → mục tiêu → nhắc học.
 */
public class SetupFragment extends BaseFragment {

    private static final int NO_STEP = -1;
    private static final int STEP_LEVEL = 0;
    private static final int STEP_GOAL = 1;
    private static final int STEP_REMINDER = 2;

    /** "Bỏ qua" dùng mặc định A1, 10 từ, nhắc học 20:00. */
    private static final String DEFAULT_LEVEL = "A1";
    private static final int DEFAULT_GOAL = 10;
    private static final int DEFAULT_REMINDER_HOUR = 20;
    private static final int DEFAULT_REMINDER_MINUTE = 0;
    private static final boolean DEFAULT_REMINDER_ENABLED = true;

    private int currentStep = STEP_LEVEL;
    private int lastShownStep = NO_STEP;
    private String selectedLevel = "A2";
    private int selectedGoal = 10;
    private int reminderHour = 20;
    private int reminderMinute = 0;
    private boolean renderingReminderSwitch;
    private boolean awaitingReminderPermission;

    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                awaitingReminderPermission = false;
                if (getView() == null) {
                    return;
                }
                FragmentSetupBinding binding = FragmentSetupBinding.bind(getView());
                // Từ chối quyền ⇒ tắt nhắc học (ngoại lệ của bước nhắc học), chấp nhận ⇒ giữ bật.
                renderingReminderSwitch = true;
                binding.switchReminder.setChecked(granted);
                renderingReminderSwitch = false;
                if (!granted) {
                    Snackbar.make(binding.getRoot(), R.string.me_reminder_permission_denied,
                            Snackbar.LENGTH_LONG).show();
                }
            });

    public SetupFragment() {
        super(R.layout.fragment_setup);
    }

    @Override
    protected boolean hasDarkHeader() {
        return currentStep != STEP_GOAL;
    }

    @Override
    protected boolean hasBrightHeader() {
        return currentStep == STEP_GOAL;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        FragmentSetupBinding binding = FragmentSetupBinding.bind(view);
        padStatusBar(binding.headerSetup);

        initLevelSelection(binding);
        initGoalSelection(binding);
        initReminderSelection(binding);

        lastShownStep = NO_STEP;
        showStep(binding, currentStep);

        binding.btnSetupSkip.setOnClickListener(v -> skipSetup(binding));

        binding.btnSetupNext.setOnClickListener(v -> {
            if (currentStep < STEP_REMINDER) {
                currentStep++;
                showStep(binding, currentStep);
            } else {
                finishSetup(binding);
            }
        });
    }

    private void initLevelSelection(FragmentSetupBinding binding) {
        binding.cardLevelA1.setOnClickListener(v -> selectLevel(binding, "A1"));
        binding.cardLevelA2.setOnClickListener(v -> selectLevel(binding, "A2"));
        binding.cardLevelB1.setOnClickListener(v -> selectLevel(binding, "B1"));
        selectLevel(binding, selectedLevel);
    }

    private void selectLevel(FragmentSetupBinding binding, String level) {
        selectedLevel = level;
        boolean isA1 = "A1".equals(level);
        boolean isA2 = "A2".equals(level);
        boolean isB1 = "B1".equals(level);

        binding.ivCheckA1.setVisibility(isA1 ? View.VISIBLE : View.GONE);
        binding.ivCheckA2.setVisibility(isA2 ? View.VISIBLE : View.GONE);
        binding.ivCheckB1.setVisibility(isB1 ? View.VISIBLE : View.GONE);

        int activeStroke = ContextCompat.getColor(requireContext(), R.color.feat_learn);
        int normalStroke = ContextCompat.getColor(requireContext(), R.color.outline);

        binding.cardLevelA1.setStrokeColor(isA1 ? activeStroke : normalStroke);
        binding.cardLevelA2.setStrokeColor(isA2 ? activeStroke : normalStroke);
        binding.cardLevelB1.setStrokeColor(isB1 ? activeStroke : normalStroke);
    }

    private void initGoalSelection(FragmentSetupBinding binding) {
        binding.cardGoal5.setOnClickListener(v -> selectGoal(binding, 5));
        binding.cardGoal10.setOnClickListener(v -> selectGoal(binding, 10));
        binding.cardGoal15.setOnClickListener(v -> selectGoal(binding, 15));
        binding.cardGoal20.setOnClickListener(v -> selectGoal(binding, 20));
        selectGoal(binding, selectedGoal);
    }

    private void selectGoal(FragmentSetupBinding binding, int goal) {
        selectedGoal = goal;
        int activeStroke = ContextCompat.getColor(requireContext(), R.color.primary);
        int normalStroke = ContextCompat.getColor(requireContext(), R.color.outline);
        int activeText = ContextCompat.getColor(requireContext(), R.color.primary);
        int normalText = ContextCompat.getColor(requireContext(), R.color.on_surface);

        binding.cardGoal5.setStrokeColor(goal == 5 ? activeStroke : normalStroke);
        binding.cardGoal10.setStrokeColor(goal == 10 ? activeStroke : normalStroke);
        binding.cardGoal15.setStrokeColor(goal == 15 ? activeStroke : normalStroke);
        binding.cardGoal20.setStrokeColor(goal == 20 ? activeStroke : normalStroke);

        binding.tvGoalCount5.setTextColor(goal == 5 ? activeText : normalText);
        binding.tvGoalCount10.setTextColor(goal == 10 ? activeText : normalText);
        binding.tvGoalCount15.setTextColor(goal == 15 ? activeText : normalText);
        binding.tvGoalCount20.setTextColor(goal == 20 ? activeText : normalText);
    }

    private void initReminderSelection(FragmentSetupBinding binding) {
        binding.btnChangeTime.setOnClickListener(v -> showTimePicker(binding));
        binding.cardReminderTime.setOnClickListener(v -> showTimePicker(binding));
        binding.switchReminder.setOnCheckedChangeListener((button, checked) -> {
            if (renderingReminderSwitch) {
                return;
            }
            if (checked && !hasNotificationPermission(requireContext())) {
                renderingReminderSwitch = true;
                binding.switchReminder.setChecked(false);
                renderingReminderSwitch = false;
                awaitingReminderPermission = true;
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        });
    }

    private static boolean hasNotificationPermission(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void showStep(FragmentSetupBinding binding, int step) {
        // Bước 2 có nền vàng nên chữ và icon thanh trạng thái phải màu tối.
        int headerText = ContextCompat.getColor(requireContext(), step == STEP_GOAL ? R.color.on_sun : R.color.on_hero);
        binding.tvStepIndicator.setTextColor(headerText);
        binding.btnSetupSkip.setTextColor(headerText);
        if (isResumed()) {
            applyStatusBarIcons();
        }
        if (lastShownStep != NO_STEP && lastShownStep != step && Motion.isEnabled(requireContext())) {
            TransitionManager.beginDelayedTransition((ViewGroup) binding.getRoot(),
                    new MaterialSharedAxis(MaterialSharedAxis.X, step > lastShownStep));
        }
        lastShownStep = step;
        binding.stepLevel.setVisibility(step == STEP_LEVEL ? View.VISIBLE : View.GONE);
        binding.stepGoal.setVisibility(step == STEP_GOAL ? View.VISIBLE : View.GONE);
        binding.stepReminder.setVisibility(step == STEP_REMINDER ? View.VISIBLE : View.GONE);

        if (step == STEP_LEVEL) {
            binding.headerSetup.setBackgroundResource(R.drawable.bg_hero_learn);
            binding.ivSetupArt.setImageResource(R.drawable.ill_onboarding_level);
            binding.tvStepIndicator.setText(R.string.setup_step_1);
            binding.btnSetupNext.setText(R.string.setup_next);
            binding.dot1.setBackgroundResource(R.drawable.bg_dot_active);
            binding.dot2.setBackgroundResource(R.drawable.bg_dot_inactive);
            binding.dot3.setBackgroundResource(R.drawable.bg_dot_inactive);
        } else if (step == STEP_GOAL) {
            binding.headerSetup.setBackgroundResource(R.drawable.bg_hero_streak);
            binding.ivSetupArt.setImageResource(R.drawable.ill_onboarding_goal);
            binding.tvStepIndicator.setText(R.string.setup_step_2);
            binding.btnSetupNext.setText(R.string.setup_next);
            binding.dot1.setBackgroundResource(R.drawable.bg_dot_active);
            binding.dot2.setBackgroundResource(R.drawable.bg_dot_active);
            binding.dot3.setBackgroundResource(R.drawable.bg_dot_inactive);
        } else {
            binding.headerSetup.setBackgroundResource(R.drawable.bg_hero_quiz);
            binding.ivSetupArt.setImageResource(R.drawable.ill_onboarding_reminder);
            binding.tvStepIndicator.setText(R.string.setup_step_3);
            binding.btnSetupNext.setText(R.string.setup_start);
            binding.dot1.setBackgroundResource(R.drawable.bg_dot_active);
            binding.dot2.setBackgroundResource(R.drawable.bg_dot_active);
            binding.dot3.setBackgroundResource(R.drawable.bg_dot_active);
        }
        if (step == STEP_REMINDER) {
            requestReminderPermissionIfNeeded(binding);
        }
    }

    /**
     * B1: switch nhắc học mặc định bật nên phải xin quyền ngay khi vào bước 3, không chỉ khi bấm bật lại.
     */
    private void requestReminderPermissionIfNeeded(FragmentSetupBinding binding) {
        if (awaitingReminderPermission
                || !binding.switchReminder.isChecked()
                || hasNotificationPermission(requireContext())) {
            return;
        }
        awaitingReminderPermission = true;
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
    }

    private void showTimePicker(FragmentSetupBinding binding) {
        MaterialTimePicker picker = new MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_24H)
                .setHour(reminderHour)
                .setMinute(reminderMinute)
                .setTitleText(R.string.setup_reminder_time)
                .build();
        picker.addOnPositiveButtonClickListener(v -> {
            reminderHour = picker.getHour();
            reminderMinute = picker.getMinute();
            binding.tvReminderTime.setText(String.format(Locale.getDefault(), "%02d:%02d", reminderHour, reminderMinute));
        });
        picker.show(getChildFragmentManager(), "time_picker");
    }

    private void finishSetup(FragmentSetupBinding binding) {
        // Thiếu quyền thông báo thì không lưu nhắc học = bật (ngoại lệ của bước nhắc học).
        boolean reminderEnabled = binding.switchReminder.isChecked()
                && hasNotificationPermission(requireContext());
        saveSetup(binding, selectedLevel, selectedGoal, reminderEnabled, reminderHour, reminderMinute);
    }

    /**
     * "Bỏ qua" lưu mặc định A1 / 10 từ / 20:00, không lấy state UI đang chọn.
     */
    private void skipSetup(FragmentSetupBinding binding) {
        boolean reminderEnabled = DEFAULT_REMINDER_ENABLED && hasNotificationPermission(requireContext());
        saveSetup(binding, DEFAULT_LEVEL, DEFAULT_GOAL, reminderEnabled,
                DEFAULT_REMINDER_HOUR, DEFAULT_REMINDER_MINUTE);
    }

    private void saveSetup(FragmentSetupBinding binding, String level, int dailyGoal,
                           boolean reminderEnabled, int hour, int minute) {
        binding.btnSetupNext.setEnabled(false);
        binding.btnSetupSkip.setEnabled(false);
        int totalReminderMinutes = hour * 60 + minute;
        String reminderTimeStr = String.format(Locale.getDefault(), "%02d:%02d", hour, minute);

        // 1. SharedPreferences
        SharedPreferences prefs = requireContext().getSharedPreferences("setup", Context.MODE_PRIVATE);
        prefs.edit()
                .putString("level", level)
                .putInt("daily_goal", dailyGoal)
                .putBoolean("reminder", reminderEnabled)
                .putString("reminder_time", reminderTimeStr)
                .apply();

        ReminderScheduler.reschedule(requireContext());

        // 2. Cập nhật SQLite DB user_settings. Lấy activity/services trước khi vào luồng nền để không
        // phụ thuộc vào việc fragment còn gắn hay chưa.
        FragmentActivity activity = requireActivity();
        ServiceLocator appServices = services();
        appServices.executors().dbWrite().execute(() -> {
            boolean saved = true;
            try {
                long userId = appServices.sessionStore().userId();
                if (userId != SessionStore.NO_USER) {
                    appServices.accountRepository().updatePreferences(userId, level, dailyGoal,
                            reminderEnabled, totalReminderMinutes, appServices.clock().millis());
                }
            } catch (SQLException failed) {
                saved = false;
            }
            boolean ok = saved;
            activity.runOnUiThread(() -> {
                if (!ok) {
                    if (isAdded() && getView() != null) {
                        binding.btnSetupNext.setEnabled(true);
                        binding.btnSetupSkip.setEnabled(true);
                        Snackbar.make(binding.getRoot(), R.string.error_generic, Snackbar.LENGTH_LONG).show();
                    }
                    return;
                }
                if (activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                activity.startActivity(new Intent(activity, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
                activity.finish();
            });
        });
    }
}
