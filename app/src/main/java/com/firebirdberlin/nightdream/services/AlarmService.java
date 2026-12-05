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

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import com.firebirdberlin.nightdream.Config;
import com.firebirdberlin.nightdream.NightDreamActivity;
import com.firebirdberlin.nightdream.R;
import com.firebirdberlin.nightdream.Settings;
import com.firebirdberlin.nightdream.Utility;
import com.firebirdberlin.nightdream.models.SimpleTime;
import com.firebirdberlin.nightdream.repositories.VibrationHandler;

import java.io.IOException;

public class AlarmService extends Service
        implements MediaPlayer.OnErrorListener,
        MediaPlayer.OnBufferingUpdateListener,
        MediaPlayer.OnCompletionListener {
    private static final String TAG = AlarmService.class.getSimpleName();
    static public boolean isRunning = false;
    final private Handler handler = new Handler(Looper.getMainLooper());
    PowerManager.WakeLock wakelock;
    VibrationHandler vibrator = null;
    long startTime = 0;
    long fadeInDelay = 150;
    long fadeOutDelay = 150;
    int maxVolumePercent = 100;
    private MediaPlayer mMediaPlayer = null;
    private Settings settings = null;
    private float currentVolume = 0.f;
    private final Runnable fadeIn = new Runnable() {
        @Override
        public void run() {
            handler.removeCallbacks(fadeIn);
            if (mMediaPlayer == null) return;
            currentVolume += 0.01;
            if (currentVolume < maxVolumePercent / 100.) {
                Log.i(TAG, String.format("fadeIn: currentVolume = %3.2f", currentVolume));
                mMediaPlayer.setVolume(currentVolume, currentVolume);
                handler.postDelayed(fadeIn, fadeInDelay);
            }
        }
    };
    private int currentAlarmVolume = -1;
    private Context context;
    private final Runnable fadeOut = new Runnable() {
        @Override
        public void run() {
            handler.removeCallbacks(fadeOut);
            if (mMediaPlayer == null) return;
            currentVolume -= 0.01;
            if (currentVolume > 0.) {
                Log.i(TAG, String.format("fadeOut: currentVolume = %3.2f", currentVolume));
                mMediaPlayer.setVolume(currentVolume, currentVolume);
                handler.postDelayed(fadeOut, fadeOutDelay);
            } else {
                autoSnooze();
            }
        }
    };
    private SimpleTime alarmTime = null;
    private final Runnable retry = () -> {
        AlarmPlay();
        setTimerForFadeOut();
    };

    public static void startAlarm(Context context, SimpleTime alarmTime) {
        if (AlarmService.isRunning) return;
        Intent i = new Intent(context, AlarmService.class);
        i.putExtra("start alarm", true);
        if (alarmTime != null) {
            i.putExtras(alarmTime.toBundle());
        }

        Utility.startForegroundService(context, i);
    }

    public static void stop(Context context) {
        if (!AlarmService.isRunning) return;
        Intent i = new Intent(context, AlarmService.class);
        context.stopService(i);
    }

    @SuppressLint("InvalidWakeLockTag")
    @Override
    public void onCreate() {
        startForeground();
        context = this;
        vibrator = new VibrationHandler(this);
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        wakelock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, TAG);
        wakelock.acquire();

        Log.d(TAG, "onCreate() called.");
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        Log.d(TAG, "onDestroy() called.");
        stopAlarm();
        handler.removeCallbacks(fadeIn);
        isRunning = false;

        if (wakelock.isHeld()) {
            wakelock.release();
        }
    }

    private void stopAlarm() {
        handler.removeCallbacks(fadeOut);
        handler.removeCallbacks(fadeIn);
        AlarmStop();
        restoreVolume();
        stopForeground(Service.STOP_FOREGROUND_DETACH); // remove Notification: false
    }

    private void setTimerForFadeOut() {
        if (mMediaPlayer != null && settings != null) {
            long duration = mMediaPlayer.getDuration();
            float percentage = duration / (float) settings.autoSnoozeTimeInMillis;
            if (percentage > 1.5f) {
                // Long tracks shall be stopped before the end
                handler.postDelayed(fadeOut, settings.autoSnoozeTimeInMillis);
                return;
            }
        }

        // Short tracks shall be completed via onCompletion
        // Some files define ANDROID_LOOP which causes onCompletion never to be called.
        // That's why we need a backup strategy for auto snooze.
        handler.postDelayed(fadeOut, (long) Math.ceil(1.5f * settings.autoSnoozeTimeInMillis));
    }

    public void setVolume(int volume) {
        Log.i(TAG, String.format("setVolume(%d)", volume));
        AudioManager audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (audioManager == null) return;
        currentAlarmVolume = audioManager.getStreamVolume(AudioManager.STREAM_ALARM);
        Log.i(TAG, String.format("volume = %d/%d", currentAlarmVolume, audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)));
        try {
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, volume, 0);
        } catch (SecurityException e) {
            Log.e(TAG, "Failed to set alarm volume: Not allowed to change Do Not Disturb state", e);
        }
    }

    private void restoreVolume() {
        AudioManager audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (audioManager == null) return;
        try {
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, currentAlarmVolume, 0);
        } catch (SecurityException e) {
            Log.e(TAG, "Failed to restore alarm volume: Not allowed to change Do Not Disturb state", e);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "onStartCommand() called.");

        Bundle extras = intent.getExtras();
        if (extras != null) {
            if (intent.hasExtra("start alarm")) {
                isRunning = true;
                settings = new Settings(this);
                alarmTime = new SimpleTime(intent.getExtras());
                setVolume(settings.alarmVolume);
                maxVolumePercent = Math.max(1, settings.getAlarmMaxVolumePercent());
                fadeInDelay = settings.alarmFadeInDurationSeconds * 1000L / maxVolumePercent;
                int FADEOUT_TIME_MILLIS = 10000;
                fadeOutDelay = FADEOUT_TIME_MILLIS / maxVolumePercent;

                AlarmPlay();
                setTimerForFadeOut();
                NightDreamActivity.start(this);
            }
        }

        return Service.START_REDELIVER_INTENT;
    }

    private void startForeground() {
        NotificationCompat.Builder noteBuilder =
                Utility.buildNotification(this, Config.NOTIFICATION_CHANNEL_ID_SERVICES)
                        .setContentTitle(getString(R.string.alarm))
                        .setSmallIcon(R.drawable.ic_audio)
                        .setPriority(NotificationCompat.PRIORITY_MIN);

        Notification note = noteBuilder.build();

        note.flags |= Notification.FLAG_NO_CLEAR;
        note.flags |= Notification.FLAG_FOREGROUND_SERVICE;
        startForeground(1337, note);
    }

    private boolean setDataSource(Uri soundUri) {
        if (soundUri == null) return false;
        try {
            mMediaPlayer.setDataSource(this, soundUri);
        } catch (IOException | IllegalStateException | SecurityException e) {
            Log.e(TAG, "Failed to set data source for URI: " + soundUri, e);
            return false;
        }
        return true;
    }

    @Override
    public boolean onError(MediaPlayer mp, int what, int extra) {
        Log.e(TAG, "MediaPlayer.error: " + what + " " + extra);
        return false;
    }

    @Override
    public void onBufferingUpdate(MediaPlayer mp, int percent) {
        Log.e(TAG, "onBufferingUpdate " + percent);
    }

    @Override
    public void onCompletion(MediaPlayer mp) {
        Log.i(TAG, "onCompletion ");
        handler.removeCallbacks(fadeOut);

        long now = System.currentTimeMillis();
        if (now - startTime > settings.autoSnoozeTimeInMillis) {
            autoSnooze();
        } else { // restart
            mMediaPlayer.stop();
            try {
                mMediaPlayer.prepare();
            } catch (IOException e) {
                Log.e(TAG, "MediaPlayer.prepare() failed", e);
            } catch (IllegalStateException e) {
                Log.e(TAG, "MediaPlayer.prepare() failed", e);
            }
            mMediaPlayer.start();
        }
    }

    private void autoSnooze() {
        handler.removeCallbacks(fadeOut);
        handler.removeCallbacks(fadeIn);
        AlarmHandlerService.autoSnooze(context);
    }

    public void AlarmPlay() {
        AlarmStop();
        Log.i(TAG, "AlarmPlay()");
        startTime = System.currentTimeMillis();
        mMediaPlayer = new MediaPlayer();
        mMediaPlayer.setAudioAttributes(
                new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
        );
        mMediaPlayer.setOnCompletionListener(this);
        mMediaPlayer.setOnErrorListener(this);
        mMediaPlayer.setOnBufferingUpdateListener(this);
        mMediaPlayer.setLooping(false);

        boolean result;
        Uri soundUri = getAlarmToneUri();
        result = setDataSource(soundUri);
        if (!result) {
            soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            result = setDataSource(soundUri);
        }

        if (!result) {
            Log.e(TAG, "Could not set the data source !");
            handler.removeCallbacks(fadeOut);
            handler.removeCallbacks(fadeIn);
            AlarmStop();
            handler.postDelayed(retry, 10000);
            return;
        }

        try {
            mMediaPlayer.prepare();
        } catch (IOException e) {
            Log.e(TAG, "MediaPlayer.prepare() failed", e);
        } catch (IllegalStateException e) {
            Log.e(TAG, "MediaPlayer.prepare() failed", e);
        }

        if (settings.alarmFadeIn) {
            currentVolume = 0.f;
            // mute mediaplayer volume immediately, before it starts playing
            if (mMediaPlayer != null) {
                mMediaPlayer.setVolume(currentVolume, currentVolume);
            }
            handler.post(fadeIn);
        }

        mMediaPlayer.start();
        if (alarmTime != null) {
            Log.i(TAG, "vibrate = " + alarmTime.vibrate);
            if (alarmTime.vibrate) {
                vibrator.startVibration();
            }
        }
    }

    private void AlarmStop() {
        vibrator.stopVibration();
        if (mMediaPlayer != null) {
            if (mMediaPlayer.isPlaying()) {
                Log.i(TAG, "AlarmStop()");
                mMediaPlayer.stop();
            }
            mMediaPlayer.release();
            mMediaPlayer = null;
        }
    }

    public Uri getAlarmToneUri() {
        if (alarmTime != null && !Utility.isEmpty(alarmTime.soundUri)) {
            Log.d(TAG, "soundUri = " + alarmTime.soundUri);
            try {
                return Uri.parse(alarmTime.soundUri);
            } catch (Exception e) {
                Log.e(TAG, "Exception", e);
            }
        }

        return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
    }
}
