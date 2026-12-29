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
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.view.ContextThemeWrapper;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.mediarouter.app.MediaRouteButton;

import com.firebirdberlin.nightdream.R;
import com.google.android.gms.cast.framework.CastButtonFactory;

class WebRadioCastHelper {
    private MediaRouteButton mediaRouteButton;

    void init(@NonNull View root) {
        mediaRouteButton = root.findViewById(R.id.web_radio_media_route_button);
        if (mediaRouteButton != null) {
            mediaRouteButton.setAlwaysVisible(false);
            CastButtonFactory.setUpMediaRouteButton(
                    root.getContext().getApplicationContext(), mediaRouteButton
            );
        }
    }

    void setColor(@NonNull Context context, int color) {
        if (mediaRouteButton == null) return;
        Context castContext = new ContextThemeWrapper(
                context, androidx.mediarouter.R.style.Theme_MediaRouter
        );
        TypedArray a = castContext.obtainStyledAttributes(
                null,
                androidx.mediarouter.R.styleable.MediaRouteButton,
                androidx.mediarouter.R.attr.mediaRouteButtonStyle,
                0
        );
        Drawable drawable = a.getDrawable(
                androidx.mediarouter.R.styleable.MediaRouteButton_externalRouteEnabledDrawable
        );
        a.recycle();
        if (drawable == null) return;
        DrawableCompat.setTint(drawable, color);
        drawable.setState(mediaRouteButton.getDrawableState());
        mediaRouteButton.setRemoteIndicatorDrawable(drawable);
    }

    void resize(int sizePx) {
        if (mediaRouteButton == null) return;
        ViewGroup.LayoutParams params = mediaRouteButton.getLayoutParams();
        if (params != null) {
            params.width = sizePx;
            params.height = sizePx;
            mediaRouteButton.setLayoutParams(params);
        }
    }
}
