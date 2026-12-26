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

package com.firebirdberlin.nightdream.repositories;

import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.firebirdberlin.nightdream.Settings;

public class FlashlightProvider {

    private static final String TAG = FlashlightProvider.class.getSimpleName();
    private static final boolean DEBUG_LONG_PRESS = false;
    private final CameraManager camManager;
    private final Context context;
    @Nullable
    private final String cameraId;
    private boolean isOn;

    private final Handler tuningHandler = new Handler(Looper.getMainLooper());
    private boolean isTuning = false;
    private int tuningCurrentLevel = 1;
    private int tuningStep = 1;
    private boolean tuningIsIncreasing = true;
    private boolean tuningIsBlinking = false;
    @Nullable
    private Runnable tuningCallback = null;

    private final Runnable tuningRunnable = this::runTuningStep;

    private void runTuningStep() {
        if (!isTuning) {
            return;
        }

        boolean hasControl = hasTorchStrengthControl();
        int maxLevel = hasControl ? getMaxTorchStrengthLevel() : 5;
        if (hasControl && maxLevel <= 1) {
            return;
        }

        if (tuningIsBlinking) {
            tuningIsBlinking = false;
            tuningIsIncreasing = false;
            Log.d(TAG, "DEBUG: Tuning blink finished, decreasing brightness");
            if (hasControl) {
                setTorchStrengthLevel(maxLevel);
            } else {
                turnFlashlightOn();
            }
            if (tuningCallback != null) {
                tuningCallback.run();
            }
            tuningHandler.postDelayed(tuningRunnable, 150);
            return;
        }

        if (tuningIsIncreasing) {
            tuningCurrentLevel += tuningStep;
            if (tuningCurrentLevel >= maxLevel) {
                tuningCurrentLevel = maxLevel;
                Log.d(TAG, "DEBUG: Tuning reached max level (" + maxLevel + "), blinking once");
                if (hasControl) {
                    setTorchStrengthLevel(maxLevel);
                } else {
                    turnFlashlightOn();
                }
                if (tuningCallback != null) {
                    tuningCallback.run();
                }
                tuningIsBlinking = true;
                try {
                    if (cameraId != null) {
                        camManager.setTorchMode(cameraId, false);
                    }
                } catch (CameraAccessException e) {
                    Log.e(TAG, "Failed to blink torch", e);
                }
                tuningHandler.postDelayed(tuningRunnable, 120);
                return;
            }
        } else {
            tuningCurrentLevel -= tuningStep;
            if (tuningCurrentLevel <= 1) {
                tuningCurrentLevel = 1;
                tuningIsIncreasing = true;
                Log.d(TAG, "DEBUG: Tuning reached min level (1), increasing brightness");
            }
        }

        Log.d(TAG, "DEBUG: Tuning step level: " + tuningCurrentLevel + "/" + maxLevel
                + (hasControl ? "" : " [Simulated]"));
        if (hasControl) {
            setTorchStrengthLevel(tuningCurrentLevel);
        }
        if (tuningCallback != null) {
            tuningCallback.run();
        }
        tuningHandler.postDelayed(tuningRunnable, 250);
    }

    public FlashlightProvider(@NonNull Context context) {
        this.context = context;
        isOn = Settings.getFlashlightIsOn(context);
        camManager = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
        cameraId = getCameraId();
    }

    public boolean hasCameraFlash() {
        return context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
                && cameraId != null;
    }

