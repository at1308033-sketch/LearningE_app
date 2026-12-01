package com.learninge.app.ui.common;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

import com.google.android.material.progressindicator.CircularProgressIndicator;

/**
 * Tôn trọng "Xóa hiệu ứng" của hệ thống (UI-UX-SPECIFICATION §Motion).
 */
public final class Motion {
    private static final int APPEAR_MILLIS = 250;
    private static final float APPEAR_SLIDE_DP = 8f;
    private static final int SCORE_MAX = 100;

    private Motion() {
    }

    public static boolean isEnabled(Context context) {
        return Settings.Global.getFloat(context.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1) > 0;
    }

    public static void onEnd(Animator animator, Runnable action) {
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(@NonNull Animator animation) {
                action.run();
            }
        });
    }

    public static void appear(View view) {
        view.animate().cancel();
        if (isEnabled(view.getContext())) {
            float slidePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, APPEAR_SLIDE_DP,
                    view.getResources().getDisplayMetrics());
            view.setAlpha(0f);
            view.setTranslationY(slidePx);
            view.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(APPEAR_MILLIS)
                    .setInterpolator(new FastOutSlowInInterpolator())
                    .start();
        } else {
            view.setAlpha(1f);
            view.setTranslationY(0f);
        }
    }

    public static void animateProgress(ProgressBar bar, int target, long durationMs) {
        if (isEnabled(bar.getContext())) {
            ObjectAnimator animator = ObjectAnimator.ofInt(bar, "progress", 0, target);
            animator.setDuration(durationMs);
            animator.setInterpolator(new FastOutSlowInInterpolator());
            cancelOnDetach(bar, animator);
            animator.start();
        } else {
            bar.setProgress(target);
        }
    }

    public static void animateScoreRing(CircularProgressIndicator ring, TextView label, int score, long durationMs) {
        ring.setMax(SCORE_MAX);
        if (isEnabled(ring.getContext())) {
            ValueAnimator animator = ValueAnimator.ofInt(0, score);
            animator.setDuration(durationMs);
            animator.setInterpolator(new FastOutSlowInInterpolator());
            animator.addUpdateListener(anim -> {
                int val = (int) anim.getAnimatedValue();
                ring.setProgress(val);
                label.setText(String.valueOf(val));
            });
            cancelOnDetach(ring, animator);
            animator.start();
        } else {
            ring.setProgress(score);
            label.setText(String.valueOf(score));
        }
    }

    private static void cancelOnDetach(View target, Animator animator) {
        View.OnAttachStateChangeListener attachListener = new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(@NonNull View v) {
            }

            @Override
            public void onViewDetachedFromWindow(@NonNull View v) {
                animator.cancel();
            }
        };
        target.addOnAttachStateChangeListener(attachListener);
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(@NonNull Animator animation) {
                target.removeOnAttachStateChangeListener(attachListener);
            }

            @Override
            public void onAnimationCancel(@NonNull Animator animation) {
                target.removeOnAttachStateChangeListener(attachListener);
            }
        });
    }
}
