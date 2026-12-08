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
 * MERCHANTABILITY and FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.firebirdberlin.nightdream.ui;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;
import android.util.AttributeSet;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.view.ContextThemeWrapper;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.core.app.ActivityCompat;
import androidx.databinding.DataBindingUtil;
import androidx.vectordrawable.graphics.drawable.ArgbEvaluator;

import com.firebirdberlin.nightdream.CustomAnalogClock;
import com.firebirdberlin.nightdream.CustomDigitalClock;
import com.firebirdberlin.nightdream.Graphics;
import com.firebirdberlin.nightdream.R;
import com.firebirdberlin.nightdream.Settings;
import com.firebirdberlin.nightdream.Utility;
import com.firebirdberlin.nightdream.databinding.NotificationMediacontrolBinding;
import com.firebirdberlin.nightdream.events.AppEventBus;
import com.firebirdberlin.nightdream.events.OnCalendarEventsLoadedEvent;
import com.firebirdberlin.nightdream.MNotificationListener;
import com.firebirdberlin.nightdream.models.AnalogClockConfig;
import com.firebirdberlin.nightdream.models.FontCache;
import com.firebirdberlin.nightdream.util.CalendarEventLoader;
import com.firebirdberlin.openweathermapapi.models.WeatherEntry;
import com.google.android.flexbox.FlexboxLayout;
import com.kizitonwose.calendar.core.CalendarDay;
import com.kizitonwose.calendar.view.CalendarView;
import com.kizitonwose.calendar.view.MonthDayBinder;
import com.kizitonwose.calendar.view.MonthHeaderFooterBinder;
import com.kizitonwose.calendar.view.ViewContainer;
import com.kizitonwose.calendar.core.CalendarMonth;
import com.kizitonwose.calendar.core.DayPosition;
import java.time.YearMonth;
import java.time.LocalDate;
import java.time.DayOfWeek;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.WeekFields;
import java.util.Locale;


