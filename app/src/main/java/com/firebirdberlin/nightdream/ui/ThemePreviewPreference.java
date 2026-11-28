/*
 * NightDream
 * Copyright (C) 2026 Stefan Fruhner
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

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.firebirdberlin.nightdream.R;
import com.firebirdberlin.nightdream.Settings;
import com.firebirdberlin.nightdream.Utility;
import com.firebirdberlin.nightdream.models.ClockLayoutType;
import com.firebirdberlin.nightdream.models.ParticleEffect;
import com.firebirdberlin.nightdream.models.ThemePreset;
import com.firebirdberlin.nightdream.repositories.ThemePresetManager;
import com.firebirdberlin.nightdream.ui.background.PulsingStarsOverlayView;
import com.firebirdberlin.nightdream.ui.background.SnowOverlayView;

import java.util.LinkedHashMap;
import java.util.Map;

public class ThemePreviewPreference extends Preference {
    private static final String TAG = ThemePreviewPreference.class.getSimpleName();

    public interface OnApplyThemeListener {
        void onApplyTheme(@NonNull String themeId);
    }

    private View preferenceView = null;
    private ImageView previewBackground = null;
    private SnowOverlayView previewSnowOverlay = null;
    private PulsingStarsOverlayView previewStarsOverlay = null;
    private ClockLayout previewClockLayout = null;
    private TextView textViewPurchaseHint = null;
    private TextView themeTitle = null;
    private Button btnUpgradeOrApply = null;
    private LinearLayout themeChipsContainer = null;

    private String selectedPreviewThemeId = ThemePreset.PRESET_NONE;
    private boolean isUserEligible = false;

    private Runnable onUpgradeClickListener = null;
    private OnApplyThemeListener onApplyThemeListener = null;

    public ThemePreviewPreference(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public ThemePreviewPreference(@NonNull Context context, @Nullable AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
    }

    public void setIsUserEligible(boolean isEligible) {
        this.isUserEligible = isEligible;
        updateView();
    }

    public void setSelectedThemeId(@NonNull String themeId) {
        this.selectedPreviewThemeId = themeId;
        updateView();
    }

    public void setOnUpgradeClickListener(@Nullable Runnable listener) {
        this.onUpgradeClickListener = listener;
    }

    public void setOnApplyThemeListener(@Nullable OnApplyThemeListener listener) {
        this.onApplyThemeListener = listener;
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        preferenceView = holder.itemView;

        View summary = preferenceView.findViewById(android.R.id.summary);
        if (summary != null) {
            ViewParent summaryParent = summary.getParent();
            if (summaryParent instanceof ViewGroup summaryParent2) {
                View customView = summaryParent2.findViewWithTag("custom_theme_preview");
                if (customView == null) {
                    final LayoutInflater layoutInflater =
                            (LayoutInflater) getContext().getSystemService(Context.LAYOUT_INFLATER_SERVICE);
                    View inflated = layoutInflater.inflate(R.layout.theme_preview_preference, summaryParent2, true);
                    inflated.setTag("custom_theme_preview");
                }

                previewBackground = summaryParent2.findViewById(R.id.previewBackground);
                previewSnowOverlay = summaryParent2.findViewById(R.id.previewSnowOverlay);
                previewStarsOverlay = summaryParent2.findViewById(R.id.previewStarsOverlay);
                previewClockLayout = summaryParent2.findViewById(R.id.previewClockLayout);
                textViewPurchaseHint = summaryParent2.findViewById(R.id.textViewPurchaseHint);
                themeTitle = summaryParent2.findViewById(R.id.themeTitle);
                btnUpgradeOrApply = summaryParent2.findViewById(R.id.btnUpgradeOrApply);
                themeChipsContainer = summaryParent2.findViewById(R.id.themeChipsContainer);
            }
        }

        updateView();
    }

    public void updateView() {
        if (preferenceView == null || previewClockLayout == null) {
            return;
        }

        Context context = getContext();
        ThemePreset preset = ThemePresetManager.getPreset(selectedPreviewThemeId);

        // 1. Title
        if (themeTitle != null) {
            if (preset != null) {
                themeTitle.setText(preset.title);
            } else {
                themeTitle.setText(R.string.active_theme);
            }
        }

        // 2. Background image
        if (previewBackground != null) {
            if (preset != null && !Utility.isEmpty(preset.drawableResName)) {
                int resId = context.getResources().getIdentifier(preset.drawableResName, "drawable", context.getPackageName());
                if (resId != 0) {
                    previewBackground.setImageResource(resId);
                    previewBackground.setVisibility(View.VISIBLE);
                } else {
                    previewBackground.setImageDrawable(null);
                    previewBackground.setVisibility(View.GONE);
                }
            } else {
                previewBackground.setImageDrawable(null);
                previewBackground.setVisibility(View.GONE);
            }
        }

        // 3. Particle effects
        boolean snowEnabled = false;
        boolean starsEnabled = false;
        if (preset != null && preset.particleEffect != null) {
            if (preset.particleEffect == ParticleEffect.SNOW) {
                snowEnabled = true;
            } else if (preset.particleEffect == ParticleEffect.GOLDEN_STARS) {
                starsEnabled = true;
            }
        }

        if (previewSnowOverlay != null) {
            previewSnowOverlay.setSpeedMultiplier(0.25f);
            previewSnowOverlay.setSnowEnabled(snowEnabled);
        }
        if (previewStarsOverlay != null) {
            previewStarsOverlay.setSpeedMultiplier(0.25f);
            if (starsEnabled) {
                previewStarsOverlay.setMaxYRatio(preset.starMaxYRatio > 0 ? preset.starMaxYRatio : 0.75f);
                previewStarsOverlay.setStarSizeScale(preset.starSizeScale > 0 ? preset.starSizeScale : 1.0f);
                previewStarsOverlay.setNumStars(preset.starCount > 0 ? preset.starCount : 25);
                previewStarsOverlay.setStarsEnabled(true);
            } else {
                previewStarsOverlay.setStarsEnabled(false);
            }
        }

        // 4. Clock Preview
        int layoutId = ClockLayoutType.DIGITAL.getValue();
        int primaryColor = Color.parseColor("#2196F3");
        int secondaryColor = Color.parseColor("#C2C2C2");
        Typeface fontTypeface = Typeface.DEFAULT;

        if (preset != null) {
            layoutId = preset.clockLayoutType.getValue();
            primaryColor = preset.primaryColor;
            secondaryColor = preset.secondaryColor;
            if (!Utility.isEmpty(preset.fontPath)) {
                try {
                    fontTypeface = Typeface.createFromAsset(context.getAssets(), preset.fontPath);
                } catch (Exception e) {
                    Log.e(TAG, "Failed to load typeface: " + preset.fontPath, e);
                    fontTypeface = Typeface.DEFAULT;
                }
            }
        }

        Settings settings = new Settings(context);
        previewClockLayout.setLayout(layoutId);
        previewClockLayout.setPrimaryColor(primaryColor);
        previewClockLayout.setSecondaryColor(secondaryColor);
        previewClockLayout.setTypeface(fontTypeface);
        float scaleFactor = 0.55f;
        if (preset != null && preset.clockLayoutType == ClockLayoutType.ANALOG) {
            scaleFactor = 0.45f;
        }
        previewClockLayout.setScaleFactor(scaleFactor);
        previewClockLayout.setTimeFormat(settings.getTimeFormat(layoutId), settings.is24HourFormat());
        previewClockLayout.setShowDivider(settings.getShowDivider(layoutId));
        previewClockLayout.showDate(true);
        previewClockLayout.showWeather(false);
        previewClockLayout.setShowNotifications(false);
        previewClockLayout.showPollenExposure(false);
        previewClockLayout.showMediaStyleLayout(false);

        android.graphics.Point size = Utility.getDisplaySize(context);
        android.content.res.Configuration config = context.getResources().getConfiguration();
        previewClockLayout.post(() -> {
            if (previewClockLayout != null) {
                int parentWidth = previewClockLayout.getWidth() > 0 ? previewClockLayout.getWidth() : size.x;
                previewClockLayout.updateLayout(parentWidth, config);
            }
        });

        // 5. Pro Badge Hint
        boolean isProTheme = !ThemePreset.PRESET_NONE.equals(selectedPreviewThemeId);
        if (textViewPurchaseHint != null) {
            if (isProTheme && !isUserEligible) {
                textViewPurchaseHint.setText(context.getString(R.string.product_name_pro));
                textViewPurchaseHint.setVisibility(View.VISIBLE);
            } else {
                textViewPurchaseHint.setVisibility(View.GONE);
            }
        }

        // 6. Action Button
        if (btnUpgradeOrApply != null) {
            if (!isUserEligible) {
                btnUpgradeOrApply.setVisibility(View.VISIBLE);
                btnUpgradeOrApply.setEnabled(true);
                btnUpgradeOrApply.setText(context.getString(R.string.upgrade_now));
                btnUpgradeOrApply.setOnClickListener(v -> {
                    if (onUpgradeClickListener != null) {
                        onUpgradeClickListener.run();
                    }
                });
            } else {
                String activePresetId = ThemePresetManager.getActivePresetId(context);
                if (selectedPreviewThemeId.equals(activePresetId)) {
                    btnUpgradeOrApply.setVisibility(View.VISIBLE);
                    btnUpgradeOrApply.setEnabled(false);
                    btnUpgradeOrApply.setText(context.getString(R.string.active_theme));
                } else {
                    btnUpgradeOrApply.setVisibility(View.VISIBLE);
                    btnUpgradeOrApply.setEnabled(true);
                    btnUpgradeOrApply.setText(context.getString(R.string.active_theme));
                    btnUpgradeOrApply.setOnClickListener(v -> {
                        if (onApplyThemeListener != null) {
                            onApplyThemeListener.onApplyTheme(selectedPreviewThemeId);
                        }
                    });
                }
            }
        }

        // 7. Theme Selector Chips
        populateThemeChips();
    }

    private void populateThemeChips() {
        if (themeChipsContainer == null) {
            return;
        }

        themeChipsContainer.removeAllViews();
        Context context = getContext();

        Map<String, String> themeOptions = new LinkedHashMap<>();
        themeOptions.put(ThemePreset.PRESET_NONE, "Standard");
        for (Map.Entry<String, ThemePreset> entry : ThemePresetManager.getAvailablePresets().entrySet()) {
            themeOptions.put(entry.getKey(), entry.getValue().title);
        }

        int dp8 = Utility.dpToPx(context, 8);
        int dp4 = Utility.dpToPx(context, 4);

        for (Map.Entry<String, String> entry : themeOptions.entrySet()) {
            final String themeId = entry.getKey();
            final String title = entry.getValue();

            Button chip = new Button(context);
            chip.setText(title);
            chip.setTextSize(12);
            chip.setAllCaps(false);

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            params.setMargins(0, 0, dp4, 0);
            chip.setLayoutParams(params);
            chip.setPadding(dp8, dp4, dp8, dp4);

            boolean isSelected = themeId.equals(selectedPreviewThemeId);
            if (isSelected) {
                chip.setBackgroundColor(Color.parseColor("#3498db"));
                chip.setTextColor(Color.WHITE);
            } else {
                chip.setBackgroundColor(Color.parseColor("#3A3A3A"));
                chip.setTextColor(Color.LTGRAY);
            }

            chip.setOnClickListener(v -> setSelectedThemeId(themeId));
            themeChipsContainer.addView(chip);
        }
    }
}
