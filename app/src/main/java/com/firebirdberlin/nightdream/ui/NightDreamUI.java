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

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Point;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.ScaleGestureDetector.OnScaleGestureListener;
import android.view.View;
import android.view.View.OnClickListener;
import android.view.ViewStub;
import android.view.Window;
import android.view.WindowManager.LayoutParams;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.AnimationUtils;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.firebirdberlin.nightdream.Config;
import com.firebirdberlin.nightdream.Graphics;
import com.firebirdberlin.nightdream.LightSensorEventListener;
import com.firebirdberlin.nightdream.MAudioManager;
import com.firebirdberlin.nightdream.MNotificationListener;
import com.firebirdberlin.nightdream.R;
import com.firebirdberlin.nightdream.Settings;
import com.firebirdberlin.nightdream.Utility;
import com.firebirdberlin.nightdream.events.AppEventBus;
import com.firebirdberlin.nightdream.events.OnAlarmStarted;
import com.firebirdberlin.nightdream.events.OnAlarmStopped;
import com.firebirdberlin.nightdream.events.OnLightSensorValueTimeout;
import com.firebirdberlin.nightdream.events.OnNewLightSensorValue;
import com.firebirdberlin.nightdream.events.OnRadioStreamStarted;
import com.firebirdberlin.nightdream.events.OnRadioStreamStopped;
import com.firebirdberlin.nightdream.models.ParticleEffect;
import com.firebirdberlin.nightdream.models.ThemePreset;
import com.firebirdberlin.nightdream.repositories.ThemePresetManager;
import com.firebirdberlin.nightdream.repositories.VibrationHandler;
import com.firebirdberlin.nightdream.services.AlarmHandlerService;
import com.firebirdberlin.nightdream.services.AlarmService;
import com.firebirdberlin.nightdream.services.RadioStreamService;
import com.firebirdberlin.nightdream.ui.background.BackgroundBurnInProtectionHelper;
import com.firebirdberlin.nightdream.ui.background.ImageViewExtended;
import com.firebirdberlin.nightdream.ui.background.PulsingStarsOverlayView;
import com.firebirdberlin.nightdream.ui.background.SnowOverlayView;
import com.firebirdberlin.nightdream.widget.ClockWidgetProvider;
import com.firebirdberlin.openweathermapapi.models.WeatherEntry;
import com.google.android.flexbox.FlexboxLayout;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class NightDreamUI {
    private static final int SWIPE_MIN_DISTANCE = 120;
    private final java.util.function.Consumer<Object> eventListener = event -> {
        if (event instanceof OnNewLightSensorValue) {
            onEvent((OnNewLightSensorValue) event);
        } else if (event instanceof OnLightSensorValueTimeout) {
            onEvent((OnLightSensorValueTimeout) event);
        } else if (event instanceof OnRadioStreamStarted) {
            showAlarmClock();
        } else if (event instanceof OnRadioStreamStopped) {
            setupAlarmClock();
        } else if (event instanceof OnAlarmStarted || event instanceof OnAlarmStopped) {
            showAlarmClock();
        }
    };
    private static final int SWIPE_MAX_OFF_PATH = 250;
    private static final int SWIPE_THRESHOLD_VELOCITY = 200;
    private static final String TAG = NightDreamUI.class.getSimpleName();
    private static final ExecutorService backgroundExecutor = Executors.newCachedThreadPool();
    final private Handler handler = new Handler(Looper.getMainLooper());
    final private Drawable colorTransparent = new ColorDrawable(Color.TRANSPARENT);
    final private Drawable colorBlack = new ColorDrawable(Color.BLACK);
    private final Context mContext;
    private final FrameLayout mainFrame;
    private final LinearLayout topPanel;
    private final LinearLayout unlockHint;
    private final AlarmClock alarmClock;
    private final RelativeLayout parentLayout;
    private final ExifView exifView;
    private final ImageViewExtended[] backgroundImages = new ImageViewExtended[2];
    private SnowOverlayView snowOverlayView;
    private PulsingStarsOverlayView starsOverlayView;
    private final View backgroundScrim;
    private final ImageView menuIcon;
    private final ImageView nightModeIcon;
    private final ImageView radioIcon;
    private final FrameLayout exifLayoutContainer;
    private final ClockLayoutContainer clockLayoutContainer;
    private final ClockLayout clockLayout;
    private final FlexboxLayout notificationStatusBar;
    private final SidePanel sidePanelLeft;
    private final SidePanel sidePanelRight;
    private final BottomPanelLayout bottomPanelLayout;
    private final ProgressBar brightnessProgress;
    private final Runnable hideBrightnessView = new Runnable() {
        @Override
        public void run() {
            brightnessProgress.setVisibility(View.INVISIBLE);
        }
    };
    private final Runnable hideBrightnessLevel = new Runnable() {
        @Override
        public void run() {
            setAlpha(brightnessProgress, 0.f, 2000);
            postDelayed(hideBrightnessView, 2010);
        }
    };
    private final BatteryIconView batteryIconView;
    private final MAudioManager AudioManage;
    private final BackgroundBurnInProtectionHelper backgroundBurnInHelper;
    private final ScaleGestureDetector mScaleDetector;
    private final GestureDetector mGestureDetector;
    private int lastPointerCount = 0;
    private float lastThreeFingerX = 0f;
    private float lastThreeFingerY = 0f;
    private float volumeScrollAccumulator = 0f;
    private final Settings settings;
    private final Window window;
    private final Runnable fadeClock = new Runnable() {
        @Override
        public void run() {
            if (settings.screenProtection == Settings.ScreenProtectionModes.FADE) {
                AlphaAnimation alpha;
                alpha = new AlphaAnimation(1.0f, 0.0f);
                alpha.setDuration(2000);
                alpha.setFillAfter(true);

                AnimationSet animationSet = new AnimationSet(true);
                animationSet.addAnimation(alpha);

                animationSet.setAnimationListener(new Animation.AnimationListener() {
                    @Override
                    public void onAnimationStart(Animation animation) {
                    }

                    @Override
                    public void onAnimationEnd(Animation animation) {
                        AlphaAnimation alpha;
                        alpha = new AlphaAnimation(0.0f, 1.0f);
                        alpha.setDuration(2000);
                        alpha.setFillAfter(true);
                        clockLayoutContainer.startAnimation(alpha);
                    }

                    @Override
                    public void onAnimationRepeat(Animation animation) {
                    }
                });
                clockLayoutContainer.startAnimation(animationSet);
                postFadeAnimation();
            }
        }
    };
    OnScaleGestureListener mOnScaleGestureListener = new OnScaleGestureListener() {
        @Override
        public boolean onScaleBegin(@NonNull ScaleGestureDetector detector) {
            Log.d(TAG, "onScaleBegin");
            return true;
        }

        @Override
        public boolean onScale(ScaleGestureDetector detector) {
            Log.d(TAG, "onScale");
            float s = detector.getScaleFactor();
            clockLayoutContainer.applyScaleFactor(s);
            return true;
        }

        @Override
        public void onScaleEnd(@NonNull ScaleGestureDetector detector) {
            Log.d(TAG, "onScaleEnd");
            float s = clockLayout.getAbsScaleFactor();
            Configuration config = getConfiguration();
            settings.setScaleClock(s, config.orientation);
        }
    };
    private int screen_alpha_animation_duration = 3000;
    private int screen_transition_animation_duration = 10000;
    private int mode = 2;
    private boolean controlsVisible = false;
    // move the clock randomly around
    private final Runnable moveAround = new Runnable() {
        @Override
        public void run() {
            Log.i(TAG, "moveAround.run()");
            removeCallbacks(hideBrightnessLevel);

            hideSystemUI();
            setScreenOrientation(settings.screenOrientation);
            setupScreenAnimation();

            hideBatteryView(2000);
            updateClockPosition();

            checkAndClearWeatherEntry();

            postDelayed(this, Utility.millisToTimeTick(20000));
        }
    };
    private Drawable bgshape = colorBlack;
    private int activeBackgroundImage;
    private final Runnable hideAlarmClock = new Runnable() {
        @Override
        public void run() {
            if (alarmClock.isInteractive() || AlarmHandlerService.alarmIsRunning()) {
                handler.postDelayed(hideAlarmClock, 20000);
                return;
            }
            controlsVisible = false;
            hideBatteryView(2000);
            setAlpha(menuIcon, 0.f, 2000);
            setAlpha(unlockHint, 0.f, 2000);

            bottomPanelLayout.hide();
            if (mode == 0) {
                setAlpha(notificationStatusBar, 0.f, 2000);
            }
        }
    };
    private ArrayList<File> files;
    private Bitmap preloadBackgroundImage;
    private File preloadBackgroundImageFile;
    private LightSensorEventListener lightSensorEventListener = null;
    private float clockLayout_xDelta;
    private float clockLayout_yDelta;
    private int vibrantColor = 0;
    private int vibrantColorDark = 0;
    private long lastAnimationTime = 0L;
    private long lastTouchTime = 0L;

    private boolean locked = false;
    private boolean zoomFinished = false;
    public Runnable initSlideshowBackground = new Runnable() {
        @Override
        public void run() {
            if (settings.getBackgroundMode() == Settings.BACKGROUND_SLIDESHOW) {
                if (preloadBackgroundImage == null) {
                    parentLayout.postDelayed(initSlideshowBackground, 500);
                } else {
                    setupSlideshow();
                }
            }
        }
    };
    private float last_ambient = 4.0f;
    private final Runnable backgroundChange = () -> {
        setupSlideshow();
        postBackgroundImageChange();
    };
    private float LIGHT_VALUE_DARK = 4.2f;
    private boolean blinkStateOn = false;
    private boolean shallMoveClock = false;
    View.OnTouchListener onTouchListenerClockLayout = new View.OnTouchListener() {
        @Override
        public boolean onTouch(View v, MotionEvent e) {
            if (locked) {
                return false;
            }
            switch (e.getAction()) {
                case MotionEvent.ACTION_MOVE:
                    if (shallMoveClock) {
                        setClockPosition(
                                e.getRawX() - clockLayout_xDelta,
                                e.getRawY() - clockLayout_yDelta
                        );
                    }
                    break;
                case MotionEvent.ACTION_UP:
                    v.performClick();
                    disableMoveClock();
                    break;
            }
            return false;
        }
    };
    @SuppressLint("ClickableViewAccessibility")
    public NightDreamUI(final Context context, Window window) {
        Log.d(TAG, "NightDreamUI()");
        mContext = context;
        settings = new Settings(context);

        // right to left swipe and opposite
        GestureDetector.SimpleOnGestureListener mSimpleOnGestureListener = new GestureDetector.SimpleOnGestureListener() {
            final int[] rect = new int[2];
            final int[] size = new int[2];

            @Override
            public void onLongPress(@NonNull MotionEvent e) {
                super.onLongPress(e);
                Log.i(TAG, "onShowPress");
                if (isInsideClockLayout(e)) {
                    VibrationHandler vibrationHandler = new VibrationHandler(mContext);
                    vibrationHandler.startOneShotVibration(50);
                    clockLayout_xDelta = e.getRawX() - clockLayout.getX();
                    clockLayout_yDelta = e.getRawY() - clockLayout.getY();
                    enableMoveClock();
                }
            }

            boolean isInsideClockLayout(MotionEvent e) {
                clockLayout.getLocationInWindow(rect);
                clockLayout.getScaledSize(size);
                int x = (int) e.getRawX();
                int y = (int) e.getRawY();
                return (
                        x > rect[0] && x < rect[0] + size[0] && y > rect[1] && y < rect[1] + size[1]
                );
            }

            @Override
            public boolean onFling(MotionEvent e1, @NonNull MotionEvent e2, float velocityX, float velocityY) {
                if (e1 == null) return false;
                Log.i(TAG, "onFling");
                clockLayoutContainer.getLocationInWindow(rect);
                if (e1.getY() < rect[1]) return false;

                if (Math.abs(e1.getY() - e2.getY()) > SWIPE_MAX_OFF_PATH) {
                    return false;
                }
                // right to left swipe
                if (e1.getX() - e2.getX() > SWIPE_MIN_DISTANCE
                        && Math.abs(velocityX) > SWIPE_THRESHOLD_VELOCITY) {
                    Log.d(TAG, "left swipe");
                    if (!sidePanelLeft.isHidden()) {
                        sidePanelLeft.closeMenu();
                    } else {
                        sidePanelRight.openMenu();
                    }
                }
                // left to right swipe
                else if (e2.getX() - e1.getX() > SWIPE_MIN_DISTANCE
                        && Math.abs(velocityX) > SWIPE_THRESHOLD_VELOCITY) {
                    Log.d(TAG, "right swipe");
                    if (!sidePanelRight.isHidden()) {
                        sidePanelRight.closeMenu();
                    } else {
                        sidePanelLeft.openMenu();
                        handler.postDelayed(hideAlarmClock, 20000);
                    }
                }
                return false;
            }

            @Override
            public boolean onSingleTapConfirmed(@NonNull MotionEvent e) {
                Log.d(TAG, "onSingleTapConfirmed()");

                showAlarmClock();
                resetAlarmClockHideDelay();
                if (AlarmHandlerService.alarmIsRunning() && !settings.stopAlarmWithSlider) {
                    alarmClock.snooze();
                    return false;
                }

                Point size = Utility.getDisplaySize(mContext);
                if (e.getY() < size.y * 0.25f) {
                    removeCallbacks(hideBrightnessLevel);
                    removeCallbacks(hideBrightnessView);
                    setBrightnessProgress();
                    brightnessProgress.setVisibility(View.VISIBLE);
                    setAlpha(brightnessProgress, 1.f, 0);
                    handler.postDelayed(hideBrightnessLevel, 1000);
                } else if (alarmClock != null) {
                    alarmClock.enlargeAlarmLabelTemporarily();
                }
                return false;
            }

            @Override
            public boolean onDown(@NonNull MotionEvent e) {
                volumeScrollAccumulator = 0f;
                return false;
            }

            @Override
            public boolean onScroll(MotionEvent e1, @NonNull MotionEvent e2, float distanceX, float distanceY) {
                Log.d(TAG, "onScroll");
                if (clockLayoutContainer == null || brightnessProgress == null) return false;

                Point size = Utility.getDisplaySize(mContext);
                boolean isAudioActive = RadioStreamService.isRunning || AlarmService.isRunning;
                if (isAudioActive && e1 != null && e1.getX() > size.x * 0.75f
                        && Math.abs(distanceY) > Math.abs(distanceX)) {
                    AudioManager audio =
                            (AudioManager) mContext.getSystemService(Context.AUDIO_SERVICE);
                    if (audio != null) {
                        int streamType = AlarmService.isRunning ? AudioManager.STREAM_ALARM :
                                (RadioStreamService.currentStreamType
                                        != AudioManager.USE_DEFAULT_STREAM_TYPE
                                        ? RadioStreamService.currentStreamType
                                        : AudioManager.STREAM_MUSIC);
                        int maxVol = audio.getStreamMaxVolume(streamType);
                        if (maxVol > 0) {
                            float stepThreshold = size.y / (float) maxVol;
                            volumeScrollAccumulator += distanceY;
                            int steps = (int) (volumeScrollAccumulator / stepThreshold);
                            if (steps != 0) {
                                volumeScrollAccumulator -= steps * stepThreshold;
                                int currentVol = audio.getStreamVolume(streamType);
                                int newVol = Math.min(maxVol, Math.max(0, currentVol + steps));
                                audio.setStreamVolume(
                                        streamType, newVol, AudioManager.FLAG_SHOW_UI
                                );
                            }
                            return true;
                        }
                    }
                }

                if (brightnessProgress.getVisibility() == View.VISIBLE) {
                    if (clockLayout != null) {
                        clockLayout.getLocationInWindow(rect);
                    }
                    Log.d(TAG, String.format(
                            "onScroll: e1Y=%.1f e2Y=%.1f rect1=%d mode=%d dX=%.1f dY=%.1f",
                            e1 != null ? e1.getY() : -1f, e2.getY(), rect[1], mode, distanceX, distanceY
                    ));
                    if (clockLayout != null && e1 != null && e1.getY() < rect[1] && e2.getY() < rect[1]) {
                        float dx = -2.f * (distanceX / size.x);
                        float value = (mode == 0) ? settings.getNightModeBrightness() : settings.getBrightnessOffset();
                        value += dx;
                        value = to_range(value, -0.9f, 1.f);
                        Log.d(TAG, String.format("onScroll: adjusting brightness dx=%.3f newValue=%.3f", dx, value));

                        setAlpha(brightnessProgress, 1.f, 0);

                        dimScreen(0, last_ambient, value);
                        if (mode != 0) {
                            settings.setBrightnessOffset(value);
                        } else {
                            settings.setNightModeBrightness(value);
                        }
                        setBrightnessProgress();
                    }
                    removeCallbacks(hideBrightnessLevel);
                    removeCallbacks(hideBrightnessView);
                    handler.postDelayed(hideBrightnessLevel, 1000);
                }
                return false;
            }
        };
        mGestureDetector = new GestureDetector(mContext, mSimpleOnGestureListener);
        mScaleDetector = new ScaleGestureDetector(mContext, mOnScaleGestureListener);

        this.window = window;
        View rootView = window.getDecorView().findViewById(android.R.id.content);
        batteryIconView = rootView.findViewById(R.id.batteryIconView);
        bottomPanelLayout = rootView.findViewById(R.id.bottomPanel);
        brightnessProgress = rootView.findViewById(R.id.brightness_progress);
        clockLayout = rootView.findViewById(R.id.clockLayout);
        clockLayout.setVisibility(View.INVISIBLE); //set invisible on first start
        clockLayoutContainer = rootView.findViewById(R.id.clockLayoutContainer);
        exifLayoutContainer = rootView.findViewById(R.id.containerExifView);

        mainFrame = rootView.findViewById(R.id.main_frame);
        topPanel = rootView.findViewById(R.id.topPanel);
        unlockHint = rootView.findViewById(R.id.unlockHint);
        menuIcon = rootView.findViewById(R.id.burger_icon);
        nightModeIcon = rootView.findViewById(R.id.night_mode_icon);
        notificationStatusBar = rootView.findViewById(R.id.notificationstatusbar);
        parentLayout = rootView.findViewById(R.id.background_group);
        radioIcon = rootView.findViewById(R.id.radio_icon);
        sidePanelLeft = rootView.findViewById(R.id.side_menu_left);
        sidePanelRight = rootView.findViewById(R.id.side_menu_right);

        backgroundImages[0] = rootView.findViewById(R.id.background_view);
        backgroundImages[1] = rootView.findViewById(R.id.background_view2);
        backgroundScrim = rootView.findViewById(R.id.background_scrim);

        activeBackgroundImage = 1;
        backgroundBurnInHelper = new BackgroundBurnInProtectionHelper(mContext, handler);

        UserInteractionObserver bottomPanelUserInteractionObserver = this::resetAlarmClockHideDelay;
        bottomPanelLayout.setUserInteractionObserver(bottomPanelUserInteractionObserver);
        alarmClock = bottomPanelLayout.getAlarmClock();


        exifView = new ExifView(mContext);
        exifLayoutContainer.addView(exifView.getView());

        OnClickListener onMenuItemClickListener = v -> {
            if (locked) return;
            if (sidePanelLeft.isHidden() || sidePanelRight.isHidden()) {
                sidePanelLeft.openMenu();
                sidePanelRight.openMenu();
            } else {
                sidePanelLeft.closeMenu();
                sidePanelRight.closeMenu();
            }
        };
        menuIcon.setOnClickListener(onMenuItemClickListener);
        View.OnLongClickListener onMenuItemLongClickListener = v -> {
            boolean wasLocked = locked;
            locked = !locked;
            if (wasLocked) {
                settings.incrementUnlockCount();
            }
            settings.setUILocked(locked);
            lockUI(locked);
            if (locked) {
                sidePanelLeft.closeMenu();
                sidePanelRight.closeMenu();
            }
            if (Utility.hasPermission(mContext, Manifest.permission.VIBRATE)) {
                VibrationHandler vibrationHandler = new VibrationHandler(mContext);
                vibrationHandler.startOneShotVibration(50);
            } else {
                Log.w(TAG, "PERMISSION VIBRATE is missing");
            }

            return true;
        };
        menuIcon.setOnLongClickListener(onMenuItemLongClickListener);
        menuIcon.setHapticFeedbackEnabled(true);

        menuIcon.setScaleX(.8f);
        menuIcon.setScaleY(.8f);
        menuIcon.setVisibility(View.VISIBLE);
        setAlpha(menuIcon, 1, 0);

        AudioManage = new MAudioManager(context);

        checkForReviewRequest();
        clockLayoutContainer.setBottomPanelLayout(bottomPanelLayout);
        clockLayoutContainer.setClockLayout(clockLayout);
    }

    private final Runnable zoomIn = new Runnable() {
        @Override
        public void run() {
            Log.d(TAG,"zoomIn");
            removeCallbacks(zoomIn);
            clockLayout.setVisibility(View.INVISIBLE);
            Configuration config = getConfiguration();
            clockLayout.updateLayout(clockLayoutContainer.getWidth(), config);

            float s = getScaleFactor(config);
            // set the right scaling and position
            clockLayout.setScaleFactor(s, false);
            setClockPosition(config);
            // prepare zoom in
            if (!zoomFinished) {
                clockLayout.setScaleFactor(0.1f, false);
            }
            // finally zoom in
            clockLayout.setVisibility(View.VISIBLE);
            clockLayout.setScaleFactor(s, true);

           // Utility.turnScreenOn(mContext);
            Utility.hideSystemUI(mContext);
            zoomFinished = true;
        }
    };

    private void configureSafeRect() {
        Point displaySize = Utility.getDisplaySize(mContext);
        Rect safeRect = Utility.getSafeWindowRect((Activity) mContext);

        sidePanelLeft.setPaddingLeft(safeRect.left);
        sidePanelRight.setPaddingRight(displaySize.x - safeRect.right);

        int baseHeight = Utility.dpToPx(mContext, 120);
        int paddingHorizontal = Math.max(safeRect.left, displaySize.x - safeRect.right);
        bottomPanelLayout.setPaddingHorizontal(paddingHorizontal);
        bottomPanelLayout.getLayoutParams().height = baseHeight + (displaySize.y - safeRect.bottom);
        topPanel.setPadding(paddingHorizontal, safeRect.top, paddingHorizontal, 0);
        if (
                safeRect.left > 0 || safeRect.top > 0
                        || (displaySize.y - safeRect.bottom) > 0
                        || (displaySize.x - safeRect.right) > 0
        ) {
            // reposition the clock
            setClockPosition(getConfiguration());
        }
    }

    private void postBackgroundImageChange() {
        long delay = Utility.millisUntil(
                15000L * settings.backgroundImageDuration, 10000
        ) - 750;
        postDelayed(backgroundChange, delay);
    }

    private void postFadeAnimation() {
        long delay = Utility.millisUntil(30000, 10000) - 2000;
        postDelayed(fadeClock, delay);
    }

    private void enableMoveClock() {
        shallMoveClock = true;
        Drawable bg = ContextCompat.getDrawable(mContext, R.drawable.border);
        clockLayout.setupBackground(bg);
    }
    private final Runnable blink = new Runnable() {
        public void run() {
            handler.removeCallbacks(blink);
            if (AlarmHandlerService.alarmIsRunning()) {
                blinkStateOn = !blinkStateOn;
                float alpha = (blinkStateOn) ? 1.f : 0.5f;
                setAlpha(menuIcon, alpha, 0);
                setAlpha(unlockHint, alpha, 0);
                handler.postDelayed(blink, 1000);
            } else {
                blinkStateOn = false;
            }
        }
    };

    private void disableMoveClock() {
        Configuration config = getConfiguration();
        settings.setPositionClock(clockLayout.getX(), clockLayout.getY(), config.orientation);
        shallMoveClock = false;
        clockLayout.setupBackground(null);

    }
    public Runnable initClockLayout = new Runnable() {
        @Override
        public void run() {
            setupClockLayout();
            setColor();
            checkAndClearWeatherEntry();

            //Update Notifications in ClockLayout
            if (Settings.showNotification(mContext)) {
                MNotificationListener.requestNotificationList(mContext);
            }

            controlsVisible = true;

            brightnessProgress.setVisibility(View.INVISIBLE);

            showAlarmClock();

            //call only on first start
            if (!zoomFinished) {
                clockLayout.postDelayed(zoomIn, 500);
            }
        }
    };

    public boolean isLocked() {
        return locked;
    }

    public void setLocked(boolean on) {
        this.locked = on;
        lockUI(on);
    }

    private void resetAlarmClockHideDelay() {
        removeCallbacks(hideAlarmClock);
        handler.postDelayed(hideAlarmClock, 20000);
    }

    void setBrightnessProgress() {
        float value = (mode == 0) ? settings.getNightModeBrightness() : settings.getBrightnessOffset();
        value = to_range(value, -1.f, 1.f);
        int intValue = (int) (100.f * (value + 1.f));
        brightnessProgress.setProgress(intValue);
    }

    public void onStart() {
        Log.d(TAG, "onStart()");
        postDelayed(moveAround, Utility.millisToTimeTick(20000));
    }

    public void onResume() {
        Log.d(TAG, "onResume()");
        hideSystemUI();
        mainFrame.post(this::configureSafeRect);

        settings.reload();
        notificationStatusBar.removeAllViews();
        notificationStatusBar.setClickable(Settings.useNotificationStatusBar(mContext));

        vibrantColor = 0;
        vibrantColorDark = 0;
        mainFrame.setBackgroundColor(0);
        this.locked = settings.isUIlocked;

        removeCallbacks(backgroundChange);
        backgroundImages[0].clearAnimation();
        backgroundImages[1].clearAnimation();
        lastAnimationTime = 0L;
        setScreenOrientation(settings.screenOrientation);


        backgroundExecutor.execute(() -> { //background thread
            clockLayoutContainer.post(initClockLayout);
            //like onPostExecute()
            handler.post(this::postFadeAnimation);
        });

        initBackground();
        setupAlarmClock();
        setupScreenAnimation();
        lockUI(this.locked);

        AppEventBus.addListener(eventListener);
        initLightSensor();
    }

    static boolean shouldHideBackground(int mode, boolean hideInNightMode) {
        return mode == 0 && hideInNightMode;
    }

    private void hideBackground() {
        removeCallbacks(backgroundChange);
        parentLayout.removeCallbacks(initSlideshowBackground);
        backgroundBurnInHelper.stop();
        for (ImageView view : backgroundImages) {
            view.setImageDrawable(colorBlack);
        }
        exifLayoutContainer.setVisibility(View.GONE);
    }

    private void initBackground() {
        if (shouldHideBackground(mode, settings.hideBackgroundImage)) {
            hideBackground();
            return;
        }

        parentLayout.removeCallbacks(initSlideshowBackground);
        updateThemeOverlays();

        preloadBackgroundImage = null;
        preloadBackgroundImageFile = null;
        exifLayoutContainer.setVisibility(View.GONE);

        int backgroundMode = settings.getBackgroundMode();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (backgroundMode != Settings.BACKGROUND_SLIDESHOW) {
                for (ImageView view : backgroundImages) {
                    view.setRenderEffect(null);
                }
            }
        }

        if (Utility.isLowRamDevice(mContext)) {
            bgshape = colorBlack;
            backgroundImages[activeBackgroundImage].setImageDrawable(bgshape);
            window.clearFlags(LayoutParams.FLAG_SHOW_WALLPAPER);
        } else {
            if (backgroundMode != Settings.BACKGROUND_BLACK) {
                window.addFlags(LayoutParams.FLAG_SHOW_WALLPAPER);
            } else {
                window.clearFlags(LayoutParams.FLAG_SHOW_WALLPAPER);
            }
            switch (backgroundMode) {
                case Settings.BACKGROUND_TRANSPARENT: {
                    Log.d(TAG, "BACKGROUND_TRANSPARENT");
                    bgshape = colorTransparent;
                    backgroundImages[0].setImageDrawable(bgshape);
                    backgroundImages[1].setImageDrawable(bgshape);
                    break;
                }

                case Settings.BACKGROUND_GRADIENT: {
                    Log.d(TAG, "BACKGROUND_GRADIENT");
                    int[] colors = {
                            settings.gradientStartColor,
                            settings.gradientEndColor,
                            settings.gradientStartColor,
                    };
                    bgshape = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors);
                    backgroundImages[activeBackgroundImage].setImageDrawable(bgshape);
                    break;
                }

                case Settings.BACKGROUND_IMAGE: {
                    Log.d(TAG, "BACKGROUND_IMAGE");
                    loadBackgroundImageFiles();
                    if (Utility.isEmpty(files)) {
                        String activePresetId = ThemePresetManager.getActivePresetId(mContext);
                        ThemePreset preset = ThemePresetManager.getPreset(activePresetId);
                        if (preset != null && !Utility.isEmpty(preset.drawableResName)) {
                            int resId = mContext.getResources().getIdentifier(preset.drawableResName, "drawable", mContext.getPackageName());
                            if (resId != 0) {
                                setImageScale();
                                int other = (activeBackgroundImage + 1) % 2;
                                backgroundImages[activeBackgroundImage].setImageResource(resId);
                                backgroundImages[activeBackgroundImage].setScaleType(ImageView.ScaleType.CENTER_CROP);
                                backgroundImages[other].setImageDrawable(colorBlack);
                                break;
                            }
                        }
                    }

                    if (!Utility.isEmpty(files)) {
                        setImageScale();

                        int other = (activeBackgroundImage + 1) % 2;
                        backgroundImages[activeBackgroundImage].setImage(
                                Uri.fromFile(files.get(0))
                        );

                        Bitmap bitmap = backgroundImages[activeBackgroundImage].getBitmap();
                        backgroundImages[other].setImageDrawable(colorBlack);

                        if (bitmap != null) {
                            setDominantColorFromBitmap(bitmap);
                            if (settings.slideshowStyle == Settings.SLIDESHOW_STYLE_CENTER) {

                                final ImageView targetImageView = backgroundImages[other];
                                final float blurRadius = 15f; // Same radius as before

                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    targetImageView.setImageBitmap(bitmap);
                                    RenderEffect blurEffect = RenderEffect.createBlurEffect(blurRadius, blurRadius, Shader.TileMode.CLAMP);
                                    targetImageView.setRenderEffect(blurEffect);
                                } else {
                                    // not blurred
                                    targetImageView.setImageBitmap(bitmap);
                                }

                            }
                        }
                        backgroundImages[other].setScaleType(ImageView.ScaleType.CENTER_CROP);
                    }
                    break;
                }

                case Settings.BACKGROUND_SLIDESHOW:
                    Log.d(TAG, "BACKGROUND_SLIDESHOW");
                    loadBackgroundImageFiles();
                    if (!Utility.isEmpty(files)) {
                        preloadBackgroundImageFile = files.get(new Random().nextInt(files.size()));
                        preloadImage(preloadBackgroundImageFile);
                        parentLayout.postDelayed(initSlideshowBackground, 500);
                        handler.post(backgroundChange);
                    } else {
                        preloadBackgroundImage = null;
                        preloadBackgroundImageFile = null;
                        setupSlideshow();
                    }

                    if (settings.background_exif) {
                        exifLayoutContainer.setVisibility(View.VISIBLE);
                    }
                    break;

                case Settings.BACKGROUND_BLACK:
                default:
                    bgshape = colorBlack;
                    backgroundImages[activeBackgroundImage].setImageDrawable(bgshape);
                    break;
            }
        }

        boolean isImageMode = backgroundMode == Settings.BACKGROUND_IMAGE
                || backgroundMode == Settings.BACKGROUND_SLIDESHOW;
        boolean isZoomInActive = backgroundMode == Settings.BACKGROUND_SLIDESHOW
                && settings.background_zoomin;
        if (isImageMode) {
            backgroundBurnInHelper.start(backgroundImages[activeBackgroundImage], isZoomInActive);
        } else {
            backgroundBurnInHelper.reset(backgroundImages[activeBackgroundImage]);
        }
    }

    private void initLightSensor() {
        if (lightSensorEventListener != null) {
            lightSensorEventListener.unregister();
            lightSensorEventListener = null;
        }
        if (Settings.NIGHT_MODE_ACTIVATION_AUTOMATIC == settings.nightModeActivationMode
                || settings.autoBrightness) {
            lightSensorEventListener = new LightSensorEventListener(mContext);
            lightSensorEventListener.register();
        }
    }

    private void checkAndClearWeatherEntry() {
        if (!settings.shallShowWeather()) return;
        Log.i(TAG, "checkAndClearWeatherEntry()");

        // handle outdated weather data
        WeatherEntry entry = settings.getWeatherEntry();
        if (!entry.isValid()) {
            clockLayout.clearWeather();
        }
    }

    private void updatePollenExposure(WeatherEntry entry) {
        if (settings.shallShowWeather() && settings.showPollen) {
            ConstraintLayout pollenContainer = clockLayout.findViewById(R.id.pollen_container);

            if (pollenContainer != null) {
                Log.d(TAG, "pollenCount " + entry.cityName);
                new PollenExposureUpdate(mContext, pollenContainer).execute(entry);
            } else {
                Log.d(TAG, "pollenContainer not found");
            }
        }
    }

    public void setupClockLayout() {
        int layoutId = settings.getClockLayoutID(false);
        clockLayout.setLayout(layoutId);
        clockLayout.setPrimaryColor(getAccentColor());
        clockLayout.setColorHours(settings.getColorHours(layoutId));
        clockLayout.setColorMinutes(settings.getColorMinutes(layoutId));
        clockLayout.setColorSeconds(settings.getColorSeconds(layoutId));

        clockLayout.setBackgroundTransparency(settings.clockBackgroundTransparency);
        clockLayout.setTypeface(settings.loadTypeface());
        clockLayout.setDateFormat(settings.dateFormat);
        String timeFormat = settings.getTimeFormat(layoutId);
        clockLayout.setTimeFormat(timeFormat, settings.is24HourFormat());
        clockLayout.setTemperature(
                settings.showTemperature, settings.showApparentTemperature, settings.temperatureUnit
        );
        clockLayout.setWindSpeed(settings.showWindSpeed, settings.speedUnit, settings.windDirectionIconMode);
        clockLayout.setWeatherLocation(false);
        clockLayout.setWeatherIconMode(settings.weather_icon);

        clockLayout.setShowDivider(settings.getShowDivider(layoutId));
        clockLayout.setMirrorText(settings.clockLayoutMirrorText);
        clockLayout.showDate(settings.showDate);
        clockLayout.showCalendarEvents(settings.getShowCalendarEvents(layoutId));
        clockLayout.showWeather(settings.shallShowWeather());
        clockLayout.setWeatherIconSizeFactor(settings.getWeatherIconSizeFactor(layoutId));
        clockLayout.showPollenExposure(settings.shallShowWeather() && settings.showPollen);
        clockLayout.showMediaStyleLayout(Settings.showMediaStyleNotification(mContext));
        Configuration config = getConfiguration();
        WeatherEntry weatherEntry = settings.getWeatherEntry();
        clockLayout.update(weatherEntry, false);
        clockLayout.updateLayout(clockLayoutContainer.getWidth(), config);

        updatePollenExposure(weatherEntry);
        setClockPosition(config);
    }

    private void setColor() {
        setNightModeIcon();

        int accentColor = getAccentColor();
        int textColor = getSecondaryColor();

        batteryIconView.setColor(textColor);
        batteryIconView.setVisibility(View.VISIBLE);
        menuIcon.setColorFilter(new PorterDuffColorFilter(textColor, PorterDuff.Mode.SRC_ATOP));

        // colorize icons in the side panels
        sidePanelLeft.setAccentColor(accentColor);
        sidePanelLeft.setSecondaryColor(textColor);

        sidePanelRight.setAccentColor(accentColor);
        sidePanelRight.setSecondaryColor(textColor);

        updateRadioIconColor();

        bottomPanelLayout.setCustomColor(accentColor, textColor);
        int clockLayoutId = settings.getClockLayoutID(false);
        int glowRadius = settings.getGlowRadius(clockLayoutId);
        int textureId = settings.getTextureResId(clockLayoutId);
        int layoutId = settings.getClockLayoutID(false);
        clockLayout.setColorHours(settings.getColorHours(layoutId));
        clockLayout.setColorMinutes(settings.getColorMinutes(layoutId));
        clockLayout.setColorSeconds(settings.getColorSeconds(layoutId));
        clockLayout.setPrimaryColor(accentColor, glowRadius, accentColor, textureId, true);
        clockLayout.setSecondaryColor(textColor);
        brightnessProgress.setProgressTintList(ColorStateList.valueOf(accentColor));
        brightnessProgress.setProgressBackgroundTintList(
                ColorStateList.valueOf(adjustAlpha(accentColor, 0.4f)));
        Utility.colorizeView(notificationStatusBar, textColor);
    }

    private void updateRadioIconColor() {
        if (radioIcon == null) return;
        int accentColor = getAccentColor();
        int textColor = getSecondaryColor();
        final boolean webRadioViewActive = bottomPanelLayout.isWebRadioViewActive();
        final int color = (webRadioViewActive ? accentColor : textColor);
        radioIcon.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_ATOP));
        Utility.setIconSize(mContext, radioIcon);
    }

    public int getAccentColor() {
        if (vibrantColor != 0 && mode != 0) return vibrantColor;
        return (mode == 0) ? settings.clockColorNight : settings.clockColor;
    }

    public int getSecondaryColor() {
        return (mode == 0) ? settings.secondaryColorNight : settings.secondaryColor;
    }

    private void setNightModeIcon() {
        if (settings.nightModeActivationMode == Settings.NIGHT_MODE_ACTIVATION_MANUAL
                || Utility.getLightSensor(mContext) == null) {
            nightModeIcon.setVisibility(View.VISIBLE);
        } else {
            nightModeIcon.setVisibility(View.GONE);
        }
        nightModeIcon.setImageResource((mode == 0) ? R.drawable.ic_moon : R.drawable.ic_sun);
        Utility.setIconSize(mContext, nightModeIcon);
    }

    private Drawable loadBackgroundSlideshowImage() {
        Log.d(TAG, "loadBackgroundSlideshowImage()");
        if (!settings.hasPermissionReadImages()) {
            return new ColorDrawable(Color.BLACK);
        }

        if (files == null || files.isEmpty()) return new ColorDrawable(Color.BLACK);

        File file = files.get(new Random().nextInt(files.size()));
        preloadBackgroundImageFile = file;
        Bitmap bitmap = loadImageFromPath(file);
        bitmap = rescaleBackgroundImage(bitmap);
        setDominantColorFromBitmap(bitmap);
        if (bitmap != null) {
            return new BitmapDrawable(mContext.getResources(), imageFilter(bitmap));
        }
        return new ColorDrawable(Color.BLACK);
    }

    private void setImageScale() {
        switch (settings.slideshowStyle) {
            case Settings.SLIDESHOW_STYLE_CENTER:
                backgroundImages[activeBackgroundImage].setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                break;

            case Settings.SLIDESHOW_STYLE_CROPPED:
            default:
                backgroundImages[activeBackgroundImage].setScaleType(ImageView.ScaleType.CENTER_CROP);
                break;
        }
    }

    private void setupSlideshow() {
        Log.d(TAG, "setupSlideshow");

        long now = System.currentTimeMillis();
        if (now - lastAnimationTime < 10000) {
            return;
        }

        lastAnimationTime = now;

        if (preloadBackgroundImage == null) {
            bgshape = loadBackgroundSlideshowImage();
        } else {
            bgshape = new BitmapDrawable(mContext.getResources(), preloadBackgroundImage);
            // TODO determine the dominant color in an AsyncTask
            setDominantColorFromBitmap(preloadBackgroundImage);
        }
        if (settings.background_exif) {
            getExifInformation(preloadBackgroundImageFile);
        }

        activeBackgroundImage = (activeBackgroundImage + 1) % 2;

        setImageScale();

        backgroundImages[activeBackgroundImage].setImageDrawable(bgshape);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ImageView targetImageView = backgroundImages[activeBackgroundImage];
            if (settings.background_filter == 7) {
                final float blurRadius = 15f; // Same radius as before
                RenderEffect blurEffect = RenderEffect.createBlurEffect(blurRadius, blurRadius, Shader.TileMode.CLAMP);
                targetImageView.setRenderEffect(blurEffect);
            } else {
                for (ImageView view : backgroundImages) {
                    view.setRenderEffect(null);
                }
            }
        }

        boolean isZoomInActive = (settings.getBackgroundMode() == Settings.BACKGROUND_SLIDESHOW && settings.background_zoomin);
        backgroundBurnInHelper.applyZoomAndPosition(
                backgroundImages[activeBackgroundImage], isZoomInActive
        );

        AnimationSet animationSet = new AnimationSet(true);

        //prevent flicker - do not remove
        AlphaAnimation animation = new AlphaAnimation(0.0f, 1.0f);
        animation.setDuration(1);
        animation.setFillAfter(true);
        animationSet.addAnimation(animation);

        if (settings.getBackgroundMode() == Settings.BACKGROUND_SLIDESHOW) {

            if (settings.background_fadein) {
                Animation alpha = AnimationUtils.loadAnimation(
                        mContext.getApplicationContext(), R.anim.fade_in
                );
                animationSet.addAnimation(alpha);
            }

            if (settings.background_movein) {
                Animation translate = null;

                switch (settings.background_movein_style) {
                    case 1:
                        translate = AnimationUtils.loadAnimation(
                                mContext.getApplicationContext(), R.anim.move_in_top
                        );
                        break;
                    case 2:
                        translate = AnimationUtils.loadAnimation(
                                mContext.getApplicationContext(), R.anim.move_in_right
                        );
                        break;
                    case 3:
                        translate = AnimationUtils.loadAnimation(
                                mContext.getApplicationContext(), R.anim.move_in_bottom
                        );
                        break;
                    case 4:
                        translate = AnimationUtils.loadAnimation(
                                mContext.getApplicationContext(), R.anim.move_in_left
                        );
                        break;
                }
                if (translate != null) {
                    animationSet.addAnimation(translate);
                }
            }

            if (settings.background_zoomin) {
                Animation animZoomIn = AnimationUtils.loadAnimation(
                        mContext.getApplicationContext(), R.anim.zoom_in
                );
                animZoomIn.setDuration(50000L * settings.backgroundImageDuration);
                animationSet.addAnimation(animZoomIn);
            }

            animationSet.setAnimationListener(new Animation.AnimationListener() {
                @Override
                public void onAnimationStart(Animation animation) {
                    if (settings.slideshowStyle == Settings.SLIDESHOW_STYLE_CENTER) {
                        Animation alpha = AnimationUtils.loadAnimation(mContext.getApplicationContext(), R.anim.fade_out);
                        backgroundImages[(activeBackgroundImage + 1) % 2].startAnimation(alpha);
                    }
                }

                @Override
                public void onAnimationEnd(Animation animation) {
                    exifLayoutContainer.bringToFront();
                }

                @Override
                public void onAnimationRepeat(Animation animation) {
                }
            });
        }

        backgroundBurnInHelper.applyZoomAndPosition(
                backgroundImages[activeBackgroundImage], isZoomInActive
        );
        backgroundImages[activeBackgroundImage].bringToFront();
        backgroundImages[(activeBackgroundImage + 1) % 2].setZ(4);
        backgroundImages[activeBackgroundImage].setZ(5);
        backgroundImages[activeBackgroundImage].startAnimation(animationSet);

        parentLayout.bringChildToFront(backgroundImages[activeBackgroundImage]);
        parentLayout.bringChildToFront(exifLayoutContainer);
        parentLayout.requestLayout();
        parentLayout.invalidate();

        if (!Utility.isEmpty(files) && settings.getBackgroundMode() == Settings.BACKGROUND_SLIDESHOW) {
            preloadBackgroundImageFile = files.get(new Random().nextInt(files.size()));
            preloadImage(preloadBackgroundImageFile);
        }
    }

    private void loadBackgroundImageFiles() {
        File path = new File(mContext.getFilesDir() + "/backgroundImages");
        Log.d(TAG, "path:" + path);
        ArrayList<File> allFiles;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            allFiles = Utility.listFiles(path, null);
        } else {
            allFiles = Utility.listFiles(path, ".png");
            allFiles.addAll(Utility.listFiles(path, ".jpg"));
            allFiles.addAll(Utility.listFiles(path, ".jpeg"));
        }

        files = new ArrayList<>();
        String activePresetId = ThemePresetManager.getActivePresetId(mContext);
        if (allFiles != null) {
            for (File file : allFiles) {
                String name = file.getName();
                boolean isPrefixed = name.startsWith("theme_");
                if (ThemePreset.PRESET_NONE.equals(activePresetId)) {
                    if (!isPrefixed) {
                        files.add(file);
                    }
                } else {
                    if (isPrefixed && name.startsWith("theme_" + activePresetId + "_")) {
                        files.add(file);
                    }
                }
            }
        }

        Log.d(TAG, "success:" + files.toString());
    }

    private Bitmap loadImageFromPath(File file) {
        Log.d(TAG, "load image from path");
        String path = file.getAbsolutePath();
        Point display = Utility.getDisplaySize(mContext);
        final BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, options);

        // Calculate inSampleSize
        options.inSampleSize = Graphics.calculateInSampleSize(options, display.x, display.y);
        //RGB565 to reduce memory consumption
        options.inPreferredConfig = Bitmap.Config.RGB_565;

        // Decode bitmap with inSampleSize set
        options.inJustDecodeBounds = false;
        Bitmap bitmap = (BitmapFactory.decodeFile(path, options));

        int rotation = Utility.getCameraPhotoOrientation(file);
        if (rotation != 0) {
            bitmap = Utility.rotateBitmap(bitmap, rotation);
        }
        return bitmap;
    }

    private Bitmap rescaleBackgroundImage(Bitmap bgimage) {
        Log.d(TAG, "rescaleBackgroundImage");
        if (bgimage == null) return null;

        Point display = Utility.getDisplaySize(mContext);
        int nw = bgimage.getWidth();
        int nh = bgimage.getHeight();
        boolean scaling_needed = false;
        if (bgimage.getHeight() > display.y) {
            nw = (int) ((display.y / (float) bgimage.getHeight()) * bgimage.getWidth());
            nh = display.y;
            scaling_needed = true;
        }

        if (nw > display.x) {
            nh = (int) ((display.x / (float) bgimage.getWidth()) * bgimage.getHeight());
            nw = display.x;
            scaling_needed = true;
        }

        if (scaling_needed) {
            bgimage = Bitmap.createScaledBitmap(bgimage, nw, nh, false);
        }
        return bgimage;
    }

    private void setDominantColorFromBitmap(Bitmap bitmap) {
        Log.d(TAG, "setDominantColorFromBitmap");

        if (!settings.background_mode_auto_color) return;
        int defaultColor = (mode == 0) ? settings.clockColorNight : settings.clockColor;
        int color = Utility.getVibrantColorFromPalette(bitmap, defaultColor);
        vibrantColorDark = Utility.getDarkMutedColorFromPalette(bitmap, Color.BLACK);

        if (color != defaultColor) {
            vibrantColor = color;
        } else {
            vibrantColor = 0;
        }
        setColor();
        mainFrame.setBackgroundColor(vibrantColorDark);
    }

    private int adjustAlpha(int color, float factor) {
        int alpha = Math.round(Color.alpha(color) * factor);
        int red = Color.red(color);
        int green = Color.green(color);
        int blue = Color.blue(color);
        return Color.argb(alpha, red, green, blue);
    }

    private void setupAlarmClock() {
        bottomPanelLayout.setAlarmUseLongPress(settings.stopAlarmOnLongPress);
        bottomPanelLayout.setAlarmUseSingleTap(settings.stopAlarmOnTap);
        bottomPanelLayout.setAlarmUseSlider(settings.stopAlarmWithSlider);
        bottomPanelLayout.setRssEnabled(settings.isRssEnabled());
        bottomPanelLayout.setNotifyForUpComingAlarms(settings.notifyForUpcomingAlarms);
        bottomPanelLayout.setShowAlarmsPersistently(settings.showAlarmsPersistently);
        if (bottomPanelLayout.isTimerMode()) {
            bottomPanelLayout.setUseAlarmSwipeGesture(true, Settings.ALARM_SWIPE_MODE_TIMER);
        } else {
            bottomPanelLayout.setUseAlarmSwipeGesture(settings.useAlarmSwipeGesture, settings.alarmSwipeMode);
        }
        bottomPanelLayout.setup();
    }

    public void reconfigure() {
        hideSystemUI();
        bottomPanelLayout.invalidate();
        updateThemeOverlays();
        setColor();
    }

    public void onPause() {
        PollenExposureUpdate.cancelUpdate();
        AppEventBus.removeListener(eventListener);
        if (lightSensorEventListener != null) {
            lightSensorEventListener.unregister();
        }
        backgroundBurnInHelper.stop();
    }

    public void onStop() {
        backgroundBurnInHelper.stop();
        removeCallbacks(moveAround);
        removeCallbacks(hideAlarmClock);
        removeCallbacks(initClockLayout);
        removeCallbacks(fadeClock);
        removeCallbacks(backgroundChange);
        parentLayout.removeCallbacks(initSlideshowBackground);
        removeCallbacks(zoomIn);
    }

    public void onDestroy() {

    }

    private void removeCallbacks(Runnable runnable) {
        if (runnable == null) return;

        handler.removeCallbacks(runnable);
    }

    public void onConfigurationChanged(final Configuration newConfig) {
        Log.d(TAG, "onConfigurationChanged()");
        clockLayout.animate().cancel();
        removeCallbacks(moveAround);
        removeCallbacks(backgroundChange);

        Runnable fixConfig = () -> {
            float s = getScaleFactor(newConfig);
            clockLayout.setScaleFactor(s);
            Log.i(TAG, "fix = " + clockLayout.getHeight() + " " + s);
            setClockPosition(newConfig);
            configureSafeRect();

            if (unlockHint.getVisibility() == View.VISIBLE) {
                updateUnlockHintPosition();
            }

            postDelayed(moveAround, Utility.millisToTimeTick(20000));
            boolean isZoomInActive = (settings.getBackgroundMode() == Settings.BACKGROUND_SLIDESHOW && settings.background_zoomin);
            backgroundBurnInHelper.onConfigurationChanged(
                    backgroundImages[activeBackgroundImage], isZoomInActive
            );
            if (settings.getBackgroundMode() == Settings.BACKGROUND_SLIDESHOW
                    && !shouldHideBackground(mode, settings.hideBackgroundImage)) {
                postBackgroundImageChange();
            }
        };

        clockLayout.removeCallbacks(fixConfig);
        handler.postDelayed(this::hideSystemUI, 100);
        clockLayout.postDelayed(fixConfig, 500);
    }

    private void postDelayed(Runnable runnable, long delayMillis) {
        handler.removeCallbacks(runnable);
        handler.postDelayed(runnable, delayMillis);
    }

    private void setupScreenAnimation() {
        if (Utility.isPlugged(mContext)) {
            screen_alpha_animation_duration = 3000;
            screen_transition_animation_duration = 10000;
        } else {
            screen_alpha_animation_duration = 0;
            screen_transition_animation_duration = 0;
        }
    }

    public void setClockPosition(final Configuration config) {
        Point p = settings.getClockPosition(config.orientation);
        if (p != null) {
            setClockPosition(p.x, p.y);
        } else {
            centerClockLayout();
        }
    }

    public void setClockPosition(float x, float y) {
        if (clockLayout.getWidth() > 0 && clockLayout.getHeight() > 0) {

            float scaled_width = clockLayout.getScaledWidth();
            float scaled_height = clockLayout.getScaledHeight();

            float rxpos = clockLayoutContainer.getWidth() - scaled_width;
            float rypos = clockLayoutContainer.getHeight() - scaled_height;

            float miny = 0;
            if (topPanel != null) {
                miny = Utility.dpToPx(mContext, 50);
            }

            if (bottomPanelLayout != null && bottomPanelLayout.isBlocking()) {
                int panelHeight = bottomPanelLayout.getPanelHeight();
                rypos = clockLayoutContainer.getHeight() - panelHeight - scaled_height;
            }

            if (x + (clockLayout.getWidth() - scaled_width) / 2 > rxpos) {
                x = rxpos - ((clockLayout.getWidth() - scaled_width) / 2);
            }

            if (y + (clockLayout.getHeight() - scaled_height) / 2 > rypos) {
                y = rypos - ((clockLayout.getHeight() - scaled_height) / 2);
            }

            if (x + (clockLayout.getWidth() - scaled_width) / 2 < 0) {
                x = -((clockLayout.getWidth() - scaled_width) / 2);
            }

            if (y + (clockLayout.getHeight() - scaled_height) / 2 < miny) {
                y = miny - ((clockLayout.getHeight() - scaled_height) / 2);
            }
            clockLayout.setX(x);
            clockLayout.setY(y);
        }
    }

    private void moveClockOutOfTheWay() {
        if (clockLayout == null || clockLayoutContainer == null || bottomPanelLayout == null) return;
        if (!bottomPanelLayout.isBlocking()) return;

        int panelHeight = bottomPanelLayout.getPanelHeight();

        float containerHeight = clockLayoutContainer.getHeight();
        float scaledHeight = clockLayout.getScaledHeight();
        float visualBottom = clockLayout.getY() + (clockLayout.getHeight() + scaledHeight) / 2.0f;
        float limit = containerHeight - panelHeight;
        float overlap = visualBottom - limit;
        if (overlap > 0) {
            clockLayout.animate().setDuration(300).yBy(-overlap).start();
        }
    }

    private void centerClockLayout() {
        clockLayout.setTranslationX(0);
        clockLayout.setTranslationY(0);
        clockLayout.invalidate();
    }

    private void updateClockPosition() {
        if (settings.screenProtection != Settings.ScreenProtectionModes.MOVE) {
            return;
        }
        int w = clockLayoutContainer.getWidth();
        int h = clockLayoutContainer.getHeight();

        if (bottomPanelLayout != null && bottomPanelLayout.isBlocking()) {
            int panelHeight = bottomPanelLayout.getPanelHeight();
            h -= panelHeight;
        }

        float scaledWidth = clockLayout.getScaledWidth();
        float scaledHeight = clockLayout.getScaledHeight();

        int rxpos = (int) (w - scaledWidth);
        int rypos = (int) (h - scaledHeight);

        float miny = 0;
        if (topPanel != null) {
            miny = Utility.dpToPx(mContext, 50);
        }

        Random random = new Random();
        int i1, i2;

        float offsetX = (clockLayout.getWidth() - scaledWidth) / 2.0f;
        float offsetY = (clockLayout.getHeight() - scaledHeight) / 2.0f;

        if (Utility.isPlugged(mContext)) {
            i1 = (rxpos > 0) ? random.nextInt(rxpos) : 0;
            int rangeY = (int) (rypos - miny);
            i2 = (rangeY > 0) ? (random.nextInt(rangeY + 1) + (int) miny) : (int) miny;
        } else {
            int maxDelta = Utility.dpToPx(mContext, 30);
            float currentLogicalX = clockLayout.getX() + offsetX;
            float currentLogicalY = clockLayout.getY() + offsetY;
            i1 = (int) to_range(currentLogicalX + (random.nextInt(maxDelta * 2 + 1) - maxDelta), 0, rxpos);
            i2 = (int) to_range(currentLogicalY + (random.nextInt(maxDelta * 2 + 1) - maxDelta), miny, rypos);
        }

        i1 -= (int) offsetX;
        i2 -= (int) offsetY;
        clockLayout.animate().setDuration(screen_transition_animation_duration).x(i1).y(i2);
    }

    private float to_range(float value, float min, float max) {
        if (value > max) return max;
        return Math.max(value, min);
    }

    private float calculateLogarithmicBrightnessFactor(float currentLightValue) {
        // make sure all boundary values are positive
        double min_lux_for_log = Math.max(0.1, this.LIGHT_VALUE_DARK);
        float LIGHT_VALUE_DAYLIGHT = 10000.0f;
        double max_lux_for_log = Math.max(min_lux_for_log + 0.1, LIGHT_VALUE_DAYLIGHT);

        // make sure the light value is in between boundaries
        double clampedLightValue = Math.max(min_lux_for_log, Math.min(max_lux_for_log, currentLightValue));

        double logMinLux = Math.log(min_lux_for_log);
        double logMaxLux = Math.log(max_lux_for_log);
        double logCurrentLux = Math.log(clampedLightValue);

        // normalize to [0, 1]:
        // (log(x) - log(min)) / (log(max) - log(min))
        double normalizedLogarithmicValue;
        if (logMaxLux - logMinLux == 0) {
            // mean value
            normalizedLogarithmicValue = 0.5;
        } else {
            normalizedLogarithmicValue = (logCurrentLux - logMinLux) / (logMaxLux - logMinLux);
        }

        // scale [0, 1] to [-1, 1]:
        return (float) (2 * normalizedLogarithmicValue - 1);
    }

    private void dimScreen(int millis, float light_value, float add_brightness) {
        LIGHT_VALUE_DARK = settings.minIlluminance;
        float v;
        float brightness;
        if (mode != 0 && settings.autoBrightness && Utility.getLightSensor(mContext) != null) {
//          1. calc log(light_value) -> [-1, 1]
            float logarithmicBrightnessFactor = calculateLogarithmicBrightnessFactor(light_value);

//          2. combine with manual preference
            brightness = (logarithmicBrightnessFactor + add_brightness) / 2.f;
            v = 1.f + brightness;

        } else {
            if (mode == 0) {
                v = 1.f + settings.getNightModeBrightness();
                brightness = settings.getNightModeBrightness();
            } else {
                v = 1.f + add_brightness;
                brightness = add_brightness;
            }
        }

        float minBrightness = Math.max(1.f + settings.getNightModeBrightness(), 0.001f);
        v = to_range(v, minBrightness, 1.f);

        brightness = getValidBrightnessValue(brightness);
        setBrightness(brightness);

        if (batteryViewShallBeHidden()) {
            hideBatteryView(millis);
        }

        if (mode == 0 && !controlsVisible) {
            setAlpha(notificationStatusBar, 0.0f, millis);
        }

        if (light_value + 0.2f < settings.minIlluminance) {
            settings.setMinIlluminance(light_value + 0.2f);
        }

        // Dim down the entire screen uniformly using the top-level scrim
        if (backgroundScrim != null) {
            float scrimAlpha = to_range(1.0f - v, 0.0f, 0.70f);
            setAlpha(backgroundScrim, scrimAlpha, millis);
        }
    }

    private float getValidBrightnessValue(float value) {
        float minBrightness = getMinAllowedBrightness();
        float maxBrightness = getMaxAllowedBrightness();
        return to_range(value, minBrightness, maxBrightness);
    }

    private float getMinAllowedBrightness() {
        // On some screens (as the Galaxy S2) a value of 0 means the screen is completely dark.
        // Therefore, a minimum value must be set to preserve the visibility of the clock.
        float minBrightness = Math.max(settings.getNightModeBrightness(), 0.001f);
        if (settings.autoBrightness) {
            minBrightness = Math.min(minBrightness, 0.1f);
        }
        long now = System.currentTimeMillis();
        if (AlarmHandlerService.alarmIsRunning() && now > lastTouchTime + 1000 ) return 0.5f;
        return minBrightness;
    }

    private float getMaxAllowedBrightness() {
        float maxBrightness = settings.autoBrightness ? Math.min(settings.maxBrightness, 1.f) : 1.f;
        if (!Utility.isPlugged(mContext)) {
            return Math.min(settings.maxBrightnessBattery, maxBrightness);
        }
        return maxBrightness;
    }

    private void setBrightness(float value) {
        if (value != last_ambient) {
            Log.d(TAG, "setBrightness(float value)");
            Log.i(TAG, String.format("new brightness value %.2f", value));
        }
        LayoutParams layout = window.getAttributes();
        layout.screenBrightness = value;
        layout.buttonBrightness = LayoutParams.BRIGHTNESS_OVERRIDE_OFF;
        window.setAttributes(layout);
    }

    private void setScreenOrientation(int orientation) {
        if (orientation == ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
            ((AppCompatActivity) mContext).setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR);
        } else {
            ((AppCompatActivity) mContext).setRequestedOrientation(orientation);
        }
    }

    private void hideSystemUI() {
        Utility.hideSystemUI(window);
    }

    public int determineScreenMode(float light_value) {
        LIGHT_VALUE_DARK = settings.minIlluminance + 1.f;
        float LIGHT_VALUE_BRIGHT = 40.0f;
        if (light_value <= LIGHT_VALUE_DARK) {
            return 0;
        } else if (light_value < LIGHT_VALUE_BRIGHT / 2.f) { // night shift, desk light on
            return 1;
        } else if (light_value < LIGHT_VALUE_BRIGHT) { // night shift, desk light on
            return 2;
        }
        // day mode
        return 3;
    }

    public void setMode(int new_mode, float light_value) {
        Log.d(TAG, String.format("setMode %d -> %d", mode, new_mode));
        int current_mode = mode;
        mode = new_mode;
        if ((new_mode == 0) && (current_mode != 0)) {
            if (settings.muteRinger) AudioManage.setRingerModeSilent();
            setColor();
            if (settings.hideBackgroundImage) {
                hideBackground();
            }
        } else if ((new_mode != 0) && (current_mode == 0)) {
            restoreRingerMode();
            setColor();
            if (settings.hideBackgroundImage) {
                lastAnimationTime = 0L;
                initBackground();
            }
        }

        float dim_offset = settings.getBrightnessOffset();
        if ((new_mode == 1) && (current_mode == 0)) {
            dim_offset += 0.1f;
        }
        dimScreen(screen_alpha_animation_duration, light_value, dim_offset);
    }

    private void setAlpha(View v, float alpha, int millis) {
        if (v == null) return;

        float oldValue = v.getAlpha();
        if (alpha != oldValue) {
            v.animate().setDuration(millis).alpha(alpha);
        }
    }

    public void restoreRingerMode() {
        if (AudioManage == null) {
            return;
        }
        if (settings.muteRinger) AudioManage.restoreRingerMode();
    }

    private void hideBatteryView(int millis) {
        if (batteryViewShallBeHidden()) {
            setAlpha(batteryIconView, 0.f, millis);
        }
    }

    private boolean batteryViewShallBeHidden() {
        if (!settings.showBattery) {
            return true;
        }
        return (!controlsVisible &&
                (!settings.persistentBatteryValueWhileCharging || !batteryIconView.shallBeVisible()));
    }

    public void showAlarmClock() {
        removeCallbacks(hideAlarmClock);
        handler.postDelayed(hideAlarmClock, 20000);
        controlsVisible = true;
        setAlpha(menuIcon, 1.f, 250);
        if (locked && settings.shallShowUnlockHint()) {
            if (unlockHint.getVisibility() != View.VISIBLE) {
                unlockHint.setVisibility(View.VISIBLE);
                updateUnlockHintPosition();
            }
            setAlpha(unlockHint, 1.f, 250);
            settings.updateLastUnlockHintShownTime();
        }
        setAlpha(notificationStatusBar, 1.f, 250);
        setAlpha(batteryIconView, 1.f, 250);
        setAlpha(bottomPanelLayout, 1.f, 250);
        bottomPanelLayout.postDelayed(this::moveClockOutOfTheWay, 400);
        setupAlarmClock();
        if (AlarmHandlerService.alarmIsRunning()) {
            blinkIfLocked();
        }
        dimScreen(0, last_ambient, settings.getBrightnessOffset());
    }

    public void onPowerConnected() {
        setupScreenAnimation();
        showAlarmClock();
        updateThemeOverlays();
    }

    public void onPowerDisconnected() {
        setupScreenAnimation();
        showAlarmClock();
        updateThemeOverlays();
    }

    public void updateThemeOverlays() {
        boolean isEligible = ThemePresetManager.isUserEligible(mContext);
        SharedPreferences prefs = ThemePresetManager.getPreferences(mContext);
        boolean animEnabled = isEligible && prefs.getBoolean("theme_animation_enabled", false);
        ParticleEffect particleEffect = ParticleEffect.fromPreference(
                prefs, "theme_particle_effect", ParticleEffect.SNOW
        );

        boolean snowEnabled = animEnabled && (particleEffect == ParticleEffect.SNOW);
        boolean starsEnabled = animEnabled && (particleEffect == ParticleEffect.GOLDEN_STARS);
        boolean animOnlyCharging = prefs.getBoolean("theme_animation_only_charging", false);

        if (!snowEnabled && !starsEnabled) {
            if (snowOverlayView != null) {
                snowOverlayView.setVisibility(View.GONE);
            }
            if (starsOverlayView != null) {
                starsOverlayView.setVisibility(View.GONE);
            }
            return;
        }

        if (snowEnabled) {
            if (snowOverlayView == null) {
                ViewStub stub = mainFrame.findViewById(R.id.snow_overlay_stub);
                if (stub != null) {
                    snowOverlayView = (SnowOverlayView) stub.inflate();
                }
            }
            if (snowOverlayView != null) {
                snowOverlayView.setVisibility(View.VISIBLE);
                snowOverlayView.setSnowEnabled(true);
            }
        } else {
            if (snowOverlayView != null) {
                snowOverlayView.setVisibility(View.GONE);
            }
        }

        if (starsEnabled) {
            if (starsOverlayView == null) {
                ViewStub stub = mainFrame.findViewById(R.id.stars_overlay_stub);
                if (stub != null) {
                    starsOverlayView = (PulsingStarsOverlayView) stub.inflate();
                }
            }
            if (starsOverlayView != null) {
                starsOverlayView.setVisibility(View.VISIBLE);
                String activePresetId = ThemePresetManager.getActivePresetId(mContext);
                ThemePreset preset = ThemePresetManager.getPreset(activePresetId);
                if (preset != null) {
                    starsOverlayView.setMaxYRatio(
                            preset.starMaxYRatio > 0 ? preset.starMaxYRatio : 0.75f
                    );
                    starsOverlayView.setStarSizeScale(
                            preset.starSizeScale > 0 ? preset.starSizeScale : 1.0f
                    );
                    starsOverlayView.setNumStars(preset.starCount > 0 ? preset.starCount : 25);
                } else {
                    starsOverlayView.setMaxYRatio(0.75f);
                    starsOverlayView.setStarSizeScale(1.0f);
                    starsOverlayView.setNumStars(25);
                }
                starsOverlayView.setStarsEnabled(true);
            }
        } else {
            if (starsOverlayView != null) {
                starsOverlayView.setVisibility(View.GONE);
            }
        }

        IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent batteryStatus = mContext.registerReceiver(null, filter);
        boolean isCharging = false;
        if (batteryStatus != null) {
            int status = batteryStatus.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                         status == BatteryManager.BATTERY_STATUS_FULL;
        }

        boolean pauseForBattery = animOnlyCharging && !isCharging;
        if (snowOverlayView != null) {
            snowOverlayView.setPausedByPowerSetting(pauseForBattery);
        }
        if (starsOverlayView != null) {
            starsOverlayView.setPausedByPowerSetting(pauseForBattery);
        }

        if (snowEnabled && snowOverlayView != null) {
            snowOverlayView.invalidate();
        }
        if (starsEnabled && starsOverlayView != null) {
            starsOverlayView.invalidate();
        }
    }

    private void blinkIfLocked() {
        handler.removeCallbacks(blink);
        if (locked && AlarmHandlerService.alarmIsRunning()) {
            handler.postDelayed(blink, 1000);
        } else {
            if (AlarmHandlerService.alarmIsRunning()) {
                alarmClock.activateAlarmUI();
            }
            blinkStateOn = false;
            setAlpha(menuIcon, 1.f, 0);
            setAlpha(unlockHint, 1.f, 0);
        }
    }

    private Configuration getConfiguration() {
        return mContext.getResources().getConfiguration();
    }

    private float getScaleFactor(Configuration config) {
        float s = settings.getScaleClock(config.orientation);
        float max = getMaxScaleFactor();
        if (Float.isNaN(s) || Float.isInfinite(s)) {
            s = -1.f;
        }
        if (s < 0.f) {
            s = getProposedScaleFactor(max);
            settings.setScaleClock(0.8f * max, config.orientation);
        }
        Log.d(TAG, String.format("getScaleFactor > %f %f", s, max));

        s = Math.min(s, max);
        if (Float.isNaN(s) || Float.isInfinite(s) || s <= 0.0f) {
            return 1.f;
        }
        if (s > 0.5f) {
            return s;
        }
        return 1.f;
    }

    private float getMaxScaleFactor() {
        int containerWidth = clockLayoutContainer != null ? clockLayoutContainer.getWidth() : 0;
        int containerHeight = clockLayoutContainer != null ? clockLayoutContainer.getHeight() : 0;
        int layoutWidth = clockLayout != null ? clockLayout.getWidth() : 0;
        int layoutHeight = clockLayout != null ? clockLayout.getHeight() : 0;

        Log.d(TAG, String.format("getMaxScaleFactor > container: %dx%d, layout: %dx%d",
                containerWidth, containerHeight,
                layoutWidth, layoutHeight));

        if (containerWidth <= 0 || containerHeight <= 0 || layoutWidth <= 0 || layoutHeight <= 0) {
            return 1.0f;
        }
        float factor_x = (float) containerWidth / layoutWidth;
        float factor_y = (float) containerHeight / layoutHeight;
        float max = Math.min(factor_x, factor_y);
        if (Float.isNaN(max) || Float.isInfinite(max) || max <= 0.0f) {
            return 1.0f;
        }
        return max;
    }

    private float getProposedScaleFactor(float maxScaleFactor) {
        return 0.8f * maxScaleFactor;
    }

    private void lockUI(boolean on) {
        bottomPanelLayout.setLocked(on);
        showAlarmClock();
        int resId = on ? R.drawable.ic_lock : R.drawable.ic_menu;
        menuIcon.setImageDrawable(ContextCompat.getDrawable(mContext, resId));
        if (on && settings.shallShowUnlockHint()) {
            unlockHint.setVisibility(View.VISIBLE);
            updateUnlockHintPosition();
            settings.updateLastUnlockHintShownTime();
        } else {
            unlockHint.setVisibility(View.GONE);
        }
        if (AlarmHandlerService.alarmIsRunning()) {
            blinkIfLocked();
        }
    }

    private void updateUnlockHintPosition() {
        menuIcon.post(
                () -> {
                    int[] location = new int[2];
                    menuIcon.getLocationInWindow(location);
                    unlockHint.setX(location[0] + menuIcon.getWidth());
                    unlockHint.setY(location[1] + menuIcon.getHeight());
                }
        );
    }

    public boolean onTouch(View view, MotionEvent e) {
        if (mScaleDetector != null && mScaleDetector.isInProgress()) {
            lastPointerCount = e.getPointerCount();
            return mScaleDetector.onTouchEvent(e);
        }

        int pointerCount = e.getPointerCount();
        if (!locked && pointerCount >= 3) {
            float currentX = 0f;
            float currentY = 0f;
            int count = 3;
            for (int i = 0; i < count; i++) {
                currentX += e.getX(i);
                currentY += e.getY(i);
            }
            currentX /= count;
            currentY /= count;

            int action = e.getActionMasked();
            if (lastPointerCount < 3 || action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                lastThreeFingerX = currentX;
                lastThreeFingerY = currentY;
            }

            if (action == MotionEvent.ACTION_MOVE) {
                float deltaX = currentX - lastThreeFingerX;
                float deltaY = currentY - lastThreeFingerY;
                lastThreeFingerX = currentX;
                lastThreeFingerY = currentY;

                if (Math.abs(deltaX) > Math.abs(deltaY) && Math.abs(deltaX) > 0.5f) {
                    if (clockLayoutContainer != null && brightnessProgress != null) {
                        Point size = Utility.getDisplaySize(mContext);
                        float dx = 2.0f * (deltaX / size.x);
                        float value = (mode == 0) ? settings.getNightModeBrightness() : settings.getBrightnessOffset();
                        value += dx;
                        value = to_range(value, -0.9f, 1.f);

                        removeCallbacks(hideBrightnessLevel);
                        removeCallbacks(hideBrightnessView);
                        setAlpha(brightnessProgress, 1.f, 0);
                        brightnessProgress.setVisibility(View.VISIBLE);

                        dimScreen(0, last_ambient, value);
                        if (mode != 0) {
                            settings.setBrightnessOffset(value);
                        } else {
                            settings.setNightModeBrightness(value);
                        }
                        setBrightnessProgress();

                        handler.postDelayed(hideBrightnessLevel, 1000);
                    }
                }
            }
            lastPointerCount = pointerCount;
            return true;
        } else {
            lastPointerCount = pointerCount;
        }

        lastTouchTime = System.currentTimeMillis();

        if (locked) {
            showAlarmClock();
            removeCallbacks(hideAlarmClock);
            handler.postDelayed(hideAlarmClock, 5000);

            // allow to snooze alarms in locked mode
            if (AlarmHandlerService.alarmIsRunning()) {
                alarmClock.snooze();
            }
        } else {
            mGestureDetector.onTouchEvent(e);
            if (mScaleDetector != null) {
                mScaleDetector.onTouchEvent(e);
            }
            if (shallMoveClock) {
                onTouchListenerClockLayout.onTouch(view, e);
            }
        }
        dimScreen(0, last_ambient, settings.getBrightnessOffset());
        return true;
    }

    private void checkForReviewRequest() {
        // ask only once
        if (settings.lastReviewRequestTime != 0L) return;

        long firstInstallTime = Utility.getFirstInstallTime(mContext);
        Log.i(TAG, "First install time: " + firstInstallTime);
        Calendar install_time = Calendar.getInstance();
        install_time.setTimeInMillis(firstInstallTime);

        Calendar twenty_days_ago = Calendar.getInstance();
        int hour = twenty_days_ago.get(Calendar.HOUR_OF_DAY);
        twenty_days_ago.add(Calendar.DATE, -20);

        if (install_time.before(twenty_days_ago) && hour >= 18) {
            sendReviewRequest();
            settings.setLastReviewRequestTime(Calendar.getInstance().getTimeInMillis());
        }
    }

    private void sendReviewRequest() {
        if (!settings.hasPermission(Manifest.permission.POST_NOTIFICATIONS)) {
            return;
        }
        final Uri uri = Uri.parse("market://details?id=" + mContext.getPackageName());
        final Intent intent = new Intent(Intent.ACTION_VIEW, uri);
        if (!mContext.getPackageManager().queryIntentActivities(intent, 0).isEmpty()) {
            PendingIntent pIntent = Utility.getImmutableActivity(mContext, 0, intent);

            // build notification
            NotificationCompat.Builder note =
                    Utility.buildNotification(mContext, Config.NOTIFICATION_CHANNEL_ID_DEVMSG)
                            .setContentTitle(mContext.getString(R.string.app_name))
                            .setContentText(mContext.getString(R.string.review_request))
                            .setSmallIcon(R.drawable.ic_clock)
                            .setContentIntent(pIntent)
                            .setAutoCancel(true)
                            .setDefaults(0);

            Notification n = note.build();

            NotificationManager notificationManager =
                    (NotificationManager) mContext.getSystemService(Context.NOTIFICATION_SERVICE);

            notificationManager.notify(0, n);

        }
        /* else handle your error case: the device has no way to handle market URLs */

    }



    public void onEvent(OnNewLightSensorValue event) {
        Log.i(TAG, "onEvent(OnNewLightSensorValue) = " + event.value);
        last_ambient = event.value;
        dimScreen(screen_alpha_animation_duration, last_ambient, settings.getBrightnessOffset());
    }

    public void onEvent(OnLightSensorValueTimeout event) {
        Log.i(TAG, "onEvent(OnLightSensorValueTimeout) = " + event.value);
        last_ambient = (event.value >= 0.f) ? event.value : settings.minIlluminance;
        dimScreen(screen_alpha_animation_duration, last_ambient, settings.getBrightnessOffset());
    }

    private Bitmap imageFilter(Bitmap bitmap) {
        if ((settings.background_filter == 1) || (settings.getBackgroundMode() != Settings.BACKGROUND_SLIDESHOW)) {
            return bitmap;
        }

        switch (settings.background_filter) {
            case 2:
                return Graphics.desaturate(bitmap);
            case 3:
                return Graphics.sepia(bitmap);
            case 4:
                return Graphics.invert(bitmap);
            case 5:
                return Graphics.contrast(bitmap);
            case 6:
                return Graphics.sketch(bitmap);
            case 7:
                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S) {
                    // blur has been migrated away from renderscript
                    // older android versions no longer support blurring the image
                    return bitmap;
                }
        }

        return bitmap.copy(Bitmap.Config.ARGB_8888, true);
    }

    private void getExifInformation(File file) {
        backgroundExecutor.execute(() -> { //background thread
            Boolean success = exifView.getExifView(mContext, file, getSecondaryColor());
            handler.post(() -> { //like onPostExecute()
                if (success) {
                    exifLayoutContainer.setVisibility(View.VISIBLE);
                } else {
                    exifLayoutContainer.setVisibility(View.GONE);
                }
            });
        });
    }

    public void weatherDataUpdated(Context context) {
        Log.d(TAG, "weatherDataUpdated");
        WeatherEntry entry = settings.getWeatherEntry();
        clockLayout.update(entry, false);
        updatePollenExposure(entry);
        ClockWidgetProvider.updateAllWidgets(context);
    }

    private void preloadImage(File file) {
        if (file == null) {
            return;
        }
        backgroundExecutor.execute(() -> {
            Bitmap result = null;
            if (files != null && !files.isEmpty()) {
                result = imageFilter(rescaleBackgroundImage(loadImageFromPath(file)));
            }
            Bitmap finalResult = result;
            handler.post(() -> preloadBackgroundImage = finalResult);
        });
    }


}