import java.util.HashSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ClockLayout extends LinearLayout { // Implement OnDateSelectedListener
    public static final int LAYOUT_ID_DIGITAL = 0;
    public static final int LAYOUT_ID_ANALOG = 1;
    public static final int LAYOUT_ID_ANALOG2 = 2;
    public static final int LAYOUT_ID_ANALOG3 = 3;
    public static final int LAYOUT_ID_ANALOG4 = 4;
    public static final int LAYOUT_ID_DIGITAL_FLIP = 5;
    public static final int LAYOUT_ID_CALENDAR = 6;
    public static final int LAYOUT_ID_DIGITAL2 = 7;
    public static final int LAYOUT_ID_DIGITAL3 = 8;
    public static final int LAYOUT_ID_DIGITAL_ANIMATED = 9;
    private static final String TAG = ClockLayout.class.getSimpleName();
    private final WeatherLayout[] weatherLayouts = {null, null, null};
    private final Context context;
    private int layoutId = LAYOUT_ID_DIGITAL;
    private CustomDigitalClock clock = null;
    private CalendarView calendarView = null;
    private HashSet<LocalDate> calendarOneTimeEvents = new HashSet<>();
    private HashSet<LocalDate> calendarRecurringEvents = new HashSet<>();
    private static final ExecutorService eventLoaderExecutor = Executors.newSingleThreadExecutor();
    private AutoAdjustTextView clock_ampm = null;
    private CustomAnalogClock analog_clock = null;
    private AutoAdjustTextView date = null;
    private WeatherLayout weatherLayout = null;
    private FlexboxLayout notificationLayout = null;
    private ConstraintLayout mediaStyleLayout = null;
    private ConstraintLayout pollenLayout = null;
    private View divider = null;
    private boolean showDivider = true;
    private boolean showWeather = false;
    private boolean showCalendarEvents = false;
    private boolean mirrorText = false;
    private boolean showNotifications = true;
    private int weatherIconSizeFactor = 3;
    private int oldPrimaryColor = 0;
    private int primaryColor = 0; // Add primaryColor field
    private int dateInvisibilityMethod = GONE;
    private int backgroundTransparency = 100;
    private int lastParentWidth = 0;
    private Configuration lastConfiguration = null;

    public ClockLayout(Context context) {
        super(context);
        this.context = context;
    }

    public ClockLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
        this.context = context;
    }

    public void setBackgroundTransparency(int backgroundTransparency) {
        this.backgroundTransparency = backgroundTransparency;
    }

    private void init() {
        if (getChildCount() > 0) {
            removeAllViews();
        }
        dateInvisibilityMethod = (layoutId == LAYOUT_ID_DIGITAL2) ? INVISIBLE : GONE;
        ContextThemeWrapper ctxThemeWrapper = new ContextThemeWrapper(context, R.style.ActivityTheme);
        LayoutInflater inflater = LayoutInflater.from(ctxThemeWrapper);
        View child;
        if (layoutId == LAYOUT_ID_DIGITAL) {
            child = inflater.inflate(R.layout.clock_layout, null);
        } else if (layoutId == LAYOUT_ID_DIGITAL2) {
            child = inflater.inflate(R.layout.clock_layout_digital2, null);
        } else if (layoutId == LAYOUT_ID_DIGITAL3) {
            child = inflater.inflate(R.layout.clock_layout_digital3, null);
        } else if (layoutId == LAYOUT_ID_DIGITAL_FLIP) {
            child = inflater.inflate(R.layout.clock_layout_digital_flip, null);
        } else if (layoutId == LAYOUT_ID_DIGITAL_ANIMATED) {
            child = inflater.inflate(R.layout.clock_layout_anim, null);
        } else if (layoutId == LAYOUT_ID_CALENDAR) {
            child = inflater.inflate(R.layout.clock_layout_calendar, null);
        } else if (layoutId == LAYOUT_ID_ANALOG) {
            child = inflater.inflate(R.layout.analog_clock_layout, null);
        } else {
            child = inflater.inflate(R.layout.analog_clock_layout_4, null);
        }
        if (child != null) {
            addView(child);
        }
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {

        //return true;
        return false;
    }

    public void setLayout(int layoutId) {
        this.layoutId = layoutId;
        init();
        onFinishInflate();
    }

    private final java.util.function.Consumer<Object> eventListener = event -> {
        if (event instanceof OnCalendarEventsLoadedEvent) {
            post(this::loadCalendarEvents);
        }
    };

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (layoutId == LAYOUT_ID_CALENDAR) {
            AppEventBus.addListener(eventListener);
            loadCalendarEvents();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (layoutId == LAYOUT_ID_CALENDAR) {
            AppEventBus.removeListener(eventListener);
        }
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        Log.v(TAG, "onFinishInflate");
        calendarView = findViewById(R.id.calendarView);
        clock = findViewById(R.id.clock);
        clock_ampm = findViewById(R.id.clock_ampm);
        date = findViewById(R.id.date);
        weatherLayout = findViewById(R.id.weatherLayout);
        weatherLayouts[0] = weatherLayout;
        weatherLayouts[1] = findViewById(R.id.weatherLayout2);
        weatherLayouts[2] = findViewById(R.id.weatherLayout3);

        divider = findViewById(R.id.divider);
        analog_clock = findViewById(R.id.analog_clock);
        notificationLayout = findViewById(R.id.notificationbar);
        mediaStyleLayout = findViewById(R.id.notification_mediacontrol_bar);
        pollenLayout = findViewById(R.id.pollen_container);

        if (calendarView != null) {
            calendarView.setDayBinder(new MonthDayBinder<DayViewContainer>() {
                @NonNull
                @Override
                public DayViewContainer create(@NonNull View view) {
                    return new DayViewContainer(view);
                }

                @Override
                public void bind(@NonNull DayViewContainer container, @NonNull CalendarDay data) {
                    LocalDate date = data.getDate();
                    container.textView.setText(String.valueOf(date.getDayOfMonth()));
                    
                    if (data.getPosition() == DayPosition.MonthDate) {
                        if (date.equals(LocalDate.now())) {
                            container.textView.setTextColor(primaryColor);
                        } else {
                            container.textView.setTextColor(Color.WHITE);
                        }
                        
                        if (calendarOneTimeEvents.contains(date)) {
                            container.eventIndicator.setVisibility(VISIBLE);
                            container.eventIndicator.setBackgroundColor(primaryColor);
                        } else if (calendarRecurringEvents.contains(date)) {
                            container.eventIndicator.setVisibility(VISIBLE);
                            container.eventIndicator.setBackgroundColor(Color.WHITE);
                        } else {
                            container.eventIndicator.setVisibility(INVISIBLE);
                        }
                    } else {
                        container.textView.setTextColor(Color.GRAY);
                        container.eventIndicator.setVisibility(INVISIBLE);
                    }

                    container.getView().setOnLongClickListener(v -> {
                        handleDateLongClick(date);
                        return true;
                    });
                }
            });

            calendarView.setMonthHeaderBinder(new MonthHeaderFooterBinder<MonthViewContainer>() {
                @NonNull
                @Override
                public MonthViewContainer create(@NonNull View view) {
                    return new MonthViewContainer(view);
                }

                @Override
                public void bind(@NonNull MonthViewContainer container, @NonNull CalendarMonth month) {
                    if (container.titlesContainer.getTag() == null) {
                        container.titlesContainer.setTag(month.getYearMonth());
                        TextStyle shortStyle = TextStyle.SHORT;
                        Locale locale = Locale.getDefault();
                        DayOfWeek[] daysOfWeek = {DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY};
                        
                        for (int i = 0; i < container.titlesContainer.getChildCount(); i++) {
                            TextView tv = (TextView) container.titlesContainer.getChildAt(i);
                            if (i < daysOfWeek.length) {
                                tv.setText(daysOfWeek[i].getDisplayName(shortStyle, locale));
                            }
                        }
                    }
                    
                    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault());
                    container.textView.setText(month.getYearMonth().format(formatter));
                }
            });

            YearMonth currentMonth = YearMonth.now();
            YearMonth startMonth = currentMonth.minusMonths(3);
            YearMonth endMonth = currentMonth.plusMonths(12);
            DayOfWeek firstDayOfWeek = WeekFields.of(Locale.getDefault()).getFirstDayOfWeek();
            calendarView.setup(startMonth, endMonth, firstDayOfWeek);
            calendarView.scrollToMonth(currentMonth);

            loadCalendarEvents();
        }
    }

    public void setWeatherIconSizeFactor(int weatherIconSizeFactor) {
        this.weatherIconSizeFactor = weatherIconSizeFactor;
    }

    public void setTypeface(Typeface typeface) {
        if (clock != null) {
            clock.setTypeface(typeface);
        }

        if (clock_ampm != null) {
            clock_ampm.setTypeface(typeface);
        }

        if (
                typeface != null
                        && !typeface.equals(FontCache.get(context, "fonts/dseg14classic.ttf"))
                        && !typeface.equals(FontCache.get(context, "fonts/7_segment_digital.ttf"))
        ) {
            if (date != null) {
                date.setTypeface(typeface);
            }
            for (WeatherLayout layout : weatherLayouts) {
                if (layout != null) {
                    layout.setTypeface(typeface);
                }
            }
        }
    }

    @SuppressLint("RestrictedApi")
    public void setPrimaryColor(
            int color, final int glowRadius, final int glowColor, final int textureId,
            boolean animated
    ) {
        if (animated) {
            ValueAnimator anim = new ValueAnimator();
            anim.setIntValues(oldPrimaryColor, color);
            anim.setEvaluator(new ArgbEvaluator());
            oldPrimaryColor = color;
            anim.addUpdateListener(valueAnimator -> {
                Integer animatedColor = (Integer) valueAnimator.getAnimatedValue();
                if (animatedColor == null) return;
                setPrimaryColor(animatedColor);
            });
            anim.setDuration(1000);
            anim.start();
        } else {
            setPrimaryColor(color);
        }

        applyTexture(clock, glowRadius, glowColor, textureId);
        applyTexture(clock_ampm, glowRadius, glowColor, textureId);
    }
    public void setColorHours(int color) {
        if (clock != null) {
            clock.setHourColor(color);
        }
    }
    public void setColorMinutes(int color) {
        if (clock != null) {
            clock.setMinuteColor(color);
        }
    }
    public void setColorSeconds(int color) {
        if (clock != null) {
            clock.setSecondColor(color);
        }
    }
    public void setPrimaryColor(int color) {
        this.primaryColor = color;
        if (clock != null) {
            clock.setTextColor(color);
        }
        if (clock_ampm != null) {
            clock_ampm.setTextColor(color);
        }
        if (analog_clock != null) {
            analog_clock.setPrimaryColor(color);
        }

        if (layoutId == LAYOUT_ID_DIGITAL_FLIP) {
            CustomDigitalFlipClock layout = findViewById(R.id.time_layout);
            layout.setPrimaryColor(color);
        }
        if (layoutId == LAYOUT_ID_DIGITAL_ANIMATED) {
            CustomDigitalAnimClock layout = findViewById(R.id.time_layout);
            layout.setPrimaryColor(color);
        }
        if (calendarView != null) {
            calendarView.notifyCalendarChanged();
        }
    }

    void applyTexture(TextView view, int glowRadius, int glowColor, int resId) {
        if (view == null) {
            return;
        }
        try {
            view.setShadowLayer(glowRadius, 0, 0, glowColor);
            if (resId == Settings.TEXTURE_RES_ID_RAINBOW) {
                view.post(() -> applyRainbowShader(view));
            }
            else if (resId == Settings.TEXTURE_RES_ID_PRIDE) {
                view.post(() -> applyPrideShader(view, false));
            }
            else if (resId == Settings.TEXTURE_RES_ID_PROGRESS_PRIDE) {
                view.post(() -> applyPrideShader(view, true));
            } else if (resId > 0) {
                Bitmap bitmap = BitmapFactory.decodeResource(getResources(), resId);
                BitmapShader shader = new BitmapShader(bitmap, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
                view.getPaint().setShader(shader);
            } else {
                view.getPaint().setShader(null);
            }
        } catch (OutOfMemoryError e) {
            view.getPaint().setShader(null);
        }
        //view.setLayerType((glowRadius > 24) ? LAYER_TYPE_SOFTWARE : LAYER_TYPE_HARDWARE, null);
        view.setLayerType(LAYER_TYPE_SOFTWARE, null);
    }

    private void applyRainbowShader(TextView view) {
//        int width = Math.max(view.getWidth(), 500);
//        int height = Math.max(view.getHeight(), 200);
        int width = view.getWidth();
        int height = view.getHeight();

        if (width <= 0 || height <= 0) {
            return;
        }
        LinearGradient rainbowShader = new LinearGradient(
            0, 0, width, height,
            Settings.RAINBOW_COLORS,
            null,
            Shader.TileMode.CLAMP
        );
        view.getPaint().setShader(rainbowShader);
    }

    private static class ShaderCache {
        String text;
        int width;
        int height;
        boolean showChevron;
        int resId;
        BitmapShader shader;
    }

    private void applyPrideShader(TextView view, boolean showChevron) {
        Paint paint = view.getPaint();

        int width = view.getWidth();
        int height = view.getHeight();

        if (width <= 0 || height <= 0) {
            return;
        }

        String text = view.getText().toString();

        if (text.isEmpty()) {
            return;
        }

        // Actual bounds of the glyphs relative to the baseline.
        Rect bounds = new Rect();
        paint.getTextBounds(
                text,
                0,
                text.length(),
                bounds
        );

        int textWidth = Math.max(1, bounds.width());
        int textHeight = Math.max(1, bounds.height());
        int resId = showChevron ? Settings.TEXTURE_RES_ID_PROGRESS_PRIDE : Settings.TEXTURE_RES_ID_PRIDE;

        ShaderCache cache = (ShaderCache) view.getTag();
        BitmapShader shader;

        if (cache != null &&
                cache.text != null &&
                cache.text.equals(text) &&
                cache.width == textWidth &&
                cache.height == textHeight &&
                cache.showChevron == showChevron &&
                cache.resId == resId &&
                cache.shader != null) {
            shader = cache.shader;
        } else {
            Bitmap bitmap = Bitmap.createBitmap(
                    textWidth,
                    textHeight,
                    Bitmap.Config.ARGB_8888
            );

            Canvas canvas = new Canvas(bitmap);
            Paint shaderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

            // Rainbow background
            float stripeHeight = textHeight / 6.0f;

            for (int i = 0; i < Settings.PRIDE_RAINBOW_COLORS.length; i++) {
                shaderPaint.setColor(Settings.PRIDE_RAINBOW_COLORS[i]);

                canvas.drawRect(
                        0,
                        i * stripeHeight,
                        textWidth,
                        (i + 1) * stripeHeight,
                        shaderPaint
                );
            }

            if (showChevron) {
                // Progress Pride chevron
                float whiteApexX = textHeight / 2.0f;
                float stripeWidth = textHeight / 10.0f;

                Path chevron = new Path();

                for (int i = 0; i < Settings.PROGRESS_PRIDE_COLORS.length; i++) {
                    shaderPaint.setColor(
                            Settings.PROGRESS_PRIDE_COLORS[i]
                    );

                    chevron.reset();

                    if (i == 0) {
                        // White triangle at the left edge
                        chevron.moveTo(0, 0);
                        chevron.lineTo(
                                whiteApexX,
                                textHeight / 2.0f
                        );
                        chevron.lineTo(0, textHeight);
                        chevron.close();
                    } else {
                        // V-shaped chevron stripes (Pink, Light Blue, Brown, Black)
                        float x = (i - 1) * stripeWidth;

                        chevron.moveTo(x, 0);
                        chevron.lineTo(x + stripeWidth, 0);
                        chevron.lineTo(
                                whiteApexX + x + stripeWidth,
                                textHeight / 2.0f
                        );
                        chevron.lineTo(x + stripeWidth, textHeight);
                        chevron.lineTo(x, textHeight);
                        chevron.lineTo(
                                whiteApexX + x,
                                textHeight / 2.0f
                        );
                        chevron.close();
                    }

                    canvas.drawPath(chevron, shaderPaint);
                }
            }

            shader = new BitmapShader(
                    bitmap,
                    Shader.TileMode.CLAMP,
                    Shader.TileMode.CLAMP
            );

            cache = new ShaderCache();
            cache.text = text;
            cache.width = textWidth;
            cache.height = textHeight;
            cache.showChevron = showChevron;
            cache.resId = resId;
            cache.shader = shader;
            view.setTag(cache);
        }

        // Move the shader from bitmap coordinates to
        // the actual position of the glyphs.
        Matrix matrix = new Matrix();

        float shaderX = bounds.left;
        float shaderY = view.getBaseline() + bounds.top;

        matrix.setTranslate(shaderX, shaderY);
        shader.setLocalMatrix(matrix);

        paint.setShader(shader);
    }

    private int secondaryColor = 0;
    public void setSecondaryColor(int color) {
        this.secondaryColor = color;
        if (date != null) {
            date.setTextColor(color);
        }
        for (WeatherLayout layout : weatherLayouts) {
            if (layout != null) {
                layout.setColor(color);
            }
        }
        if (divider != null) {
            divider.setBackgroundColor(color);
        } else {
            View v = findViewWithTag("divider");
            if (v != null) {
                v.setBackgroundColor(color);
            }
        }

        if (analog_clock != null) {
            analog_clock.setSecondaryColor(color);
        }

        if (layoutId == LAYOUT_ID_DIGITAL_FLIP) {
            CustomDigitalFlipClock layout = findViewById(R.id.time_layout);
            layout.setSecondaryColor(color);
        }

        if (mediaStyleLayout != null) {
            View boundView = mediaStyleLayout.getChildAt(0);
            NotificationMediacontrolBinding mediaControlLayoutBinding = DataBindingUtil.getBinding(boundView);

            if (mediaControlLayoutBinding != null) {
                mediaControlLayoutBinding.getModel().setColor(color);
                mediaControlLayoutBinding.invalidateAll();
            }
        }

        Utility.colorizeView(calendarView, color, PorterDuff.Mode.MULTIPLY);
        Utility.colorizeView(notificationLayout, color);
    }

    public void setTemperature(boolean on, boolean withApparentTemperature, int unit) {
        for (WeatherLayout layout : weatherLayouts) {
            if (layout != null) {
                layout.setTemperature(on, withApparentTemperature, unit);
            }
        }
    }

    public void setWindSpeed(boolean on, int unit, int windDirectionIconMode) {
        for (WeatherLayout layout : weatherLayouts) {
            if (layout != null) {
                layout.setWindSpeed(on, unit, windDirectionIconMode);
            }
        }
    }

    public void setWeatherLocation(boolean on) {
        for (WeatherLayout layout : weatherLayouts) {
            if (layout != null) {
                layout.setLocation(on);
            }
        }
    }

    public void setWeatherIconMode(int weatherIconMode) {
        for (WeatherLayout layout : weatherLayouts) {
            if (layout != null) {
                layout.setWeatherIconMode(weatherIconMode);
            }
        }
    }

    public void setShowDivider(boolean on) {
        this.showDivider = on;
    }

    public void setMirrorText(boolean on) {
        this.mirrorText = on;
    }

    public void showDate(boolean on) {
        if (date != null) {
            date.setVisibility((on) ? View.VISIBLE : dateInvisibilityMethod);
        }
        toggleDivider();
    }

    public void showCalendarEvents(boolean on) {
        this.showCalendarEvents = on;
        if (on && layoutId == LAYOUT_ID_CALENDAR) {
            loadCalendarEvents();
        }
    }

    public void showWeather(boolean on) {
        this.showWeather = on;
        for (WeatherLayout layout : weatherLayouts) {
            if (layout != null) {
                layout.setVisibility((on) ? View.VISIBLE : View.GONE);
            }
        }
        toggleDivider();
    }


    public void showPollenExposure(boolean on) {
        Log.d(TAG, "showPollenExposure(" + on + ");");
        if (pollenLayout != null) {
            pollenLayout.setVisibility((on) ? View.VISIBLE : GONE);
        }
    }
    public void showMediaStyleLayout(boolean on) {
        Log.d(TAG, "showMediaStyleLayout(" + on + ");");
        if (mediaStyleLayout != null) {
            boolean show = on && mediaStyleLayout.getChildCount() > 0;
            mediaStyleLayout.setVisibility(show ? View.VISIBLE : GONE);
        }
    }

    public void setShowNotifications(boolean on) {
        showNotifications = on;
    }

    private void toggleDivider() {
        setupBackground(null);
    }

    public void setupBackground(Drawable backgroundDrawable) {
        boolean shallHide = (
                date != null && date.getVisibility() != VISIBLE
                        && weatherLayout.getVisibility() != VISIBLE
        );
        if (divider != null) {
            divider.setVisibility(!showDivider || shallHide ? INVISIBLE : VISIBLE);
        }

        if (backgroundDrawable != null) {
            setBackground(backgroundDrawable);
            return;
        }

        if (shallHide) {
            setBackgroundColor(Color.parseColor("#00000000"));
        } else {
            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(30);
//            if (layoutId == LAYOUT_ID_ANALOG) {
//                shape.setShape(GradientDrawable.OVAL);
//            } else {
//                shape.setCornerRadius(30);
//            }
            int color = Color.parseColor("#44000000");
            color = Graphics.setColorWithAlpha(color, backgroundTransparency);
            shape.setColor(color);
            setBackground(shape);
        }
    }

    public void updateLayout() {
        if (lastParentWidth > 0 && lastConfiguration != null) {
            updateLayout(lastParentWidth, lastConfiguration);
        } else {
            requestLayout();
        }
    }

    public void updateLayout(int parentWidth, Configuration config) {
        updateLayout(parentWidth, -1, config, false);
    }

    public void updateLayoutForWidget(int parentWidth, int parentHeight, Configuration config) {
        updateLayout(parentWidth, parentHeight, config, true);
    }

    private void updateLayout(
            int parentWidth, int parentHeight, Configuration config, boolean displayInWidget
    ) {
        lastParentWidth = parentWidth;
        if (config != null) {
            lastConfiguration = config;
        }
        Log.d(TAG, "updateLayout() | layoutId=" + layoutId);
        if (notificationLayout != null) {
            notificationLayout.setVisibility(
                    MNotificationListener.running
                            && showNotifications
                            && !Settings.useNotificationStatusBar(context)
                            ? VISIBLE : GONE
            );
        }

        final float minFontSize = 8.f; // in sp
        if (layoutId == LAYOUT_ID_DIGITAL) {
            setSize(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            if (displayInWidget) {
                updateDigitalClockInWidget(parentWidth, parentHeight);
            } else {
                updateDigitalClock(config, parentWidth);
            }
        } else if (layoutId == LAYOUT_ID_DIGITAL2) {
            setSize(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            updateDigitalClock2(parentWidth);
        } else if (layoutId == LAYOUT_ID_DIGITAL3) {
            updateDigitalClock3(displayInWidget, parentWidth);
        } else if (layoutId == LAYOUT_ID_CALENDAR) {
            updateDigitalClockCalendar(displayInWidget, parentWidth, parentHeight, minFontSize);
        } else if (layoutId == LAYOUT_ID_DIGITAL_FLIP) {
            updateDigitalFlipClock(parentWidth);
        } else if (layoutId == LAYOUT_ID_DIGITAL_ANIMATED) {
            updateDigitalFlipClock(parentWidth);
        } else if (layoutId == LAYOUT_ID_ANALOG) {
            setupLayoutAnalog(parentWidth, parentHeight, config, displayInWidget);
        } else {
            setupLayoutAnalog2(parentWidth, parentHeight, config, displayInWidget);
        }

        if (clock != null) {
            Settings settings = new Settings(context);
            ((CustomDigitalClock) clock).setSecondsMode(settings.getSecondsMode(layoutId));
        }

        if (date != null) {
            date.invalidate();
        }
        if (clock != null) {
            clock.invalidate();
        }
    }


    void updateDigitalClock(final Configuration config, int parentWidth) {
        final float minFontSize = 8.f; // in sp
        float widthFactorClock;
        float maxFontSizeClock = 100.f;
        float widthFactor;
        float maxFontSize;

        switch (config.orientation) {
            case Configuration.ORIENTATION_LANDSCAPE:
                widthFactorClock = 0.3f;
                widthFactor = 0.5f;
                maxFontSize = 20.f;
                break;
            case Configuration.ORIENTATION_PORTRAIT:
            default:
                widthFactorClock = 0.6f;
                widthFactor = 0.8f;
                maxFontSize = 25.f;
                break;
        }
        if (clock != null) {
            clock.setMaxWidth((int) (widthFactorClock * parentWidth));
            clock.setMaxFontSizesInSp(minFontSize, maxFontSizeClock);
        }
        if (date != null) {
            date.setMaxWidth((int) (widthFactor * parentWidth));
            date.setMaxFontSizesInSp(minFontSize, maxFontSize);
        }

        for (WeatherLayout layout : weatherLayouts) {
            if (layout != null) {
                layout.setMaxWidth((int) (widthFactor * parentWidth));
                layout.setMaxFontSizesInSp(minFontSize, maxFontSize);
                layout.update();
            }
        }
    }

    void updateDigitalClock2(int parentWidth) {
        final float minFontSize = 12.f; // in sp
        float widthFactorClock = 0.25f;
        float maxFontSizeClock = 100.f;
        float widthFactor = 0.15f;
        float maxFontSize = 20.f;

        if (clock != null) {
            clock.setMaxWidth((int) (widthFactorClock * parentWidth));
            clock.setMaxFontSizesInSp(minFontSize, maxFontSizeClock);
        }
        int dateTextSize = -1;
        if (date != null) {
            date.setMaxWidth((int) (widthFactorClock * parentWidth));
            date.setMaxFontSizesInSp(minFontSize, maxFontSize);
            dateTextSize = (int) date.getTextSize();
        }

        int iconHeight = -1;
        for (WeatherLayout layout : weatherLayouts) {
            if (layout == null) continue;
            layout.setMaxWidth((int) (widthFactor * parentWidth));
            layout.setIconSizeFactor(weatherIconSizeFactor);
            if (dateTextSize > 0) {
                layout.setTypeface(date.getTypeface());
                layout.setTextSizePx(dateTextSize);
            } else {
                int sizePx = Utility.spToPx(context, maxFontSize);
                layout.setTextSizePx(sizePx);
            }
            if (iconHeight < 0) {
                iconHeight = layout.getIconHeight();
            } else {
                layout.setIconHeight(iconHeight);
            }
            layout.update();
        }
    }

    void updateDigitalClock3(final boolean displayInWidget, int parentWidth) {
        float maxWidth = displayInWidget ? 0.4f * parentWidth : 0.25f * parentWidth;

        float sizeFactor = displayInWidget ? 1.f : 0.6f;
        setSize(
                showWeather ? (int) (sizeFactor * parentWidth) : LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT
        );

        {
            View v = findViewById(R.id.weather_container);
            v.getLayoutParams().width = showWeather ? (int) maxWidth : 0;
            v.requestLayout();
            View divider = findViewWithTag("divider");
            divider.setVisibility(showWeather ? View.VISIBLE : View.GONE);
        }

        LinearLayout timeLayout = findViewById(R.id.time_layout);
        if (timeLayout != null) {
            ConstraintLayout.LayoutParams params = (ConstraintLayout.LayoutParams) timeLayout.getLayoutParams();
            if (!showWeather) {
                // Center time_layout in parent
                params.width = LayoutParams.MATCH_PARENT;
                params.leftToLeft = ConstraintLayout.LayoutParams.PARENT_ID;
                params.rightToRight = ConstraintLayout.LayoutParams.PARENT_ID;
                params.rightToLeft = ConstraintLayout.LayoutParams.UNSET; // Remove constraint to divider2
                params.horizontalChainStyle = 0; // CHAIN_NONE
            } else {
                // Restore original constraints
                params.width = 0; // Match constraint (0dp)
                params.leftToLeft = ConstraintLayout.LayoutParams.PARENT_ID;
                params.rightToLeft = R.id.divider2;
                params.rightToRight = ConstraintLayout.LayoutParams.UNSET;
                params.horizontalChainStyle = ConstraintLayout.LayoutParams.CHAIN_SPREAD; // Restore spread chain style
            }
            timeLayout.setLayoutParams(params);
        }

        if (clock != null) {
            clock.setMaxWidth((int) maxWidth);
            clock.setMaxFontSizesInSp(8.f, 50.f);
            clock.invalidate();
        }
        if (date != null) {
            date.setMaxWidth((int) maxWidth);
            date.setMaxFontSizesInSp(6.f, 20.f);
            date.invalidate();
        }

        float clockTextSize = (float) Utility.pixelsToDp(
                context,
                clock != null ? clock.getTextSize() : 24.f
        );
        if (weatherLayout != null) {
            weatherLayout.setMaxWidth((int) (maxWidth));
            weatherLayout.setMaxHeight((Utility.getHeightOfView(clock)));
            weatherLayout.setMaxFontSizesInSp(10.f, clockTextSize/2);
            weatherLayout.update();
        }


        if (weatherLayout != null) {
            AutoAdjustTextView v = findViewById(R.id.weatherLocationText);
            v.setTextColor(this.secondaryColor);
            v.setVisibility(showWeather ? View.VISIBLE : View.GONE);
            v.setMaxWidth((int) maxWidth);
            v.setMaxFontSizesInSp(10.f, 16.f);
            v.setText(weatherLayout.getLocationText());
        }

        requestLayout();
    }

    void updateDigitalClockInWidget(int parentWidth, int parentHeight) {
        setPadding(15, 15, 15, 15);
        setScaleX(1.0f);
        setScaleY(1.0f);

        ViewGroup.LayoutParams layoutParams = getLayoutParams();
        if (layoutParams != null) {
            layoutParams.width = parentWidth;
            setLayoutParams(layoutParams);
        }

        //ignore orientation, 100% width, so it fills whole space of the widget area
        if (clock != null) {
            clock.setPadding(0, 0, 0, 0);
            clock.setMaxWidth((int) (0.8 * parentWidth));
            clock.setMaxHeight((int) (0.35 * parentHeight));
            clock.setMaxFontSizesInSp(6.f, 300.f);
            clock.invalidate(); // must invalidate to get correct getHeightOfView below
        }
        if (clock_ampm != null) {
            clock_ampm.setPadding(0, 0, 0, 0);
            clock_ampm.setMaxWidth((int) (0.1 * parentWidth));
            clock_ampm.setMaxHeight((int) (0.35 * parentHeight));
            clock_ampm.setMaxFontSizesInSp(6.f, 30.f);
            clock_ampm.invalidate(); // must invalidate to get correct getHeightOfView below
        }
        if (date != null && date.getVisibility() == VISIBLE) {
            date.setMaxWidth((int) (0.9 * parentWidth));
            date.setMaxHeight(parentHeight / 5);
            date.setMaxFontSizesInSp(6.f, 20.f);
            date.invalidate(); // must invalidate to get correct getHeightOfView below
        }
        float fontSize = -1;
        for (WeatherLayout layout : weatherLayouts) {
            if (layout != null && layout.getVisibility() == VISIBLE) {
                if (fontSize == -1) {
                    layout.setMaxWidth((int) (0.9 * parentWidth));
                    layout.setMaxFontSizesInSp(6.f, 20.f);
                } else {
                    layout.setTextSizePx((int) fontSize);
                }
                layout.update();
                layout.invalidate();
                fontSize = layout.getTextSize();
            }
        }
        int measuredHeight = Utility.getHeightOfView(this);
        Log.i(TAG, "### measuredHeight=" + measuredHeight + ", parentHeight=" + parentHeight);

        if (measuredHeight > parentHeight) {
            Log.i(TAG, "### measuredHeight > parentHeight");
            // shrink clock width so that its height fits the widget height
            if (clock != null) {
                clock.setMaxHeight(parentHeight / 4);
            }
            if (date != null) {
                date.setMaxHeight(parentHeight / 6);
            }

            for (WeatherLayout layout : weatherLayouts) {
                if (layout != null && layout.getVisibility() == VISIBLE) {
                    layout.setMaxWidth((int) (0.7 * parentWidth));
                    layout.update();
                }
            }
        }
    }

    void updateDigitalFlipClock(int parentWidth) {
        setSize(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        float fontSize = -1;
        for (WeatherLayout layout : weatherLayouts) {
            if (layout != null && layout.getVisibility() == VISIBLE) {
                if (fontSize == -1) {
                    layout.setMaxWidth((int) (0.9 * parentWidth));
                    layout.setMaxFontSizesInSp(6.f, 16.f);
                } else {
                    layout.setTextSizePx((int) fontSize);
                }
                layout.update();
                layout.invalidate();
                fontSize = layout.getTextSize();
            }
        }
    }

    void updateDigitalClockCalendarInWidget(int parentWidth, int parentHeight) {
        setPadding(10, 10, 10, 10);
        setScaleX(1.0f);
        setScaleY(1.0f);

        int maxCalendarWidthPx = Utility.dpToPx(context, 300);
        int targetWidth = Math.min((int) (0.95 * parentWidth), maxCalendarWidthPx);

        ViewGroup.LayoutParams layoutParams = getLayoutParams();
        if (layoutParams != null) {
            layoutParams.width = LayoutParams.WRAP_CONTENT;
            setLayoutParams(layoutParams);
        }

        if (clock != null) {
            clock.setPadding(0, 0, 0, 0);
            clock.setMaxWidth((int) (0.9 * targetWidth));
            clock.setMaxHeight((int) (0.35 * parentHeight));
            clock.setMaxFontSizesInSp(14.f, 60.f);
            clock.invalidate();
        }
        if (clock_ampm != null) {
            clock_ampm.setPadding(0, 0, 0, 0);
            clock_ampm.setMaxWidth((int) (0.15 * targetWidth));
            clock_ampm.setMaxHeight((int) (0.35 * parentHeight));
            clock_ampm.setMaxFontSizesInSp(10.f, 25.f);
            clock_ampm.invalidate();
        }
        if (calendarView != null) {
            calendarView.setVisibility(VISIBLE);
            ViewGroup.LayoutParams calParams = calendarView.getLayoutParams();
            if (calParams != null) {
                calParams.width = targetWidth;
                calendarView.setLayoutParams(calParams);
            }
            calendarView.setMinimumWidth(targetWidth);
            calendarView.notifyCalendarChanged();
        }
        float fontSize = -1;
        for (WeatherLayout layout : weatherLayouts) {
            if (layout != null && layout.getVisibility() == VISIBLE) {
                if (fontSize == -1) {
                    layout.setMaxWidth(targetWidth);
                    layout.setMaxFontSizesInSp(8.f, 20.f);
                } else {
                    layout.setTextSizePx((int) fontSize);
                }
                layout.update();
                layout.invalidate();
                fontSize = layout.getTextSize();
            }
        }

        int measuredHeight = Utility.getHeightOfView(this);
        Log.i(TAG, "updateDigitalClockCalendarInWidget: measuredHeight="
                + measuredHeight + ", parentHeight=" + parentHeight);

        if (parentHeight > 0 && measuredHeight > parentHeight) {
            float scale = (float) parentHeight / measuredHeight;
            if (scale > 1.0f) {
                scale = 1.0f;
            }
            setPivotX(targetWidth / 2.0f);
            setPivotY(0.0f);
            setScaleX(scale);
            setScaleY(scale);
        }
    }

    void updateDigitalClockCalendar(
            boolean displayInWidget, int parentWidth, int parentHeight, float minFontSize
    ) {
        setSize(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        int minWidth = Utility.dpToPx(context, 200);
        setMinimumWidth(minWidth);
        if (displayInWidget) {
            updateDigitalClockCalendarInWidget(parentWidth, parentHeight);
        } else {
            if (calendarView != null) {
                calendarView.setVisibility(VISIBLE);
                calendarView.setMinimumWidth((int) (0.9 * parentWidth));
                calendarView.notifyCalendarChanged();
            }

            float sizeFactor = 0.8f;
            if (clock != null) {
                clock.setMaxWidth((int) (0.7f * minWidth));
                clock.setMaxFontSizesInSp(minFontSize, 50);
            }

            float fontSize = -1;
            for (WeatherLayout layout : weatherLayouts) {
                if (layout != null && layout.getVisibility() == VISIBLE) {
                    if (fontSize == -1) {
                        layout.setMaxWidth((int) (sizeFactor * parentWidth));
                        layout.setMaxFontSizesInSp(6.f, 20.f);
                    } else {
                        layout.setTextSizePx((int) fontSize);
                    }
                    layout.update();
                    layout.invalidate(); // must invalidate to get correct getHeightOfView below
                    fontSize = layout.getTextSize();
                }
            }
        }
    }

    private void setSize(int width, int height) {
        getLayoutParams().width = width;
        getLayoutParams().height = height;
        requestLayout();
    }

    public float getAbsScaleFactor() {
        return Math.abs(getScaleX());
    }

    public void setScaleFactor(float factor) {
        setScaleFactor(factor, false);
    }

    public void setScaleFactor(final float factor, final boolean animated) {
        if (Float.isNaN(factor) || Float.isInfinite(factor) || factor <= 0.0f) {
            return;
        }
        final float sign = mirrorText ? -1.f : 1.f;
        if (animated) {
            animate().setDuration(1000).scaleX(sign * factor).scaleY(factor);
        } else {
            setScaleX(sign * factor);
            setScaleY(factor);
            invalidate();
        }
    }

    private void setupLayoutAnalog(
        int parentWidth, int parentHeight, Configuration config, boolean displayInWidget
    ) {
        Log.d(TAG, "setupLayoutAnalog()");
        final float minFontSize = 8.f; // in sp
        final float maxFontSize = 18.f; // in sp
        int widgetSize;
        if (displayInWidget) {
            widgetSize = parentHeight > 0 ? Math.min(parentWidth, parentHeight) : parentWidth;
        } else {
            widgetSize = getAnalogWidgetSize(parentWidth, config);
        }
        if (analog_clock != null) {
            analog_clock.setStyle(AnalogClockConfig.Style.MINIMALISTIC);
            analog_clock.getLayoutParams().height = widgetSize;
            analog_clock.getLayoutParams().width = widgetSize;
        }

        int additionalHeight = 0;
        additionalHeight += notificationLayout.getVisibility() == VISIBLE ? Utility.dpToPx(context, 24.f) : 0;
        Log.d(TAG, "1 additionalHeight = " + additionalHeight);
        additionalHeight += (mediaStyleLayout.getVisibility() == VISIBLE && mediaStyleLayout.getChildCount() > 0) ? Utility.dpToPx(context, 48) : 0;
        Log.d(TAG, "2 additionalHeight = " + additionalHeight);
        additionalHeight += pollenLayout.getVisibility() == VISIBLE ? (int) getHeightOf(pollenLayout) : 0;
        Log.d(TAG, "3 additionalHeight = " + additionalHeight);
        Log.d(TAG, "mediaStyleLayout = " + getHeightOf(mediaStyleLayout));
        int width = widgetSize;
        setSize(width, widgetSize + additionalHeight);

        if (date != null) {
            date.setMaxWidth(widgetSize / 2);
            date.setMaxFontSizesInSp(minFontSize, maxFontSize);
            date.setTranslationY(0.2f * widgetSize);
        }
        for (WeatherLayout layout : weatherLayouts) {
            if (layout != null) {
                layout.setMaxWidth(widgetSize / 2);
                layout.setMaxFontSizesInSp(minFontSize, maxFontSize);
                layout.update();
                layout.setTranslationY(-0.2f * widgetSize);
            }
        }
    }

    private void setupLayoutAnalog2(
            int parentWidth, int parentHeight, Configuration config, boolean displayInWidget
    ) {
        switch (layoutId) {
            case LAYOUT_ID_ANALOG:
                analog_clock.setStyle(AnalogClockConfig.Style.MINIMALISTIC, !displayInWidget);
                break;
            case LAYOUT_ID_ANALOG2:
                analog_clock.setStyle(AnalogClockConfig.Style.SIMPLE, !displayInWidget);
                break;
            case LAYOUT_ID_ANALOG3:
                analog_clock.setStyle(AnalogClockConfig.Style.ARC, !displayInWidget);
                break;
            case LAYOUT_ID_ANALOG4:
                analog_clock.setStyle(AnalogClockConfig.Style.DEFAULT, !displayInWidget);
                break;
        }
        final float minFontSize = (displayInWidget) ? 6f : 10f; // in sp
        final float maxFontSize = 20.f; // in sp

        int widgetSize;
        if (displayInWidget) {
            widgetSize = (parentHeight > 0 && parentHeight < parentWidth) ? parentHeight : parentWidth;
        } else {
            widgetSize = getAnalogWidgetSize(parentWidth, config);
        }

        analog_clock.getLayoutParams().width = widgetSize;
        analog_clock.getLayoutParams().height = widgetSize;

        if (date != null && date.getVisibility() == VISIBLE) {
            date.setMaxWidth(widgetSize / 3 * 2);
            date.setMaxHeight(widgetSize / 10);
            date.setMaxFontSizesInSp(minFontSize, maxFontSize);
            date.invalidate();
        }

        int additionalHeight = (int) getHeightOf(date);
        Log.i(TAG, "additionalHeight=" + additionalHeight);
        float fontSize = -1;
        for (WeatherLayout layout : weatherLayouts) {
            if (layout != null && layout.getVisibility() == VISIBLE) {
                if (fontSize == -1) {
                    layout.setMaxWidth(widgetSize / 3 * 2);
                    layout.setMaxFontSizesInSp(minFontSize, maxFontSize);
                } else {
                    layout.setTextSizePx((int) fontSize);
                }
                layout.update();
                layout.invalidate();
                fontSize = layout.getTextSize();

                additionalHeight += getHeightOf(layout);
            }
        }

        additionalHeight += notificationLayout.getVisibility() == VISIBLE ? (int) getHeightOf(notificationLayout) : 0;
        additionalHeight += (mediaStyleLayout.getVisibility() == VISIBLE && mediaStyleLayout.getChildCount() > 0) ? Utility.dpToPx(context, 48) : 0;
        additionalHeight += pollenLayout.getVisibility() == VISIBLE ? (int) getHeightOf(pollenLayout) : 0;
        setSize(LayoutParams.WRAP_CONTENT, widgetSize + additionalHeight);

        int measuredHeight = Utility.getHeightOfView(this);

        if (displayInWidget && parentHeight > 0 && measuredHeight > parentHeight) {
            // shrink analog clock
            int newHeight = parentHeight - additionalHeight;
            LayoutParams params = (LayoutParams) analog_clock.getLayoutParams();
            params.gravity = Gravity.CENTER_HORIZONTAL;
            params.width = newHeight;
            params.height = newHeight;
        }
    }

    private float getHeightOf(View view) {
        if (view == null || view.getVisibility() == GONE) return 0f;
        if (view == date) {
            Paint paint = ((TextView) view).getPaint();
            Paint.FontMetrics fm = paint.getFontMetrics();
            return fm.bottom - fm.top;
        }
        int viewHeight = Utility.getHeightOfView(view);
        if (view.getLayoutParams() != null && view.getLayoutParams().height > 0) {
            viewHeight = Math.max(viewHeight, view.getLayoutParams().height);
        }
        if (viewHeight <= 0) {
            viewHeight = Utility.dpToPx(context, 20.f);
        }
        float height = viewHeight;
        Log.i(TAG, String.format("visibility %d", view.getVisibility()));
        Log.i(TAG, String.format("height %f", height));
        return height;
    }

    private int getAnalogWidgetSize(int parentWidth, Configuration config) {
        switch (config.orientation) {
            case Configuration.ORIENTATION_LANDSCAPE:
                return parentWidth / 4;
            case Configuration.ORIENTATION_PORTRAIT:
            default:
                return parentWidth / 2;
        }
    }

    public void setDateFormat(String formatString) {
        if (date == null) return;
        CustomDigitalClock tdate = (CustomDigitalClock) date;
        tdate.setFormat12Hour(formatString);
        tdate.setFormat24Hour(formatString);
    }

    public void setTimeFormat(String formatString, boolean is24HourFormat) {
        if (clock != null) {
            CustomDigitalClock tclock = (CustomDigitalClock) clock;
            tclock.setCustomFormat(formatString);
        }
        if (clock_ampm != null) {
            CustomDigitalClock tclock = (CustomDigitalClock) clock_ampm;
            tclock.setCustomFormat(is24HourFormat ? "" : "a");
        }
        if (layoutId == LAYOUT_ID_DIGITAL_FLIP) {
            CustomDigitalFlipClock layout = findViewById(R.id.time_layout);
            layout.setCustomFormat(formatString);
        }
        if (layoutId == LAYOUT_ID_DIGITAL_ANIMATED) {
            CustomDigitalAnimClock layout = findViewById(R.id.time_layout);
            layout.setCustomIs24Hour(is24HourFormat);
            layout.setCustomFormat(formatString);
        }

    }

    public void clearWeather() {
        for (WeatherLayout layout : weatherLayouts) {
            if (layout != null) {
                layout.clear();
            }
        }
    }

    public void update(WeatherEntry entry, boolean displayInWidget) {
        Log.i(TAG, "update(WeatherEntry) " + entry.cityName);
        if (weatherLayout != null) {
            weatherLayout.setWidget(displayInWidget);
        }
        for (WeatherLayout layout : weatherLayouts) {
            if (layout != null) {
                layout.setWidget(displayInWidget);
                layout.update(entry);
            }
        }
    }

    public void getScaledSize(int[] size) {
        size[0] = Math.abs((int) (getWidth() * getScaleX()));
        size[1] = Math.abs((int) (getHeight() * getScaleY()));
    }

    public float getScaledWidth() {
        return getWidth() * getScaleX();
    }

    public float getScaledHeight() {
        return getHeight() * getScaleY();
    }

    private static class DayViewContainer extends ViewContainer {
        final TextView textView;
        final View eventIndicator;

        public DayViewContainer(@NonNull View view) {
            super(view);
            textView = view.findViewById(R.id.calendarDayText);
            eventIndicator = view.findViewById(R.id.calendarDayEventIndicator);
        }
    }

    private static class MonthViewContainer extends ViewContainer {
        final TextView textView;
        final ViewGroup titlesContainer;

        public MonthViewContainer(@NonNull View view) {
            super(view);
            textView = view.findViewById(R.id.headerText);
            titlesContainer = view.findViewById(R.id.titlesContainer);
        }
    }

    private void loadCalendarEvents() {
        if (calendarView == null || !showCalendarEvents) {
            return;
        }

        eventLoaderExecutor.execute(() -> {
            CalendarEventLoader.CalendarEvents events = CalendarEventLoader.loadEvents(context);

            if (events != null) {
                calendarOneTimeEvents.clear();
                calendarOneTimeEvents.addAll(events.oneTimeEvents);
                calendarRecurringEvents.clear();
                calendarRecurringEvents.addAll(events.recurringEvents);
            }

            if (calendarView != null) {
                calendarView.post(() -> {
                    if (calendarView == null) return;
                    calendarView.notifyCalendarChanged();
                });
            }
        });
    }

    private void handleDateLongClick(@NonNull LocalDate date) {
        Log.i(TAG, "handleDateLongClick: " + date);
        long timeInMillis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();

        Intent intent = new Intent(Intent.ACTION_VIEW);
        Uri uri = Uri.parse("content://com.android.calendar/time/" + timeInMillis);
        intent.setData(uri);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        if (intent.resolveActivity(context.getPackageManager()) != null) {
            context.startActivity(intent);
        } else {
            Log.w(TAG, "No calendar app found to handle the intent.");
        }
    }
}
