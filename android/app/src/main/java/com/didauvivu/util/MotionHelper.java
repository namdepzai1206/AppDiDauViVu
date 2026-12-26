package com.didauvivu.util;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.EditText;

/**
 * Shared native motion helpers following Apple cubic-bezier(0.2, 0, 0, 1) easing
 * and honoring system reduced-motion settings.
 */
public final class MotionHelper {

    private static final PathInterpolator APPLE_EASE = new PathInterpolator(0.2f, 0f, 0f, 1f);

    private MotionHelper() {
    }

    public static boolean isMotionEnabled() {
        return ValueAnimator.areAnimatorsEnabled();
    }

    public static void staggerEnter(View... views) {
        if (views == null || views.length == 0) return;
        if (!isMotionEnabled()) {
            for (View v : views) {
                if (v != null) {
                    v.setAlpha(1f);
                    v.setTranslationY(0f);
                }
            }
            return;
        }
        for (int i = 0; i < views.length; i++) {
            View v = views[i];
            if (v == null) continue;
            float offsetPx = 22f * v.getResources().getDisplayMetrics().density;
            v.setAlpha(0f);
            v.setTranslationY(offsetPx);
            v.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(360)
                    .setStartDelay(50L + i * 65L)
                    .setInterpolator(APPLE_EASE)
                    .start();
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    public static void attachPressScale(View view) {
        if (view == null || !isMotionEnabled()) return;
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(120).setInterpolator(APPLE_EASE).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().scaleX(1f).scaleY(1f).setDuration(160).setInterpolator(APPLE_EASE).start();
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    public static void attachFocusScale(EditText editText) {
        if (editText == null || !isMotionEnabled()) return;
        editText.setOnFocusChangeListener((v, hasFocus) -> v.animate()
                .scaleX(hasFocus ? 1.015f : 1f)
                .scaleY(hasFocus ? 1.015f : 1f)
                .setDuration(150)
                .setInterpolator(APPLE_EASE)
                .start());
    }

    public static void shake(View view) {
        if (view == null || !isMotionEnabled()) return;
        float d = view.getResources().getDisplayMetrics().density;
        ObjectAnimator animator = ObjectAnimator.ofFloat(
                view,
                View.TRANSLATION_X,
                0f, -12f * d, 12f * d, -9f * d, 9f * d, -4f * d, 4f * d, 0f
        );
        animator.setDuration(360);
        animator.setInterpolator(APPLE_EASE);
        animator.start();
    }

    public static ObjectAnimator startGentleFloat(View view) {
        if (view == null || !isMotionEnabled()) return null;
        float d = view.getResources().getDisplayMetrics().density;
        ObjectAnimator animator = ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, -4f * d, 4f * d);
        animator.setDuration(2800);
        animator.setRepeatMode(ValueAnimator.REVERSE);
        animator.setRepeatCount(ValueAnimator.INFINITE);
        animator.setInterpolator(new AccelerateDecelerateInterpolator());
        animator.start();
        return animator;
    }
}
