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

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.firebirdberlin.nightdream.Utility;


public class ClockLayoutContainer extends FrameLayout {
    private ClockLayout clockLayout;
    private BottomPanelLayout bottomPanelLayout;

    public ClockLayoutContainer(@NonNull Context context) {
        super(context);
    }

    public ClockLayoutContainer(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public ClockLayoutContainer(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public void setClockLayout(ClockLayout clockLayout) {
        this.clockLayout = clockLayout;
    }

    public void setBottomPanelLayout(BottomPanelLayout bottomPanelLayout) {
        this.bottomPanelLayout = bottomPanelLayout;
    }


    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        return super.onInterceptTouchEvent(ev);
    }

    public void applyScaleFactor(float factor) {
        int width = getWidth();
        int height = getHeight();
        int bottomHeight = (bottomPanelLayout != null) ? bottomPanelLayout.getPanelHeight()
                : Utility.dpToPx(getContext(), 120);
        int panelHeight = bottomHeight + Utility.dpToPx(getContext(), 50 /*top*/);
        height -= panelHeight;

        factor *= clockLayout.getAbsScaleFactor();
        int new_width = (int) (clockLayout.getWidth() * factor);
        int new_height = (int) (clockLayout.getHeight() * factor);
        if (factor > 0.5f &&
                ((new_width < width && new_height < height)
                        || factor < clockLayout.getAbsScaleFactor()
                )
        ) {
            clockLayout.setScaleFactor(factor);
            keepClockWithinContainer(new_width, new_height, width, getHeight());
        }
    }

    /**
     * make sure the clock does not run over clockLayoutContainer edges after scaling
     */
    private void keepClockWithinContainer(int newClockWidth, int newClockHeight,
                                           int containerWidth, int containerHeight) {
        int effectiveHeight = containerHeight;
        if (bottomPanelLayout != null && bottomPanelLayout.isBlocking()) {
            effectiveHeight -= (bottomPanelLayout.getPanelHeight()
                    + Utility.dpToPx(getContext(), 50 /*top*/));
        }

        final float distanceX = containerWidth - newClockWidth - Math.abs(clockLayout.getTranslationX()) * 2f;
        final float distanceY = effectiveHeight - newClockHeight - Math.abs(clockLayout.getTranslationY()) * 2f;

        if (distanceX < 0 || distanceY < 0) {

            // stop animation, otherwise it gets out of screen while animation is in progress
            clockLayout.animate().cancel();

            if (distanceX < 0) {
                // move clock to left or right screen edge
                final float correctionX = (newClockWidth - containerWidth) * 0.5f * (clockLayout.getTranslationX() < 0 ? 1f : -1f);
                clockLayout.setTranslationX(correctionX);
            }

            if (distanceY < 0) {
                // move clock to top or bottom screen edge
                final float correctionY = (newClockHeight - effectiveHeight) * 0.5f * (clockLayout.getTranslationY() < 0 ? 1f : -1f);
                clockLayout.setTranslationY(correctionY);
            }
        }
    }
}
