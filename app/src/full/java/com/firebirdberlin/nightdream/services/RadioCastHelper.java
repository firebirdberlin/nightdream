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

package com.firebirdberlin.nightdream.services;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.firebirdberlin.radiostreamapi.models.RadioStation;
import com.google.android.gms.cast.MediaInfo;
import com.google.android.gms.cast.MediaLoadRequestData;
import com.google.android.gms.cast.MediaMetadata;
import com.google.android.gms.cast.framework.CastContext;
import com.google.android.gms.cast.framework.CastSession;
import com.google.android.gms.cast.framework.media.RemoteMediaClient;
import com.google.android.gms.common.images.WebImage;

public class RadioCastHelper {
    private static final String TAG = RadioCastHelper.class.getSimpleName();
    private CastSession castSession;

    void init(@NonNull Context context) {
        Log.d(TAG, "Init chromecast");
        castSession = CastContext.getSharedInstance(context.getApplicationContext())
                .getSessionManager()
                .getCurrentCastSession();
    }

    public static void loadRemoteMediaListener(@Nullable CastSession castSession) {
        Log.d(TAG, "loadRemoteMediaListener()");
        RadioStreamService service = RadioStreamService.getInstance();
        if (service == null) {
            return;
        }
        service.castHelper.castSession = castSession;
        service.castHelper.loadRemoteMedia(
                RadioStreamService.getCurrentRadioStation(),
                service.getCurrentStreamUrl(),
                service::stopPlayingForCast
        );
    }

    private MediaInfo getRemoteMediaData(
            @Nullable RadioStation radioStation,
            @Nullable String streamURL
    ) {
        Log.d(TAG, "getRemoteMediadata()");
        MediaMetadata mediaMetadata = new MediaMetadata(MediaMetadata.MEDIA_TYPE_MUSIC_TRACK);
        if (radioStation != null) {
            mediaMetadata.putString(MediaMetadata.KEY_TITLE, radioStation.name);
            WebImage image = new WebImage(new Uri.Builder().encodedPath(radioStation.favIcon).build());
            // First image for showing the audio album art
            mediaMetadata.addImage(image);
            // Second image on the full screen
            mediaMetadata.addImage(image);
        }

        return new MediaInfo.Builder(streamURL)
                .setContentType("audio/mpeg")
                .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                .setMetadata(mediaMetadata)
                .build();
    }

    void loadRemoteMedia(
            @Nullable RadioStation radioStation,
            @Nullable String streamURL,
            @NonNull Runnable onLoaded
    ) {
        Log.d(TAG, "loadRemoteMedia()");
        if (castSession == null) {
            Log.d(TAG, "castSession == null");
            return;
        }

        RemoteMediaClient remoteMediaPlayer = castSession.getRemoteMediaClient();
        if (remoteMediaPlayer == null) {
            Log.d(TAG, "loadRemoteMedia() mRemoteMediaPlayer == null");
            return;
        }

        remoteMediaPlayer.load(
                new MediaLoadRequestData.Builder()
                        .setMediaInfo(getRemoteMediaData(radioStation, streamURL))
                        .build()
        );
        remoteMediaPlayer.getMediaInfo();
        onLoaded.run();
    }

    void stopRemoteMedia() {
        Log.d(TAG, "stopRemoteMedia()");
        if (castSession == null) {
            Log.d(TAG, "castSession == null");
            return;
        }
        RemoteMediaClient remoteMediaPlayer = castSession.getRemoteMediaClient();
        if (remoteMediaPlayer != null) {
            remoteMediaPlayer.stop();
        }
    }
}
