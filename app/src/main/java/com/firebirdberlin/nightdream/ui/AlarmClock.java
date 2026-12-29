/*
 * NightDream
 * Copyright (C) 2025 Stefan Fruhner
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.firebirdberlin.nightdream.ui;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.Log;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.firebirdberlin.nightdream.R;
import com.firebirdberlin.nightdream.SetAlarmClockActivity;
import com.firebirdberlin.nightdream.Utility;
import com.firebirdberlin.nightdream.events.AppEventBus;
import com.firebirdberlin.nightdream.events.OnAlarmDeleted;
import com.firebirdberlin.nightdream.events.OnAlarmSet;
import com.firebirdberlin.nightdream.models.SimpleTime;
import com.firebirdberlin.nightdream.repositories.VibrationHandler;
import com.firebirdberlin.nightdream.services.AlarmHandlerService;
import com.firebirdberlin.nightdream.services.SqliteIntentService;

import java.util.function.Consumer;


public class AlarmClock extends RelativeLayout {
    private static final String TAG = AlarmClock.class.getSimpleName();
    private static final float ALARM_TEXT_SIZE_DEFAULT_SP = 32f;
    private static final float ALARM_TEXT_SIZE_LARGE_SP = 64f;
    private static final long ENLARGE_DURATION_MS = 5000L;
    private static final long TEXT_SIZE_ANIM_DURATION_MS = 250L;

    private final TextView alarmTimeTextView;
    private float currentTextSizeSp = ALARM_TEXT_SIZE_DEFAULT_SP;
    private ValueAnimator textSizeAnimator;
    private final Handler textSizeHandler = new Handler(Looper.getMainLooper());
    private final Runnable shrinkAlarmLabelRunnable =
            () -> animateAlarmTextSize(getAlarmTextSizeDefaultSp());
    protected AlarmClockView alarmClockView;
    private int customSecondaryColor = Color.parseColor("#C2C2C2");
    private boolean hasUserInteraction = false;
    private SimpleTime currentlyActiveAlarm = null;
    private final OnTouchListener onTouchListener;

    public AlarmClock(Context context) {
        super(context);
        alarmTimeTextView = new TextView(context);
        onTouchListener = createTouchListener();
        init(null);
    }

    @SuppressLint("ClickableViewAccessibility")
    public AlarmClock(Context context, AttributeSet attrs) {
        super(context, attrs);
        alarmTimeTextView = new TextView(context);
        onTouchListener = createTouchListener();
        init(attrs);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void init(AttributeSet attrs) {
        setClipChildren(false);
        setHapticFeedbackEnabled(true);
        initColorFilters();

        Context context = getContext();
        alarmClockView = new AlarmClockView(context, attrs);
        LayoutParams layoutAlarmClockView = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);

        alarmTimeTextView.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        alarmTimeTextView.setMarqueeRepeatLimit(-1);
        alarmTimeTextView.setHorizontallyScrolling(true);
        alarmTimeTextView.setSingleLine();

        currentTextSizeSp = getAlarmTextSizeDefaultSp();
        alarmTimeTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, currentTextSizeSp);
        alarmTimeTextView.setShadowLayer(8f, 2f, 2f, Color.BLACK);
        alarmTimeTextView.setPadding(32, 16, 32, 16);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(Color.parseColor("#99000000")); // Semi-transparent dark backing
        badgeBg.setCornerRadius(24f);
        alarmTimeTextView.setBackground(badgeBg);
        alarmTimeTextView.setHapticFeedbackEnabled(true);
        alarmTimeTextView.setOnTouchListener(onTouchListener);
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        lp.addRule(RelativeLayout.CENTER_HORIZONTAL);
        lp.bottomMargin = Utility.dpToPx(getContext(), 8);

        addView(alarmClockView, layoutAlarmClockView);
        addView(alarmTimeTextView, lp);

        alarmClockView.setOnAlarmChangedListener(alarmString -> {
            Log.i(TAG, "onAlarmChanged() alarmString: " + alarmString);
            alarmTimeTextView.setText(alarmString);
            alarmTimeTextView.setVisibility((alarmString.isEmpty() || alarmClockView.isUserChangesAlarmTime()) ? GONE : VISIBLE);
            alarmTimeTextView.setSelected(true);
            updateLabel();
            alarmTimeTextView.invalidate();
        });
    }

    private float getAlarmTextSizeDefaultSp() {
        Context context = getContext();
        return Utility.hasLargeScreen(context) ? ALARM_TEXT_SIZE_LARGE_SP : ALARM_TEXT_SIZE_DEFAULT_SP;
    }
    private final Consumer<Object> eventListener = event -> {
        if (event instanceof OnAlarmSet || event instanceof OnAlarmDeleted) {
            post(() -> {
                if (event instanceof OnAlarmSet) {
                    SimpleTime entry = ((OnAlarmSet) event).entry;
                    updateTime(entry);
                } else {
                    updateTime(null);
                }
            });
        }
    };

    public void updateTime(@Nullable SimpleTime time) {
        currentlyActiveAlarm = time;
        if (alarmClockView != null) {
            alarmClockView.updateTime(currentlyActiveAlarm);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        AppEventBus.addListener(eventListener);
        alarmTimeTextView.post(() -> SqliteIntentService.broadcastAlarm(getContext()));
        alarmTimeTextView.setSelected(true);
        textSizeHandler.postDelayed(shrinkAlarmLabelRunnable, ENLARGE_DURATION_MS);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        AppEventBus.removeListener(eventListener);
        textSizeHandler.removeCallbacks(shrinkAlarmLabelRunnable);
        if (textSizeAnimator != null) {
            textSizeAnimator.cancel();
        }
    }

    public void setLocked(boolean on) {
        alarmClockView.setLocked(on);
    }

    public void setCustomColor(int primary, int secondary) {
        customSecondaryColor = secondary;
        initColorFilters();
        alarmClockView.setCustomColor(primary);
        ColorStateList colorStateList = new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_pressed},
                        new int[]{} // default
                },
                new int[]{primary, secondary}
        );

        alarmTimeTextView.setTextColor(colorStateList);
        invalidate();
    }

    private void initColorFilters() {
        ColorFilter customColorFilterImage = new PorterDuffColorFilter(
                customSecondaryColor, PorterDuff.Mode.SRC_ATOP);

        if (alarmTimeTextView != null) {
            Drawable icon = ContextCompat.getDrawable(getContext(), R.drawable.ic_alarm_clock);
            if (icon != null) {
                Drawable mutatedIcon = icon.mutate();
                mutatedIcon.setColorFilter(customColorFilterImage);
                alarmTimeTextView.setCompoundDrawablesRelativeWithIntrinsicBounds(
                        mutatedIcon, null, null, null);
            }
            alarmTimeTextView.setCompoundDrawablePadding(Utility.dpToPx(getContext(), 20.f));
        }
    }

    public boolean isInteractive() {
        return hasUserInteraction || alarmClockView.isInteractive();
    }

    @Override
    public void setClickable(boolean clickable) {
        super.setClickable(clickable);
        alarmTimeTextView.setClickable(clickable);
        alarmClockView.setClickable(clickable);
    }

    public void activateAlarmUI() {
        updateLabel();
        alarmClockView.activateAlarmUI();
    }

    public boolean getUseAlarmStopSlider() {
        return alarmClockView != null && alarmClockView.getUseAlarmStopSlider();
    }

    public void setUseAlarmStopSlider(boolean enabled) {
        alarmClockView.setUseAlarmStopSlider(enabled);
        updateLabel();
    }

    private void updateLabel() {
        LayoutParams lp = (LayoutParams) alarmTimeTextView.getLayoutParams();
        if (lp == null) {
            return;
        }
        lp.addRule(RelativeLayout.CENTER_HORIZONTAL);
        lp.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);

        if (AlarmHandlerService.alarmIsRunning()) {
            if (getUseAlarmStopSlider()) {
                lp.bottomMargin = Utility.dpToPx(getContext(), 60);
                textSizeHandler.removeCallbacks(shrinkAlarmLabelRunnable);
                if (textSizeAnimator != null) {
                    textSizeAnimator.cancel();
                }
                alarmTimeTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, ALARM_TEXT_SIZE_DEFAULT_SP);
            }
            alarmTimeTextView.setVisibility(VISIBLE);
        } else {
            String alarmString = alarmClockView.getAlarmTimeFormatted();
            if (alarmString.isEmpty() || alarmClockView.isUserChangesAlarmTime()) {
                alarmTimeTextView.setVisibility(GONE);
            } else {
                alarmTimeTextView.setVisibility(VISIBLE);
                lp.bottomMargin = Utility.dpToPx(getContext(), 8);
            }
        }
        alarmTimeTextView.setLayoutParams(lp);
        alarmTimeTextView.setSelected(true);
        alarmTimeTextView.requestLayout();
        alarmTimeTextView.invalidate();
    }

    public void snooze() {
        alarmClockView.snooze();
    }

    public void cancelAlarm() {
        alarmClockView.cancelAlarm();
    }

    public void setPaddingHorizontal(int paddingHorizontal) {
        alarmClockView.setPaddingHorizontal(paddingHorizontal);
    }

    public boolean isTimerMode() {
        return alarmClockView != null && alarmClockView.isTimerMode();
    }

    public boolean hasVisibleContent() {
        return alarmClockView != null && alarmClockView.hasVisibleContent();
    }

    public AlarmClockView getAlarmClockView() {
        return alarmClockView;
    }

    private OnTouchListener createTouchListener() {
        return new OnTouchListener() {
            final Handler handler = new Handler(Looper.getMainLooper());
            boolean isLongPressed = false;
            final Runnable longPress = () -> {
                Log.d(TAG, "longPress triggered");
                isLongPressed = true;
                alarmTimeTextView.performHapticFeedback(
                        HapticFeedbackConstants.LONG_PRESS,
                        HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
                );
                VibrationHandler vibrationHandler = new VibrationHandler(getContext());
                vibrationHandler.startOneShotVibration(150);
            };
            float startRawX = 0;
            float startRawY = 0;
            float max_move_seen = 0;
            boolean hasMovedBeyondSlop = false;
            long timestampDown = 0;
            final float threshold = 0.50f;

            @Override
            public boolean onTouch(View view, MotionEvent motionEvent) {
                if (AlarmHandlerService.alarmIsRunning() || !isClickable()) {
                    return false;
                }
                int action = motionEvent.getAction();
                float x = motionEvent.getX();
                float rawX = motionEvent.getRawX();
                float rawY = motionEvent.getRawY();
                long now = System.currentTimeMillis();

                switch (action) {
                    case MotionEvent.ACTION_DOWN:
                        Log.d(TAG, "DOWN:" + x);
                        hasUserInteraction = true;
                        timestampDown = now;
                        startRawX = rawX;
                        startRawY = rawY;
                        max_move_seen = 0;
                        hasMovedBeyondSlop = false;
                        isLongPressed = false;
                        handler.postDelayed(longPress, 500);

                        break;
                    case MotionEvent.ACTION_MOVE:
                        Log.d(TAG, "MOVE:" + x);
                        float deltaX = rawX - startRawX;
                        float deltaY = rawY - startRawY;
                        float totalDistance = (float) Math.hypot(deltaX, deltaY);
                        int touchSlop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
                        if (!isLongPressed && totalDistance > touchSlop) {
                            hasMovedBeyondSlop = true;
                            handler.removeCallbacks(longPress);
                        }
                        if (isLongPressed) {
                            if (deltaX > 0.f) {
                                alarmTimeTextView.setPadding((int) deltaX, 0, 0, 0);
                                float alpha = deltaX / (threshold * alarmTimeTextView.getWidth());
                                alarmTimeTextView.setAlpha(Math.max(0.f, 1.f - alpha));
                            }
                            if (deltaX > max_move_seen) {
                                max_move_seen = deltaX;
                            }
                        }
                        break;
                    case MotionEvent.ACTION_UP:
                        handler.removeCallbacks(longPress);
                        Log.d(TAG, "UP:" + x);
                        alarmTimeTextView.setAlpha(1.f);
                        alarmTimeTextView.setPadding(0, 0, 0, 0);
                        if (
                                isLongPressed
                                        && (rawX - startRawX) > threshold * alarmTimeTextView.getWidth()
                        ) {
                            //skip next alarm
                            if (currentlyActiveAlarm != null) {
                                SqliteIntentService.skipAlarm(getContext(), currentlyActiveAlarm);
                            }
                        } else if (
                                !isLongPressed
                                        && !hasMovedBeyondSlop
                                        && now - timestampDown < 500
                        ) {
                            // treat as click
                            SetAlarmClockActivity.start(getContext());
                        }
                        isLongPressed = false;
                        hasMovedBeyondSlop = false;
                        hasUserInteraction = false;
                        break;
                    case MotionEvent.ACTION_CANCEL:
                        handler.removeCallbacks(longPress);
                        Log.d(TAG, "CANCEL:" + x);
                        alarmTimeTextView.setAlpha(1.f);
                        alarmTimeTextView.setPadding(0, 0, 0, 0);
                        isLongPressed = false;
                        hasMovedBeyondSlop = false;
                        hasUserInteraction = false;
                        break;
                }
                return false;
            }
        };
    }

    public void enlargeAlarmLabelTemporarily() {
        textSizeHandler.removeCallbacks(shrinkAlarmLabelRunnable);
        if (AlarmHandlerService.alarmIsRunning() && getUseAlarmStopSlider()) {
            return;
        }
        animateAlarmTextSize(ALARM_TEXT_SIZE_LARGE_SP);
        textSizeHandler.postDelayed(shrinkAlarmLabelRunnable, ENLARGE_DURATION_MS);
    }

    private void animateAlarmTextSize(float targetSizeSp) {
        if (textSizeAnimator != null) {
            textSizeAnimator.cancel();
        }
        if (Math.abs(currentTextSizeSp - targetSizeSp) < 0.1f) {
            return;
        }
        textSizeAnimator = ValueAnimator.ofFloat(currentTextSizeSp, targetSizeSp);
        textSizeAnimator.setDuration(TEXT_SIZE_ANIM_DURATION_MS);
        textSizeAnimator.addUpdateListener(animation -> {
            currentTextSizeSp = (float) animation.getAnimatedValue();
            alarmTimeTextView.setTextSize(TypedValue.COMPLEX_UNIT_SP, currentTextSizeSp);
            alarmTimeTextView.setSelected(true);
        });
        textSizeAnimator.start();
    }
}