    public boolean hasTorchStrengthControl() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && cameraId != null) {
            try {
                CameraCharacteristics c = camManager.getCameraCharacteristics(cameraId);
                Integer maxLevel = c.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL);
                return maxLevel != null && maxLevel > 1;
            } catch (CameraAccessException e) {
                Log.e(TAG, "Failed to check torch strength control", e);
            }
        }
        return false;
    }

    public int getMaxTorchStrengthLevel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && cameraId != null) {
            try {
                CameraCharacteristics c = camManager.getCameraCharacteristics(cameraId);
                Integer maxLevel = c.get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL);
                if (maxLevel != null) {
                    return maxLevel;
                }
            } catch (CameraAccessException e) {
                Log.e(TAG, "Failed to get max torch strength level", e);
            }
        }
        return 1;
    }

    public int getTorchStrengthLevel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && cameraId != null) {
            try {
                return camManager.getTorchStrengthLevel(cameraId);
            } catch (CameraAccessException e) {
                Log.e(TAG, "Failed to get torch strength level", e);
            }
        }
        return Settings.getFlashlightStrength(context);
    }

    public void setTorchStrengthLevel(int strength) {
        if (cameraId == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && hasTorchStrengthControl()) {
            try {
                int maxLevel = getMaxTorchStrengthLevel();
                int targetStrength = Math.max(1, Math.min(strength, maxLevel));
                camManager.turnOnTorchWithStrengthLevel(cameraId, targetStrength);
                Log.d(TAG, "setTorchStrengthLevel: " + targetStrength);
                Settings.setFlashlightIsOn(context, true);
                Settings.setFlashlightStrength(context, targetStrength);
                isOn = true;
            } catch (CameraAccessException e) {
                Log.e(TAG, "Failed to set torch strength level", e);
            }
        } else {
            turnFlashlightOn();
        }
    }

    private void turnFlashlightOn() {
        if (cameraId == null) return;

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && hasTorchStrengthControl()) {
                int savedStrength = Settings.getFlashlightStrength(context);
                int maxLevel = getMaxTorchStrengthLevel();
                int targetStrength = savedStrength;
                if (targetStrength <= 0 || targetStrength > maxLevel) {
                    CameraCharacteristics c = camManager.getCameraCharacteristics(cameraId);
                    Integer defaultLevel =
                            c.get(CameraCharacteristics.FLASH_INFO_STRENGTH_DEFAULT_LEVEL);
                    targetStrength = (defaultLevel != null && defaultLevel > 0) ? defaultLevel : maxLevel;
                }
                camManager.turnOnTorchWithStrengthLevel(cameraId, targetStrength);
                Settings.setFlashlightStrength(context, targetStrength);
            } else {
                camManager.setTorchMode(cameraId, true);
            }
        } catch (CameraAccessException e) {
            Log.e(TAG, "Failed to turn on torch mode", e);
            return;
        }
        Settings.setFlashlightIsOn(context, true);
        isOn = true;
    }

    private void turnFlashlightOff() {
        if (cameraId == null) return;

        try {
            camManager.setTorchMode(cameraId, false);
        } catch (CameraAccessException e) {
            Log.e(TAG, "Failed to turn off torch mode", e);
        }
        Settings.setFlashlightIsOn(context, false);
        isOn = false;
    }

    public void toggleFlashlight() {
        if (isOn) {
            turnFlashlightOff();
        } else {
            turnFlashlightOn();
        }
    }

    public boolean isFlashlightOn() {
        return Settings.getFlashlightIsOn(context);
    }

    public void startTuning(@Nullable Runnable callback) {
        if ((!hasTorchStrengthControl() && !DEBUG_LONG_PRESS) || isTuning) return;

        isTuning = true;
        tuningCallback = callback;
        boolean hasControl = hasTorchStrengthControl();
        int maxLevel = hasControl ? getMaxTorchStrengthLevel() : 5;
        tuningStep = 1;

        if (!isFlashlightOn()) {
            turnFlashlightOn();
        }

        tuningCurrentLevel = hasControl ? getTorchStrengthLevel() : 1;
        if (tuningCurrentLevel <= 0) {
            tuningCurrentLevel = 1;
        }

        if (tuningCurrentLevel >= maxLevel) {
            tuningIsIncreasing = false;
        } else {
            tuningIsIncreasing = true;
        }
        tuningIsBlinking = false;

        Log.d(TAG, "DEBUG: startTuning(): hasTorchStrengthControl=" + hasControl
                + ", currentLevel=" + tuningCurrentLevel + ", maxLevel=" + maxLevel + ", step=" + tuningStep);

        tuningHandler.removeCallbacks(tuningRunnable);
        tuningHandler.post(tuningRunnable);
    }

    public void stopTuning() {
        boolean hasControl = hasTorchStrengthControl();
        Log.d(TAG, "DEBUG: stopTuning(): called, isTuning=" + isTuning + ", final level=" + tuningCurrentLevel + (hasControl ? "" : " [Simulated]"));
        isTuning = false;
        tuningHandler.removeCallbacks(tuningRunnable);
        if (tuningIsBlinking && hasControl) {
            setTorchStrengthLevel(tuningCurrentLevel);
        }
        tuningIsBlinking = false;
        tuningCallback = null;
    }

    public boolean isTuning() {
        return isTuning;
    }

    @Nullable
    private String getCameraId() {
        try {
            String[] ids = camManager.getCameraIdList();
            for (String id : ids) {
                CameraCharacteristics c = camManager.getCameraCharacteristics(id);
                Boolean hasFlash = c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                Integer flashDirection = c.get(CameraCharacteristics.LENS_FACING);
                if (hasFlash != null && hasFlash && flashDirection != null
                        && flashDirection == CameraCharacteristics.LENS_FACING_BACK) {
                    return id;
                }
            }
        } catch (CameraAccessException e) {
            Log.e(TAG, "Failed to get camera ID list", e);
        }
        return null;
    }
}