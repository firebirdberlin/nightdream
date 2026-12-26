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

package com.firebirdberlin.nightdream;

import static android.text.format.DateFormat.getBestDateTimePattern;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Point;
import android.graphics.Typeface;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.text.format.DateFormat;
import android.util.Log;

import androidx.core.content.ContextCompat;
import androidx.preference.PreferenceManager;

import com.firebirdberlin.nightdream.events.OnSleepTimeChanged;
import com.firebirdberlin.nightdream.models.BatteryValue;
import com.firebirdberlin.nightdream.models.FontCache;
import com.firebirdberlin.nightdream.models.SimpleTime;
import com.firebirdberlin.nightdream.services.ScreenWatcherService;
import com.firebirdberlin.nightdream.ui.DirectionIconView;
import com.firebirdberlin.nightdream.ui.ClockLayout;
import com.firebirdberlin.openweathermapapi.models.City;
import com.firebirdberlin.openweathermapapi.models.WeatherEntry;
import com.firebirdberlin.radiostreamapi.models.FavoriteRadioStations;
import com.firebirdberlin.radiostreamapi.models.RadioStation;

import com.firebirdberlin.nightdream.events.AppEventBus;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class Settings {
    public static final String PREFS_KEY = "NightDream preferences";
    public final static int BACKGROUND_BLACK = 1;
    public final static int BACKGROUND_GRADIENT = 2;
    public final static int BACKGROUND_IMAGE = 3;
    public final static int BACKGROUND_SLIDESHOW = 4;
    public final static int BACKGROUND_TRANSPARENT = 5;
    public final static int SLIDESHOW_STYLE_CROPPED = 1;
    public final static int SLIDESHOW_STYLE_CENTER = 2;
    public final static int SLIDESHOW_STYLE_ANIMATED = 3;
    public final static int NIGHT_MODE_ACTIVATION_MANUAL = 0;
    public final static int NIGHT_MODE_ACTIVATION_AUTOMATIC = 1;
    public final static int NIGHT_MODE_ACTIVATION_SCHEDULED = 2;

    public final static int WEATHER_ICON_MODE_DEFAULT = 1;
    public final static int WEATHER_ICON_MODE_COLORED = 2;
    public final static int WEATHER_ICON_MODE_ANIMATED = 3;

    public final static int WIND_DIRECTION_ICON_HEADING = DirectionIconView.MODE_HEADING;
    public final static int WIND_DIRECTION_ICON_ORIGIN = DirectionIconView.MODE_ORIGIN;

    private static final String TAG = Settings.class.getSimpleName();
    private static final String FAVORITE_RADIO_STATIONS_KEY = "favoriteRadioStations";
    private boolean activateDoNotDisturb = false;
    public boolean activateDoNotDisturbAllowPriority = true;
    public boolean alwaysOnStartWithLockedUI = false;
    public boolean allow_screen_off = false;
    public boolean alarmFadeIn = true;
    private boolean standbyEnabledWhileDisconnected = false;
    public boolean standbyEnabledWhileDisconnectedScreenUp = false;
    public boolean autoBrightness = false;
    public boolean clockLayoutMirrorText = false;
    public boolean doubleTapToFinish = true;
    private boolean speakTime = false;
    public boolean handle_power = false;
    public boolean handle_power_disconnection = true;
    public boolean handle_power_disconnection_at_time_range_end = true;
    public boolean handle_power_desk = false;
    public boolean handle_power_car = false;
    public boolean handle_power_ac = false;
    public boolean handle_power_usb = false;
    public boolean handle_power_wireless = false;
    public boolean hideBackgroundImage = false;
    public boolean muteRinger = false;
    public boolean notifyForUpcomingAlarms = false;
    public boolean persistentBatteryValueWhileCharging = true;
    public ScreenProtectionModes screenProtection = ScreenProtectionModes.MOVE;
    public boolean showDate = true;
    private boolean showWeather = false;
    public boolean showApparentTemperature = false;
    public boolean showTemperature = true;
    public boolean showWindSpeed = true;
    public int windDirectionIconMode = WIND_DIRECTION_ICON_HEADING;
    public boolean showPollen = false;
    private boolean useDeviceLock = false;
    public boolean stopAlarmOnTap = false;
    public boolean stopAlarmOnLongPress = false;
    public boolean stopAlarmWithSlider = true;
    public boolean useAlarmSwipeGesture = false;
    public static final String ALARM_SWIPE_MODE_ALARM = "alarm";
    public static final String ALARM_SWIPE_MODE_TIMER = "timer";
    public String alarmSwipeMode = ALARM_SWIPE_MODE_ALARM;
    public boolean showAlarmsPersistently = false;
    public boolean isUIlocked = false;
    public boolean radioStreamMusicIsAllowedForAlarms = false;
    public boolean radioStreamRequireWiFi = false;
    public boolean keepRadioStreamRunning = true;
    private boolean scheduledAutoStartEnabled = false;
    public boolean scheduledAutoStartChargerRequired = true;
    private float nightModeBrightness = 0.f;
    public float maxBrightness = 1.f;
    public float maxBrightnessBattery = 1.f;
    public double location_lon = 0.d;
    public double location_lat = 0.d;
    public long location_time = -1L;
    public String location_provider = LocationManager.NETWORK_PROVIDER;
    public float minIlluminance = 15.f; // lux
    public float scaleClock = 1.f;
    public float scaleClockPortrait = -1.f;
    public float scaleClockLandscape = -1.f;

    public int alarmVolume = 3;
    public int alarmVolumeReductionPercent = 0;
    public int alarmFadeInDurationSeconds = 10;
    private int alarmFadeInMaxVolumePercent = 100;
    public int slideshowStyle = 1;
    public int backgroundImageDuration = 4;
    public int clockBackgroundTransparency = 4;
    public boolean fade_clock = false;
    public boolean background_zoomin = false;
    public boolean background_fadein = false;
    public boolean background_movein = false;
    public boolean background_exif = false;
    public int background_movein_style = 1;
    public int weather_icon = 1;
    public int background_filter = 1;
    public boolean background_mode_auto_color = false;
    public int clockColor;
    public int clockColorNight;
    public int nightModeActivationMode;
    public int secondaryColor;
    public int secondaryColorNight;
    public String rssURL="";
    public String rssCharSet="";
    public int rssIntervalMode;
    private boolean rssEnabled = false;
    public long rssTickerSpeed=10L;
    public float rssTextSize;
    public int gradientStartColor;
    public int gradientEndColor;
    public int sensitivity = 1;
    public int temperatureUnit = WeatherEntry.CELSIUS;
    public int speedUnit = WeatherEntry.METERS_PER_SECOND;
    public int screenOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR;
    public int alwaysOnBatteryLevel = 0;
    public int alwaysOnTimeRangeStartInMinutes = -1;
    public int alwaysOnTimeRangeEndInMinutes = -1;
    public int autostartTimeRangeStartInMinutes = -1;
    public int autostartTimeRangeEndInMinutes = -1;
    public int scheduledAutoStartTimeRangeStartInMinutes = -1;
    public int scheduledAutoStartTimeRangeEndInMinutes = -1;
    public int nightModeTimeRangeStartInMinutes = -1;
    public int nightModeTimeRangeEndInMinutes = -1;
    public int nextAlarmTimeMinutes = 0;
    public int sleepTimeInMinutesDefaultValue = 30;
    public int unlockCount = 0;
    public long lastUnlockHintShownTime = 0L;
    public long lastReviewRequestTime = 0L;
    public long sleepTimeInMillis = 0L; // 5 min
    public long snoozeTimeInMillis = 300000; // 5 min
    public boolean snoozeUsingVolumeButtons = false;
    public long autoSnoozeTimeInMillis = 120000; // 2 min
    public int autoSnoozeCycles = 20;
    public String AlarmToneUri = "";
    public String AlarmToneName = "";
    public String backgroundImageURI = "";
    public String dateFormat;
    public String timeFormat;
    private WeatherEntry weatherEntry;
    public Set<Integer> autostartWeekdays;
    public Set<Integer> alwaysOnWeekdays;
    public Set<Integer> scheduledAutostartWeekdays;
    public Set<Integer> dndWeekdays;
    public int dndTimeRangeStartInMinutes = -1;
    public int dndTimeRangeEndInMinutes = -1;
    public boolean playNotificationSoundsEnabled = false;
    public int notificationSoundIntervalMinutes = 5;
    public double NOISE_AMPLITUDE_WAKE = Config.NOISE_AMPLITUDE_WAKE;
    public double NOISE_AMPLITUDE_SLEEP = Config.NOISE_AMPLITUDE_SLEEP;
    public int clockLayout;
    boolean autostartForNotifications = true;
    public boolean showBattery = true;
    boolean showBatteryWarning = false;
    int batteryTimeout = 5;
    SharedPreferences settings;
    private final CryptoManager cryptoManager;
    private int background_mode = BACKGROUND_BLACK;
    private final Context mContext;
    private boolean reactivate_screen_on_noise = false;
    private boolean ambientNoiseDetection;
    private String bgpath = "";
    private final PurchaseManager purchaseManager;

    public Settings(Context context) {
        this.mContext = context;
        purchaseManager = PurchaseManager.getInstance(context.getApplicationContext());
        settings = context.getSharedPreferences(PREFS_KEY, 0);
        cryptoManager = new CryptoManager();

        reload();
    }

    public Settings(SharedPreferences sharedPreferences) {
        this.mContext = null;
        purchaseManager = null;
        settings = sharedPreferences;
        cryptoManager = new CryptoManager();

        reload();
    }

    public String getString(String key) {
        String val = settings.getString(key, null);
        if ("smart_home_avm_password".equals(key) && val != null) {
            String decrypted = cryptoManager.decrypt(val);
            if (decrypted != null) {
                return decrypted;
            }
            // Migration: If decryption fails, it might be plaintext.
            // Encrypt it now for next time.
            String encrypted = cryptoManager.encrypt(val);
            if (encrypted != null) {
                settings.edit().putString(key, encrypted).apply();
            }
            return val;
        }
        return val;
    }

    private static FavoriteRadioStations getFavoriteRadioStations(SharedPreferences preferences) {
        String json = preferences.getString(FAVORITE_RADIO_STATIONS_KEY, null);
        if (json != null) {
            try {
                FavoriteRadioStations stations = FavoriteRadioStations.fromJson(json);
                return stations;
            } catch (JSONException e) {
                Log.e(TAG, "error converting json to FavoriteRadioStations", e);
            }
        }
        return new FavoriteRadioStations();

    }

    static void setFavoriteWeatherLocations(Context context, List<City> cities) {
        SharedPreferences preferences = getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = preferences.edit();
        while (cities.size() > 5) {
            cities.remove(0);
        }
        for (int i = 0; i < 5; i++) {
            String key = String.format("favoriteWeatherLocation_%d", i);
            City city = (i < cities.size()) ? cities.get(i) : null;
            if (city == null) {
                edit.putString(key, "");
            } else {
                edit.putString(key, city.toJson());
            }
        }
        edit.apply();
    }

    static ArrayList<City> getFavoriteWeatherLocations(Context context) {
        SharedPreferences preferences = getDefaultSharedPreferences(context);
        ArrayList<City> cities = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            String key = String.format("favoriteWeatherLocation_%d", i);
            String json = preferences.getString(key, "");
            if (!json.isEmpty()) {
                cities.add(City.fromJson(json));
            }
        }
        return cities;
    }

    public static long getSnoozeTimeMillis(Context context) {
        SharedPreferences preferences = context.getSharedPreferences(PREFS_KEY, 0);
        return 60000L * preferences.getInt("snoozeTimeInMinutes", 5);
    }

    public static int getAutoSnoozeCycles(Context context) {
        SharedPreferences preferences = context.getSharedPreferences(PREFS_KEY, 0);
        return preferences.getInt("autoSnoozeCycles", 20);
    }

    public static void setDefaultAlarmTone(Context context, String uriString) {
        SharedPreferences preferences = getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = preferences.edit();
        edit.putString("defaultAlarmTone", uriString);
        edit.apply();
    }

    public static boolean shallNotifyForUpcomingAlarms(Context context) {
        SharedPreferences preferences = context.getSharedPreferences(PREFS_KEY, 0);
        if (preferences == null) {
            Log.i(TAG, "preferences is NULL");
            return false;
        }
        return preferences.getBoolean("notifyForUpcomingAlarms", false);
    }

    public static void setDefaultAlarmRadioStation(Context context, int stationIndex) {
        SharedPreferences preferences = getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = preferences.edit();
        edit.putInt("defaultAlarmRadioStation", stationIndex);
        edit.apply();
    }

    public static int getDefaultRadioStation(Context context) {
        SharedPreferences preferences = getDefaultSharedPreferences(context);
        if (preferences == null) {
            return -1;
        }
        return preferences.getInt("defaultAlarmRadioStation", -1);
    }

    public static void setLastActiveRadioStation(Context context, int stationIndex) {
        SharedPreferences preferences = getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = preferences.edit();
        edit.putInt("lastActiveRadioStation", stationIndex);
        edit.apply();
    }

    public static int getLastActiveRadioStation(Context context) {
        SharedPreferences preferences = getDefaultSharedPreferences(context);
        if (preferences == null) {
            return -1;
        }
        return preferences.getInt("lastActiveRadioStation", -1);
    }

    public static String getDefaultAlarmTone(Context context) {
        SharedPreferences preferences = getDefaultSharedPreferences(context);
        if (preferences == null) {
            return null;
        }
        return preferences.getString("defaultAlarmTone", null);
    }

    public static SharedPreferences getDefaultSharedPreferences(Context context) {
        return context.getSharedPreferences("defaults", Context.MODE_PRIVATE);
    }

    public static boolean showNotification(Context context) {
        Resources res = context.getResources();
        boolean enabled = res.getBoolean(R.bool.use_NotificationListenerService);
        SharedPreferences preferences = context.getSharedPreferences(PREFS_KEY, 0);
        if (preferences == null) {
            return enabled;
        }
        return enabled && preferences.getBoolean("showNotification", true);
    }

    public static boolean showNotificationPreview(Context context) {
        Resources res = context.getResources();
        SharedPreferences preferences = context.getSharedPreferences(PREFS_KEY, 0);
        PurchaseManager purchaseManager = PurchaseManager.getInstance(context);
        if (preferences == null || !purchaseManager.isPurchased(PurchaseManager.ITEM_ACTIONS)) {
            return false;
        }
        boolean enabled = res.getBoolean(R.bool.use_NotificationListenerService);
        return enabled && preferences.getBoolean("showNotificationPreview", false);
    }

    public static boolean showMediaStyleNotification(Context context) {
        Resources res = context.getResources();
        PurchaseManager purchaseManager = PurchaseManager.getInstance(context);
        SharedPreferences preferences = context.getSharedPreferences(PREFS_KEY, 0);
        if (preferences == null || !purchaseManager.isPurchased(PurchaseManager.ITEM_ACTIONS)) {
            return false;
        }
        boolean enabled = res.getBoolean(R.bool.use_NotificationListenerService);
        return enabled && preferences.getBoolean("showMediaStyleNotification", false);
    }

    public static boolean useNotificationStatusBar(Context context) {
        SharedPreferences preferences = context.getSharedPreferences(PREFS_KEY, 0);
        PurchaseManager purchaseManager = PurchaseManager.getInstance(context);
        if (preferences == null || !purchaseManager.isPurchased(PurchaseManager.ITEM_ACTIONS)) {
            return true;
        }
        return preferences.getBoolean("showNotificationsInStatusBar", true);
    }

    public static int getNotificationContainerResourceId(Context context) {
        return useNotificationStatusBar(context) ?  R.id.notificationstatusbar: R.id.notificationbar;
    }

    public static int getMinNotificationImportance(Context context) {
        SharedPreferences preferences = context.getSharedPreferences(PREFS_KEY, 0);
        PurchaseManager purchaseManager = PurchaseManager.getInstance(context);
        if (preferences == null || !purchaseManager.isPurchased(PurchaseManager.ITEM_ACTIONS)) {
            return 3;
        }
        String val = preferences.getString("minNotificationImportance", "3");
        return Integer.parseInt(val);
    }

    public static void setFlashlightIsOn(Context context, boolean isOn) {
        SharedPreferences preferences = getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = preferences.edit();
        edit.putBoolean("flashlightIsOn", isOn);
        edit.apply();
    }

    public static boolean getFlashlightIsOn(Context context) {
        SharedPreferences preferences = getDefaultSharedPreferences(context);
        if (preferences == null) {
            return false;
        }
        return preferences.getBoolean("flashlightIsOn", false);
    }

    public static void setFlashlightStrength(Context context, int strength) {
        SharedPreferences preferences = getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = preferences.edit();
        edit.putInt("flashlightStrength", strength);
        edit.apply();
    }

    public static int getFlashlightStrength(Context context) {
        SharedPreferences preferences = getDefaultSharedPreferences(context);
        if (preferences == null) {
            return -1;
        }
        return preferences.getInt("flashlightStrength", -1);
    }

    public String getWeatherProviderString() {
        return settings.getString("weatherProvider", "3");
    }

    public WeatherProvider getWeatherProvider() {
        String provider = settings.getString("weatherProvider", "3");
        switch (provider) {
            case "1":
            case "2":
                return WeatherProvider.BRIGHT_SKY;
            case "3":
                return WeatherProvider.MET_NO;
            case "4":
                return WeatherProvider.OPEN_METEO;
            case "0":
            default:
                return WeatherProvider.OPEN_WEATHER_MAP;
        }
    }

    public void reload() {
        String defaultAlarmUri = "";
        try {
            if (android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI != null) {
                defaultAlarmUri = android.provider.Settings.System.DEFAULT_ALARM_ALERT_URI.toString();
            }
        } catch (Exception ignored) {}
        AlarmToneUri = settings.getString("AlarmToneUri", defaultAlarmUri);
        AlarmToneName = settings.getString("AlarmToneName", "");
        activateDoNotDisturb = settings.getBoolean("activateDoNotDisturb", false);
        activateDoNotDisturbAllowPriority = settings.getBoolean("activateDoNotDisturbAllowPriority", true);
        allow_screen_off = settings.getBoolean("allow_screen_off", false);
        alwaysOnStartWithLockedUI = settings.getBoolean("alwaysOnStartWithLockedUI", false);
        reactivate_screen_on_noise = settings.getBoolean("reactivate_screen_on_noise", false);
        alarmVolume = settings.getInt("alarmVolume", 3);
        alarmFadeIn = settings.getBoolean("alarmFadeIn", true);
        notifyForUpcomingAlarms = settings.getBoolean("notifyForUpcomingAlarms", false);
        alarmFadeInDurationSeconds = settings.getInt("alarmFadeInDurationSeconds", 10);
        alarmVolumeReductionPercent = settings.getInt("alarmVolumeReductionPercent", 0);
        alarmFadeInMaxVolumePercent = settings.getInt("alarmFadeInMaxVolumePercent", 100 - alarmVolumeReductionPercent);
        ambientNoiseDetection = settings.getBoolean("ambientNoiseDetection", false);
        autostartForNotifications = settings.getBoolean("autostartForNotifications", false);
        standbyEnabledWhileDisconnected = settings.getBoolean("standbyEnabledWhileDisconnected", false);
        standbyEnabledWhileDisconnectedScreenUp = settings.getBoolean("standbyEnabledWhileDisconnectedScreenUp", false);
        autoBrightness = settings.getBoolean("autoBrightness", false);
        clockLayoutMirrorText = settings.getBoolean("clockLayoutMirrorText", false);
        doubleTapToFinish = settings.getBoolean("doubleTapToFinish", true);
        speakTime = settings.getBoolean("speakTime", false);
        alwaysOnTimeRangeStartInMinutes = settings.getInt("always_on_time_range_start_minutes", -1);
        alwaysOnTimeRangeEndInMinutes = settings.getInt("always_on_time_range_end_minutes", -1);
        alwaysOnBatteryLevel = settings.getInt("alwaysOnBatteryLevel", 0);

        autostartTimeRangeStartInMinutes = settings.getInt("autostart_time_range_start_minutes", -1);
        autostartTimeRangeEndInMinutes = settings.getInt("autostart_time_range_end_minutes", -1);
        scheduledAutoStartTimeRangeEndInMinutes = settings.getInt("scheduledAutoStartTimeRange_end_minutes", -1);
        scheduledAutoStartTimeRangeStartInMinutes = settings.getInt("scheduledAutoStartTimeRange_start_minutes", -1);
        background_mode = Integer.parseInt(settings.getString("backgroundMode", "1"));
        slideshowStyle = Integer.parseInt(settings.getString("slideshowStyle", "1"));
        backgroundImageDuration = Integer.parseInt(settings.getString("backgroundImageDuration", "4"));
        clockBackgroundTransparency = 255 - settings.getInt("clockBackgroundTransparency", 100);
        background_fadein = getBackgroundImageFadeIn();
        background_zoomin = getBackgroundImageZoomIn();
        background_movein = getBackgroundImageMoveIn();
        background_movein_style = Integer.parseInt(settings.getString("backgroundMovein", "1"));
        background_filter = Integer.parseInt(settings.getString("backgroundImageFilter", "1"));
        background_exif = settings.getBoolean("backgroundEXIF", false);
        fade_clock = settings.getBoolean("fadeClock", false);
        background_mode_auto_color = settings.getBoolean("autoAccentColor", true);
        rssURL = settings.getString("rssURL", getDefaultRssUrl());
        rssCharSet = settings.getString("rssCharSetMode", "utf-8");
        rssEnabled = settings.getBoolean("enableRSS", false);
        rssIntervalMode = Integer.parseInt(settings.getString("rssIntervalMode", "60"));
        rssTickerSpeed = Long.parseLong(settings.getString("rssTickerSpeed", "10"));
        rssTextSize = Float.parseFloat(settings.getString("rssTextSizeMode", "0"));
        handle_power = settings.getBoolean("handle_power", false);
        handle_power_disconnection = settings.getBoolean("handle_power_disconnection", false);
        handle_power_disconnection_at_time_range_end =
                settings.getBoolean("handle_power_disconnection_at_time_range_end", true);
        hideBackgroundImage = settings.getBoolean("hideBackgroundImage", false);
        scheduledAutoStartEnabled = settings.getBoolean("scheduledAutoStartEnabled", false);
        scheduledAutoStartChargerRequired = settings.getBoolean("scheduledAutoStartChargerRequired", true);
        bgpath = settings.getString("BackgroundImage", "");
        backgroundImageURI = settings.getString("backgroundImageURI", "");
        final String defaultColorString = "#2196F3";
        clockColor = settings.getInt("clockColor", Color.parseColor(defaultColorString));
        clockColorNight = settings.getInt("primaryColorNight", Color.parseColor("#1E3A8A"));
        clockLayout = Integer.parseInt(settings.getString("clockLayout", "0"));
        location_lat = getDouble("location_lat", 0.d);
        location_lon = getDouble("location_lon", 0.d);
        location_time = settings.getLong("location_time", -1L);
        location_provider = settings.getString("location_provider", LocationManager.NETWORK_PROVIDER);
        minIlluminance = settings.getFloat("minIlluminance", 15.f);
        muteRinger = settings.getBoolean("Night.muteRinger", false);

        initNextAlarmTime();
        nightModeBrightness = settings.getFloat("nightModeBrightness", nightModeBrightness);
        maxBrightness = 0.01f * settings.getInt("maxBrightness", 100);
        maxBrightnessBattery = 0.01f * settings.getInt("maxBrightnessBattery", 25);
        nightModeTimeRangeStartInMinutes = settings.getInt("nightmode_timerange_start_minutes", -1);
        nightModeTimeRangeEndInMinutes = settings.getInt("nightmode_timerange_end_minutes", -1);
        dndTimeRangeStartInMinutes = settings.getInt("dnd_time_range_start_minutes", -1);
        dndTimeRangeEndInMinutes = settings.getInt("dnd_time_range_end_minutes", -1);
        playNotificationSoundsEnabled = settings.getBoolean("playNotificationSoundsEnabled", false);
        try {
            notificationSoundIntervalMinutes = Integer.parseInt(settings.getString("notificationSoundIntervalMinutes", "5"));
        } catch (Exception e) {
            notificationSoundIntervalMinutes = 5;
        }
        unlockCount = settings.getInt("unlockCount", 0);
        lastUnlockHintShownTime = settings.getLong("lastUnlockHintShownTime", 0L);
        lastReviewRequestTime = settings.getLong("lastReviewRequestTime", 0L);
        persistentBatteryValueWhileCharging = settings.getBoolean("persistentBatteryValueWhileCharging", true);
        screenProtection = getScreenProtection();
        final String defaultSecondaryColorString = "#C2C2C2";
        secondaryColor = settings.getInt("secondaryColor", Color.parseColor(defaultSecondaryColorString));
        secondaryColorNight = settings.getInt("secondaryColorNight", Color.parseColor(defaultSecondaryColorString));
        gradientStartColor = settings.getInt("gradientStartColor", Color.parseColor("#000000"));
        gradientEndColor = settings.getInt("gradientEndColor", Color.parseColor("#303030"));
        scaleClock = settings.getFloat("scaleClock", 1.f);
        scaleClockPortrait = settings.getFloat("scaleClockPortrait", -1.f);
        scaleClockLandscape = settings.getFloat("scaleClockLandscape", -1.f);
        sensitivity = 10 - settings.getInt("NoiseSensitivity", 4);

        showBattery = settings.getBoolean("showBattery", true);
        showBatteryWarning = settings.getBoolean("showBatteryWarning", false);
        showDate = settings.getBoolean("showDate", true);
        showWeather = settings.getBoolean("showWeather", false);
        showApparentTemperature = settings.getBoolean("showApparentTemperature", false);
        showPollen = settings.getBoolean("showPollen", false);
        showTemperature = settings.getBoolean("showTemperature", true);
        showWindSpeed = settings.getBoolean("showWindSpeed", true);
        snoozeTimeInMillis = 60000L * settings.getInt("snoozeTimeInMinutes", 5);
        snoozeUsingVolumeButtons = settings.getBoolean("snoozeUsingVolumeButtons", false);
        autoSnoozeTimeInMillis = 60000L * settings.getInt("autoSnoozeTimeInMinutes", 2);
        autoSnoozeCycles = settings.getInt("autoSnoozeCycles", 20);

        String time = settings.getString("sleepTimeInMinutesDefaultValue", "30");
        sleepTimeInMinutesDefaultValue = time.isEmpty() ? -1 : Integer.parseInt(time);
        sleepTimeInMillis = settings.getLong("sleepTimeInMillis", 0L);

        speedUnit = Integer.parseInt(settings.getString("speedUnit", "1"));
        windDirectionIconMode = Integer.parseInt(settings.getString("windDirectionIconMode", "0"));
        screenOrientation = Integer.parseInt(settings.getString("screenOrientation", "-1"));
        temperatureUnit = Integer.parseInt(settings.getString("temperatureUnit", "1"));
        useDeviceLock = settings.getBoolean("useDeviceLock", false);
        nightModeActivationMode = Integer.parseInt(settings.getString("nightModeActivationMode", "0"));
        useAlarmSwipeGesture = settings.getBoolean("useAlarmSwipeGesture", false);
        alarmSwipeMode = settings.getString("alarmSwipeMode", ALARM_SWIPE_MODE_ALARM);
        showAlarmsPersistently = settings.getBoolean("showAlarmsPersistently", false);
        radioStreamMusicIsAllowedForAlarms = settings.getBoolean("radioStreamMusicIsAllowedForAlarms", false);
        radioStreamRequireWiFi = settings.getBoolean("radioStreamRequireWiFi", false);
        keepRadioStreamRunning = settings.getBoolean("keepRadioStreamRunning", true);
        isUIlocked = settings.getBoolean("isUIlocked", false);
        dateFormat = settings.getString("dateFormat", getDefaultDateFormat());
        timeFormat = settings.getString("timeFormat", getDefaultTimeFormat());
        weather_icon = Integer.parseInt(settings.getString("weatherIconMode", "1"));
        batteryTimeout = getBatteryTimeoutMinutes();

        NOISE_AMPLITUDE_SLEEP *= sensitivity;
        NOISE_AMPLITUDE_WAKE *= sensitivity;

        weatherEntry = getWeatherEntry();

        HashSet<String> defaultOptions = new HashSet<>(Collections.singleton("2"));
        if (mContext != null) {
            try {
                defaultOptions = new HashSet<>(Arrays.asList(
                        mContext.getResources().getStringArray(R.array.optionsStopAlarmsValuesDefault)
                ));
            } catch (Exception ignored) {
            }
        }
        Set<String> optionsStopAlarms = settings.getStringSet("optionsStopAlarms", defaultOptions);
        stopAlarmOnTap = optionsStopAlarms.contains("0");
        stopAlarmOnLongPress = optionsStopAlarms.contains("1");
        stopAlarmWithSlider = optionsStopAlarms.contains("2");
        if (!stopAlarmOnTap && !stopAlarmOnLongPress && !stopAlarmWithSlider) {
            stopAlarmOnTap = true;
        }
        setPowerSourceOptions();
        Set<String> defaultWeekdays = new HashSet<>(Arrays.asList("1", "2", "3", "4", "5", "6", "7"));
        Set<String> autostartWeekdaysStrings = settings.getStringSet("autostartWeekdays", defaultWeekdays);
        autostartWeekdays = new HashSet<>();
        for (String weekday : autostartWeekdaysStrings) {
            autostartWeekdays.add(Integer.valueOf(weekday));
        }
        Set<String> alwaysOnWeekdaysStrings = settings.getStringSet("always_on_weekdays", defaultWeekdays);
        alwaysOnWeekdays = new HashSet<>();
        for (String weekday : alwaysOnWeekdaysStrings) {
            alwaysOnWeekdays.add(Integer.valueOf(weekday));
        }
        Set<String> scheduledAutostartWeekdaysStrings = settings.getStringSet("scheduledAutoStartWeekdays", defaultWeekdays);
        scheduledAutostartWeekdays = new HashSet<>();
        for (String weekday : scheduledAutostartWeekdaysStrings) {
            scheduledAutostartWeekdays.add(Integer.valueOf(weekday));
        }
        Set<String> dndWeekdaysStrings = settings.getStringSet("dndWeekdays", defaultWeekdays);
        dndWeekdays = new HashSet<>();
        if (dndWeekdaysStrings != null) {
            for (String weekday : dndWeekdaysStrings) {
                dndWeekdays.add(Integer.valueOf(weekday));
            }
        }
    }

    public int getAlarmMaxVolumePercent() {
        return Math.max(1, (alarmFadeIn) ? alarmFadeInMaxVolumePercent : 100);
    }

    int getBatteryTimeoutMinutes() {
        return Integer.parseInt(settings.getString("batteryTimeout", "5"));
    }

    ScreenProtectionModes getScreenProtection() {
        if (settings.contains("restlessMode") && !settings.getBoolean("restlessMode", true)) {
            settings.edit().putString("screenProtection", "0").apply();
            settings.edit().remove("restlessMode").apply();
        }

        int mode = Integer.parseInt(settings.getString("screenProtection", "1"));
        switch (mode) {
            case 0:
                return ScreenProtectionModes.NONE;
            case 2:
                return ScreenProtectionModes.FADE;
            case 1:
            default:
                return ScreenProtectionModes.MOVE;
        }
    }

    boolean getBackgroundImageZoomIn() {
        boolean on = settings.getBoolean("backgroundImageZoomIn", false);
        if (slideshowStyle == SLIDESHOW_STYLE_ANIMATED) {
            on = true;
            setBackgroundZoomIn(true);
            setSlideShowStyle(SLIDESHOW_STYLE_CENTER);
        }
        return on;
    }

    boolean getBackgroundImageFadeIn() {
        return settings.getBoolean("backgroundImageFadeIn", false);
    }

    boolean getBackgroundImageMoveIn() {
        return settings.getBoolean("backgroundImageMoveIn", false);
    }

    public void setSlideShowStyle(int status) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(mContext);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putInt("slideshowStyle", status);
        editor.apply();
    }

    public void setBackgroundZoomIn(boolean status) {
        SharedPreferences preferences = PreferenceManager.getDefaultSharedPreferences(mContext);
        SharedPreferences.Editor editor = preferences.edit();
        editor.putBoolean("zoominBackgroundImage", status);
        editor.apply();
    }

    private void setPowerSourceOptions() {
        if (mContext == null) return;
        SharedPreferences.Editor edit = settings.edit();
        HashSet<String> defaultOptions = new HashSet<>(Arrays.asList(
                mContext.getResources().getStringArray(R.array.optionsPowerSource)
        ));

        if (preferencesContain(
                "handle_power_ac",
                "handle_power_usb",
                "handle_power_wireless",
                "handle_power_desk",
                "handle_power_car"
        )) {
            boolean handle;
            handle = settings.getBoolean("handle_power_ac", false);
            if (handle) defaultOptions.add("0");
            else defaultOptions.remove("0");
            handle = settings.getBoolean("handle_power_usb", false);
            if (handle) defaultOptions.add("1");
            else defaultOptions.remove("1");
            handle = settings.getBoolean("handle_power_wireless", false);
            if (handle) defaultOptions.add("2");
            else defaultOptions.remove("2");
            handle = settings.getBoolean("handle_power_desk", false);
            if (handle) defaultOptions.add("3");
            else defaultOptions.remove("3");
            handle = settings.getBoolean("handle_power_car", false);
            if (handle) defaultOptions.add("4");
            else defaultOptions.remove("4");
            edit.putStringSet("optionsPowerSource", defaultOptions);
            edit.remove("handle_power_ac");
            edit.remove("handle_power_usb");
            edit.remove("handle_power_wireless");
            edit.remove("handle_power_desk");
            edit.remove("handle_power_car");
            edit.apply();
        }

        Set<String> optionsPowerSource = settings.getStringSet("optionsPowerSource", defaultOptions);
        handle_power_ac = optionsPowerSource.contains("0");
        handle_power_usb = optionsPowerSource.contains("1");
        handle_power_wireless = optionsPowerSource.contains("2");
        handle_power_desk = optionsPowerSource.contains("3");
        handle_power_car = optionsPowerSource.contains("4");
    }

    private boolean preferencesContain(String... keys) {
        for (String key : keys) {
            if (settings.contains(key)) {
                return true;
            }
        }
        return false;
    }

    public void setTextureId(int textureId, int clockLayoutId) {
        SharedPreferences.Editor prefEditor = settings.edit();
        String key = getKeyForClockLayout("textureId", clockLayoutId);
        prefEditor.putInt(key, textureId);
        prefEditor.apply();
    }

    public int getTextureId(int clockLayoutId) {
        String key = getKeyForClockLayout("textureId", clockLayoutId);
        return settings.getInt(key, 0);
    }

    public static final int TEXTURE_NONE = 0;
    public static final int TEXTURE_GOLD = 1;
    public static final int TEXTURE_COPPER = 2;
    public static final int TEXTURE_RUST = 3;
    public static final int TEXTURE_RAINBOW = 4;
    public static final int TEXTURE_PRIDE = 5;
    public static final int TEXTURE_PROGRESS_PRIDE = 6;

    public static final int TEXTURE_RES_ID_NONE = -1;
    public static final int TEXTURE_RES_ID_RAINBOW = -2;
    public static final int TEXTURE_RES_ID_PRIDE = -3;
    public static final int TEXTURE_RES_ID_PROGRESS_PRIDE = -4;

    public static final int[] RAINBOW_COLORS = new int[] {
        Color.rgb(255, 70, 70),   // Red
        Color.rgb(255, 150, 0),  // Orange
        Color.rgb(255, 230, 0),  // Yellow
        Color.rgb(60, 230, 120), // Green
        Color.rgb(0, 210, 255),  // Cyan
        Color.rgb(80, 150, 255), // Bright Blue
        Color.rgb(170, 90, 255), // Indigo / Purple
        Color.rgb(230, 120, 255) // Violet
    };

    public static final int[] PRIDE_RAINBOW_COLORS = {
            0xFFE52E2E, // red
            0xFFF08A28, // orange
            0xFFF0DF18, // yellow
            0xFF29934F, // green
            0xFF356FD9, // blue
            0xFF85409D  // violet
    };

    public static final int[] PROGRESS_PRIDE_COLORS = {
            0xFFFFFFFF, // white
            0xFFF09DBD, // pink
            0xFF72C8DD, // light blue
            0xFF704B32, // brown
            0xFF000000  // black
    };

    public int getTextureResId(int clockLayoutId) {
        int textureId = getTextureId(clockLayoutId);
        switch (textureId) {
            case TEXTURE_GOLD:
                return R.drawable.gold;
            case TEXTURE_COPPER:
                return R.drawable.copper;
            case TEXTURE_RUST:
                return R.drawable.rust;
            case TEXTURE_RAINBOW:
                return TEXTURE_RES_ID_RAINBOW;
            case TEXTURE_PRIDE:
                return TEXTURE_RES_ID_PRIDE;
            case TEXTURE_PROGRESS_PRIDE:
                return TEXTURE_RES_ID_PROGRESS_PRIDE;
            case TEXTURE_NONE:
            default:
                return TEXTURE_RES_ID_NONE;
        }
    }

    public void setGlowRadius(int radius, int clockLayoutId) {
        SharedPreferences.Editor prefEditor = settings.edit();
        String key = getKeyForClockLayout("glowRadius", clockLayoutId);
        prefEditor.putInt(key, radius);
        prefEditor.apply();
    }

    public int getGlowRadius(int clockLayoutId) {
        String key = getKeyForClockLayout("glowRadius", clockLayoutId);
        return settings.getInt(key, 0);
    }

    public void setWeatherIconSizeFactor(int radius, int clockLayoutId) {
        String key = getKeyForClockLayout("weatherIconSizeFactor", clockLayoutId);
        settings.edit().putInt(key, radius).apply();
    }

    public int getWeatherIconSizeFactor(int clockLayoutId) {
        String key = getKeyForClockLayout("weatherIconSizeFactor", clockLayoutId);
        return settings.getInt(key, 4);
    }

    public void setShowDivider(boolean showDivider, int clockLayoutId) {
        SharedPreferences.Editor prefEditor = settings.edit();
        String key = getKeyForClockLayout("showDivider", clockLayoutId);
        prefEditor.putBoolean(key, showDivider);
        prefEditor.apply();
    }

    public boolean getShowDivider(int clockLayoutId) {
        String key = getKeyForClockLayout("showDivider", clockLayoutId);
        return settings.getBoolean(key, false);
    }

    public void setSecondsMode(int mode, int clockLayoutId) {
        SharedPreferences.Editor prefEditor = settings.edit();
        String key = getKeyForClockLayout("secondsMode", clockLayoutId);
        prefEditor.putInt(key, mode);
        String legacyKey = getKeyForClockLayout("showSeconds", clockLayoutId);
        prefEditor.putBoolean(legacyKey, mode > 0);
        prefEditor.apply();
    }

    public int getSecondsMode(int clockLayoutId) {
        String key = getKeyForClockLayout("secondsMode", clockLayoutId);
        if (settings.contains(key)) {
            return settings.getInt(key, 0);
        }
        String legacyKey = getKeyForClockLayout("showSeconds", clockLayoutId);
        if (settings.contains(legacyKey)) {
            return settings.getBoolean(legacyKey, false) ? 1 : 0;
        }
        return 0;
    }

    public void setShowSeconds(boolean showSeconds, int clockLayoutId) {
        setSecondsMode(showSeconds ? 1 : 0, clockLayoutId);
    }

    public boolean getShowSeconds(int clockLayoutId) {
        return getSecondsMode(clockLayoutId) > 0;
    }

    public int getColorHours(int clockLayoutId) {
        String key = getKeyForClockLayout("colorHours", clockLayoutId);
        return settings.getInt(key, -1);
    }

    public int getColorMinutes(int clockLayoutId) {
        String key = getKeyForClockLayout("colorMinutes", clockLayoutId);
        return settings.getInt(key, -1);
    }

    public int getColorSeconds(int clockLayoutId) {
        String key = getKeyForClockLayout("colorSeconds", clockLayoutId);
        return settings.getInt(key, -1);
    }

    public void setColorHours(int color, int clockLayoutId) {
        SharedPreferences.Editor prefEditor = settings.edit();
        String key = getKeyForClockLayout("colorHours", clockLayoutId);
        prefEditor.putInt(key, color);
        prefEditor.apply();
    }
    public void setColorMinutes(int color, int clockLayoutId) {
        SharedPreferences.Editor prefEditor = settings.edit();
        String key = getKeyForClockLayout("colorMinutes", clockLayoutId);
        prefEditor.putInt(key, color);
        prefEditor.apply();
    }
    public void setColorSeconds(int color, int clockLayoutId) {
        SharedPreferences.Editor prefEditor = settings.edit();
        String key = getKeyForClockLayout("colorSeconds", clockLayoutId);
        prefEditor.putInt(key, color);
        prefEditor.apply();
    }
    public void setShowCalendarEvents(boolean showCalendarEvents, int clockLayoutId) {
        SharedPreferences.Editor prefEditor = settings.edit();
        String key = getKeyForClockLayout("showCalendarEvents", clockLayoutId);
        prefEditor.putBoolean(key, showCalendarEvents);
        prefEditor.apply();
    }
    public boolean getShowCalendarEvents(int clockLayoutId) {
        String key = getKeyForClockLayout("showCalendarEvents", clockLayoutId);
        return settings.getBoolean(key, false);
    }

    public int getClockLayoutID(boolean preview) {
        return getValidatedClockLayoutID(clockLayout, preview);
    }

    public int getValidatedClockLayoutID(int clockLayoutId, boolean preview) {
        boolean purchasedWeatherData = purchaseManager.isPurchased(PurchaseManager.ITEM_WEATHER_DATA);
        if (preview) {
            return clockLayoutId;
        } else if (clockLayoutId == ClockLayout.LAYOUT_ID_CALENDAR && !purchasedWeatherData) {
            return ClockLayout.LAYOUT_ID_DIGITAL;
        } else if (clockLayoutId >= 2 && !purchasedWeatherData) {
            return ClockLayout.LAYOUT_ID_DIGITAL;
        }

        return clockLayoutId;
    }

    public int getBackgroundMode() {
        boolean purchasedWeatherData = purchaseManager.isPurchased(PurchaseManager.ITEM_WEATHER_DATA);
        if (Utility.isLowRamDevice(mContext)) {
            return BACKGROUND_BLACK;
        } else if (background_mode != BACKGROUND_SLIDESHOW || purchasedWeatherData) {
            return background_mode;
        }

        return BACKGROUND_BLACK;
    }

    public boolean isRssEnabled() {
        boolean purchased = purchaseManager.isPurchased(PurchaseManager.ITEM_ACTIONS);
        return purchased && rssEnabled;
    }

    public String getTimeFormat() {
        return timeFormat;
    }

    public String getTimeFormat(int layoutId) {
        String timeFormat = getTimeFormat();
        if (getShowSeconds(layoutId)) {
            return timeFormat.replace(":mm", ":mm:ss");
        }
        return timeFormat;
    }

    private String getDefaultTimeFormat() {
        boolean is24hr = DateFormat.is24HourFormat(mContext);
        return is24hr ? "HH:mm" : "h:mm";

    }

    public String getFullTimeFormat() {
        String timeFormat = getTimeFormat();
        if (!is24HourFormat()) {
            timeFormat += " a";
        }
        return timeFormat;
    }

    public boolean is24HourFormat() {
        return timeFormat.startsWith("H");
    }

    public void disableSettingsNeedingBackgroundService() {
        SharedPreferences.Editor prefEditor = settings.edit();
        prefEditor.putBoolean("handle_power", false);
        prefEditor.putBoolean("standbyEnabledWhileDisconnected", false);
        prefEditor.apply();
    }

    public boolean shallUseDeviceLock() {
        if (!purchaseManager.isPurchased(PurchaseManager.ITEM_ACTIONS)) {
            return false;
        }
        return useDeviceLock;
    }

    public boolean shallActivateDoNotDisturb() {
        if (!purchaseManager.isPurchased(PurchaseManager.ITEM_ACTIONS)) {
            return false;
        }
        if (!activateDoNotDisturb) {
            return false;
        }
        Calendar now = Calendar.getInstance();
        if (dndWeekdays != null && !dndWeekdays.isEmpty() && !dndWeekdays.contains(now.get(Calendar.DAY_OF_WEEK))) {
            return false;
        }
        if (dndTimeRangeStartInMinutes >= 0 && dndTimeRangeEndInMinutes >= 0) {
            Calendar start = new SimpleTime(dndTimeRangeStartInMinutes).getCalendar();
            Calendar end = new SimpleTime(dndTimeRangeEndInMinutes).getCalendar();
            if (end.before(start)) {
                if (!now.after(start) && !now.before(end)) {
                    return false;
                }
            } else if (!start.equals(end)) {
                if (!now.after(start) || !now.before(end)) {
                    return false;
                }
            }
        }
        return true;
    }

    public boolean isSpeakTimeEnabled() {
        if (!purchaseManager.isPurchased(PurchaseManager.ITEM_ACTIONS)) {
            return false;
        }
        return speakTime;
    }

    public boolean isStandbyEnabledWhileDisconnected() {
        if (!purchaseManager.isPurchased(PurchaseManager.ITEM_ACTIONS)) {
            return false;
        }
        return standbyEnabledWhileDisconnected;
    }

    public boolean isScheduledAutoStartEnabled() {
        if (!purchaseManager.isPurchased(PurchaseManager.ITEM_ACTIONS)) {
            return false;
        }
        return scheduledAutoStartEnabled;
    }

    public static String getDefaultRssUrl() {
        if (Utility.isGermany(Locale.getDefault())) {
            return "https://www.tagesschau.de/xml/rss2/";
        }
        return "";
    }

    private String getDefaultDateFormat() {
        // Return the date format as used in versions previous to the version code 72
        return getBestDateTimePattern(Locale.getDefault(), "EEEEddLLLL");
    }

    public Typeface loadTypeface() {
        final String ASSET_PATH = "file:///android_asset/";
        if (settings.contains("typeface")) {

            int typeface = Integer.parseInt(settings.getString("typeface", "8"));
            String path = mapIntToTypefacePath(typeface);
            if (path != null) {
                String name = path.substring(6);
                setFontUri(ASSET_PATH + path, name, clockLayout);
                SharedPreferences.Editor prefEditor = settings.edit();
                prefEditor.remove("typeface");
                prefEditor.apply();
                return FontCache.get(mContext, path);
            }
        }
        String path = getFontUri(clockLayout);
        return FontCache.get(mContext, path);
    }

    public Typeface loadTypeface(int clockLayoutId) {
        String path = getFontUri(clockLayoutId);
        return FontCache.get(mContext, path);
    }

    private String mapIntToTypefacePath(int typeface) {
        switch (typeface) {
            case 1:
            case 3:
            case 5:
                return "fonts/roboto_regular.ttf";
            case 2:
                return "fonts/roboto_light.ttf";
            case 4:
                return "fonts/roboto_thin.ttf";
            case 6:
                return "fonts/7_segment_digital.ttf";
            case 7:
                return "fonts/dancingscript_regular.ttf";
            case 8:
                return "fonts/dseg14classic.ttf";
            default:
                return null;
        }
    }

    public void setUILocked(boolean on) {
        isUIlocked = on;
        SharedPreferences.Editor prefEditor = settings.edit();
        prefEditor.putBoolean("isUIlocked", on);
        prefEditor.apply();
    }

    public void setFontUri(String uriString, String name, int clockLayoutId) {
        SharedPreferences.Editor prefEditor = settings.edit();
        String keyFontUri = getKeyForClockLayout("fontUri", clockLayoutId);
        String keyFontName = getKeyForClockLayout("fontName", clockLayoutId);
        if (uriString != null) {
            prefEditor.putString(keyFontUri, uriString);
            prefEditor.putString(keyFontName, name);
        } else {
            prefEditor.remove(keyFontUri);
            prefEditor.remove(keyFontName);
        }
        prefEditor.apply();
    }

    public String getFontUri(int clockLayoutId) {
        String key = getKeyForClockLayout("fontUri", clockLayoutId);
        String def = "fonts/dseg14classic.ttf";
        if ("fontUri:6".equals(key)) {
            def = "fonts/roboto_thin.ttf";
        }
        String fontUri = settings.getString(key, def);
        if ("file:///android_asset/fonts/7segment.ttf".equals(fontUri)) {
            return "fonts/7_segment_digital.ttf";
        }
        return fontUri;
    }

    public String getFontName(int clockLayoutId) {
        String key = getKeyForClockLayout("fontName", clockLayoutId);
        String def = mContext != null ? mContext.getString(R.string.typeface_14_segment) : "";
        if ("fontUri:6".equals(key)) {
            def = mContext != null ? mContext.getString(R.string.typeface_roboto_thin) : "";
        }
        return settings.getString(key, def);
    }

    private String getKeyForClockLayout(String key, int clockLayoutId) {
        if (clockLayoutId == ClockLayout.LAYOUT_ID_DIGITAL ) {
            return key;
        }
        return String.format(Locale.getDefault(),"%s:%d", key, clockLayoutId);
    }

    public float getBrightnessOffset() {
        if (settings.contains("brightness_offset")) {
            return settings.getInt("brightness_offset", 80) / 100.f;
        }
        return settings.getFloat("dimOffset", 0.8f);
    }

    public float getNightModeBrightness() {
        return nightModeBrightness;
    }

    public void setBrightnessOffset(float value) {
        SharedPreferences.Editor prefEditor = settings.edit();
        prefEditor.putInt("brightness_offset", (int) (value * 100));
        // TODO This decreases the night mode brightness ... do we want to keep it ?
        if (!autoBrightness && value < nightModeBrightness) {
            nightModeBrightness = value;
            prefEditor.putFloat("nightModeBrightness", value);
        }
        prefEditor.apply();
    }

    public void setNightModeBrightness(float value) {
        nightModeBrightness = value;
        SharedPreferences.Editor prefEditor = settings.edit();
        prefEditor.putFloat("nightModeBrightness", value);
        if (!autoBrightness && value > getBrightnessOffset()) {
            prefEditor.putInt("brightness_offset", (int) (value * 100));
        }
        prefEditor.apply();
    }

    public void setMinIlluminance(float value) {
        minIlluminance = value;
        SharedPreferences.Editor prefEditor = settings.edit();
        prefEditor.putFloat("minIlluminance", value);
        prefEditor.apply();
    }

    private void initNextAlarmTime() {
        long nextAlarmTime = settings.getLong("nextAlarmTime", 0L);
        nextAlarmTimeMinutes = 0;
        if (nextAlarmTime > 0L) {
            nextAlarmTimeMinutes = new SimpleTime(nextAlarmTime).toMinutes();
        } else {
            nextAlarmTimeMinutes = settings.getInt("nextAlarmTimeMinutes", 0);
        }
    }

    public Calendar getAlarmTime() {
        return new SimpleTime(nextAlarmTimeMinutes).getCalendar();
    }

    public void setLastReviewRequestTime(long reviewRequestTime) {
        lastReviewRequestTime = reviewRequestTime;
        SharedPreferences.Editor prefEditor = settings.edit();
        prefEditor.putLong("lastReviewRequestTime", lastReviewRequestTime);
        prefEditor.apply();
    }

    public boolean shallShowUnlockHint() {
        if (unlockCount < 3) {
            return true;
        }
        long threeMonthsMillis = 90L * 24 * 60 * 60 * 1000;
        return System.currentTimeMillis() - lastUnlockHintShownTime > threeMonthsMillis;
    }

    public void incrementUnlockCount() {
        unlockCount++;
        settings.edit().putInt("unlockCount", unlockCount).apply();
    }

    public void updateLastUnlockHintShownTime() {
        lastUnlockHintShownTime = System.currentTimeMillis();
        settings.edit().putLong("lastUnlockHintShownTime", lastUnlockHintShownTime).apply();
    }

    public static Long getLastReviewRequestTime(Context context) {
        SharedPreferences settings = context.getSharedPreferences(PREFS_KEY, 0);
        return settings.getLong("lastReviewRequestTime", -1L);
    }

    public static void saveLastReviewRequestTime(Context context, long reviewRequestTime) {
        SharedPreferences settings = context.getSharedPreferences(PREFS_KEY, 0);
        SharedPreferences.Editor editor = settings.edit();
        editor.putLong("lastReviewRequestTime", reviewRequestTime);
        editor.apply();
    }

    public void setSleepTimeInMinutesDefaultValue(int sleepTimeInMinutes) {
        sleepTimeInMinutesDefaultValue = sleepTimeInMinutes;
        SharedPreferences.Editor prefEditor = settings.edit();
        prefEditor.putString("sleepTimeInMinutesDefaultValue", String.valueOf(sleepTimeInMinutes));
        prefEditor.apply();
    }

    public void setSleepTimeInMillis(long sleepTimeInMillis) {
        this.sleepTimeInMillis = sleepTimeInMillis;
        SharedPreferences.Editor prefEditor = settings.edit();
        prefEditor.putLong("sleepTimeInMillis", sleepTimeInMillis);
        prefEditor.apply();
        AppEventBus.publish(new OnSleepTimeChanged(sleepTimeInMillis));
    }

    public boolean isWithinAlwaysOnTime(int batteryLevel) {
        final String TAG = "Settings";
        boolean isBatteryOk = (batteryLevel < 0) || (alwaysOnBatteryLevel <= batteryLevel); // Use -1 for unknown

        Log.d(TAG, "isWithinAlwaysOnTime check started:");
        Log.d(TAG, "- standbyEnabled: " + isStandbyEnabledWhileDisconnected());
        Log.d(TAG, "- batteryOk: " + isBatteryOk + " (level: " + batteryLevel + ", required: " + alwaysOnBatteryLevel + ")");

        if (isStandbyEnabledWhileDisconnected() && isBatteryOk) {

            if (Utility.isConfiguredAsDaydream(mContext)) {
                Log.d(TAG, "- failed: device is configured as daydream");
                return false;
            }

            if (Build.VERSION.SDK_INT >= 29 && Utility.isLowRamDevice(mContext)) {
                Log.d(TAG, "- failed: low ram device and API >= 29");
                return false;
            }

            Calendar now = Calendar.getInstance();
            int dayOfWeek = now.get(Calendar.DAY_OF_WEEK);
            if (!alwaysOnWeekdays.contains(dayOfWeek)) {
                Log.d(TAG, "- failed: current day (" + dayOfWeek + ") not in scheduled weekdays");
                return false;
            }

            Calendar start = new SimpleTime(alwaysOnTimeRangeStartInMinutes).getCalendar();
            Calendar end = new SimpleTime(alwaysOnTimeRangeEndInMinutes).getCalendar();
            boolean isWithinTimeRange = true;

            if (end.before(start)) {
                isWithinTimeRange = (now.after(start) || now.before(end));
            } else if (!start.equals(end)) {
                isWithinTimeRange = (now.after(start) && now.before(end));
            }

            Log.d(TAG, "- time range check: " + isWithinTimeRange + " (now: " + now.getTime() + ")");
            return isWithinTimeRange;
        }

        Log.d(TAG, "- failed: standby disabled or battery too low");
        return false;
    }

    public boolean isWithinScheduledAutoStartTimeRange(boolean isCharging) {
        if (isScheduledAutoStartEnabled()) {

            if (Utility.isConfiguredAsDaydream(mContext)) return false;
            if (Build.VERSION.SDK_INT >= 29 && Utility.isLowRamDevice(mContext)) return false;

            if (scheduledAutoStartChargerRequired && !isCharging) {
                return false;
            }

            Calendar now = Calendar.getInstance();
            if (!scheduledAutostartWeekdays.contains(now.get(Calendar.DAY_OF_WEEK))) {
                return false;
            }

            Calendar start = new SimpleTime(scheduledAutoStartTimeRangeStartInMinutes).getCalendar();
            Calendar end = new SimpleTime(scheduledAutoStartTimeRangeEndInMinutes).getCalendar();
            boolean isWithinTime = true;
            if (end.before(start)) {
                isWithinTime = (now.after(start) || now.before(end));
            } else if (!start.equals(end)) {
                isWithinTime = (now.after(start) && now.before(end));
            }
            return isWithinTime;
        }

        return false;
    }

    public void setPositionClock(float x, float y, int orientation) {

        SharedPreferences.Editor editor = settings.edit();
        switch (orientation) {
            case Configuration.ORIENTATION_LANDSCAPE:
                editor.putInt("xPositionLandscape", (int) x);
                editor.putInt("yPositionLandscape", (int) y);
                break;
            case Configuration.ORIENTATION_PORTRAIT:
                editor.putInt("xPositionPortrait", (int) x);
                editor.putInt("yPositionPortrait", (int) y);
                break;
            default:
                editor.putInt("xPosition", (int) x);
                editor.putInt("yPosition", (int) y);
                break;
        }
        editor.apply();
    }

    public Point getClockPosition(int orientation) {
        switch (orientation) {
            case Configuration.ORIENTATION_LANDSCAPE:
                if (settings.contains("xPositionLandscape")) {
                    int x = settings.getInt("xPositionLandscape", 0);
                    int y = settings.getInt("yPositionLandscape", 0);
                    return new Point(x, y);
                } else {
                    return null;
                }
            case Configuration.ORIENTATION_PORTRAIT:
                if (settings.contains("xPositionPortrait")) {
                    int x = settings.getInt("xPositionPortrait", 0);
                    int y = settings.getInt("yPositionPortrait", 0);
                    return new Point(x, y);
                } else {
                    return null;
                }
            default:
                if (settings.contains("xPosition")) {
                    int x = settings.getInt("xPosition", 0);
                    int y = settings.getInt("yPosition", 0);
                    return new Point(x, y);
                } else {
                    return null;
                }
        }
    }

    public void setScaleClock(float factor, int orientation) {
        SharedPreferences.Editor prefEditor = settings.edit();
        switch (orientation) {
            case Configuration.ORIENTATION_LANDSCAPE:
                scaleClockLandscape = factor;
                prefEditor.putFloat("scaleClockLandscape", factor);
                break;
            case Configuration.ORIENTATION_PORTRAIT:
                scaleClockPortrait = factor;
                prefEditor.putFloat("scaleClockPortrait", factor);
                break;
            default:
                scaleClock = factor;
                prefEditor.putFloat("scaleClock", factor);
                break;
        }
        prefEditor.apply();
    }

    public float getScaleClock(int orientation) {
        switch (orientation) {
            case Configuration.ORIENTATION_LANDSCAPE:
                return scaleClockLandscape;
            case Configuration.ORIENTATION_PORTRAIT:
                return scaleClockPortrait;
            default:
                return scaleClock;
        }
    }

    public void clear() {
        SharedPreferences.Editor prefEditor = settings.edit();
        prefEditor.clear();
        prefEditor.putLong("lastReviewRequestTime", lastReviewRequestTime);
        prefEditor.apply();
    }

    public boolean shallShowWeather() {
        if (!purchaseManager.isPurchased(PurchaseManager.ITEM_WEATHER_DATA)) {
            return false;
        }
        return showWeather;
    }

    public Location getLocation() {
        Location l = new Location(location_provider);
        l.setLongitude(location_lon);
        l.setLatitude(location_lat);
        l.setTime(location_time);
        return l;
    }

    private double getDouble(final String key, final double defaultValue){
        if ( !settings.contains(key))
            return defaultValue;

        try {
            return Double.longBitsToDouble(settings.getLong(key, 0));
        }catch (Exception ex){
            return settings.getFloat(key, 0.f);
        }
    }

    public void setLocation(Location location) {
        if (location == null) return;
        location_lon = location.getLongitude();
        location_lat = location.getLatitude();
        location_time = location.getTime();
        location_provider = location.getProvider();
        SharedPreferences.Editor prefEditor = settings.edit();
        prefEditor.putLong("location_lon", Double.doubleToRawLongBits(location.getLongitude()));
        prefEditor.putLong("location_lat", Double.doubleToRawLongBits(location.getLatitude()));
        prefEditor.putLong("location_time", location.getTime());
        prefEditor.putString("location_provider", location.getProvider());
        prefEditor.apply();
    }

    public City getCityForWeather() {
        String json = settings.getString("weatherCityID_json", "");
        if (json.isEmpty()) return null;
        return City.fromJson(json);
    }

    void initWeatherAutoLocationEnabled() {
        if (!settings.contains("weatherAutoLocationEnabled") && showWeather) {
            City city = getCityForWeather();
            boolean on = (city == null);
            setWeatherAutoLocationEnabled(on);
        }
    }

    public boolean getWeatherAutoLocationEnabled() {
        return settings.getBoolean("weatherAutoLocationEnabled", false);
    }

    void setWeatherAutoLocationEnabled(boolean on) {
        SharedPreferences.Editor edit = settings.edit();
        edit.putBoolean("weatherAutoLocationEnabled", on);
        edit.apply();
    }

    void setWeatherLocation(City city) {
        SharedPreferences.Editor prefEditor = settings.edit();
        if (city != null) {
            prefEditor.putString("weatherCityID_name", city.name);
            prefEditor.putString("weatherCityID_json", city.toJson());
        } else {
            prefEditor.putString("weatherCityID_name", "");
            prefEditor.putString("weatherCityID_json", "");
        }
        prefEditor.apply();
    }

    public WeatherEntry getWeatherEntry() {
        String json = settings.getString("weather_json", null);
        WeatherEntry entry = WeatherEntry.fromJson(json);
        if (entry != null && entry.isValid()) {
            return entry;
        }
        return new WeatherEntry();
    }

    public void setWeatherEntry(WeatherEntry entry) {
        this.weatherEntry = entry;
        SharedPreferences.Editor prefEditor = settings.edit();
        prefEditor.putString("weather_json", entry.toJson());
        prefEditor.apply();
    }

    public boolean hasPermission(String permission) {
        return (
            ContextCompat.checkSelfPermission(mContext, permission) == PackageManager.PERMISSION_GRANTED
        );
    }

    public boolean hasPermissionReadImages() {
        return true;
    }

    public RadioStation getFavoriteRadioStation(int radioStationIndex) {
        FavoriteRadioStations stations = getFavoriteRadioStations();

        RadioStation station = null;
        if (stations != null) {
            station = stations.get(radioStationIndex);
        }
        return station;
    }

    public FavoriteRadioStations getFavoriteRadioStations() {
        return getFavoriteRadioStations(settings);
    }

    private void setFavoriteRadioStations(FavoriteRadioStations stations) {
        try {
            String json = stations.toJson();
            SharedPreferences.Editor prefEditor = settings.edit();
            prefEditor.putString(FAVORITE_RADIO_STATIONS_KEY, json);
            prefEditor.apply();
        } catch (JSONException e) {
            Log.e(TAG, "error converting FavoriteRadioStations to json", e);
        }
    }

    public void persistFavoriteRadioStation(RadioStation station, int stationIndex) {
        FavoriteRadioStations stations = getFavoriteRadioStations(settings);
        stations.set(stationIndex, station);
        setFavoriteRadioStations(stations);
    }

    public void deleteFavoriteRadioStation(int stationIndex) {
        persistFavoriteRadioStation(null, stationIndex);
    }

    public static BatteryValue loadBatteryReference(Context context) {
        SharedPreferences settings = getDefaultSharedPreferences(context);
        String json = settings.getString("batteryReference", "");
        return BatteryValue.fromJson(json);
    }

    private static final String NIGHT_MODE_STATE_PREF_KEY = "night_mode_state";
    private static final String NIGHT_MODE_TIME_PREF_KEY = "night_mode_time";

    public void saveNightModeState(int mode) {
        Log.i(TAG, "saveNightModeState: " + mode);
        SharedPreferences.Editor editor = settings.edit();
        editor.putInt(NIGHT_MODE_STATE_PREF_KEY, mode);
        editor.putLong(NIGHT_MODE_TIME_PREF_KEY, System.currentTimeMillis());
        editor.apply();
    }

    public boolean isNightModeActive() {
        int savedMode = settings.getInt(NIGHT_MODE_STATE_PREF_KEY, NightDreamActivity.MODE_DAY); // Default to DAY mode
        long activationTime = settings.getLong(NIGHT_MODE_TIME_PREF_KEY, 0);

        long now = System.currentTimeMillis();

        return (
                savedMode == NightDreamActivity.MODE_NIGHT
                        && activationTime > now - 60 * 60 * 1000 // 60 minutes
        );
    }

    public static void saveBatteryReference(Context context, BatteryValue bv) {
        if (bv == null) {
            return;
        }
        SharedPreferences settings = getDefaultSharedPreferences(context);
        SharedPreferences.Editor prefEditor = settings.edit();
        prefEditor.putString("batteryReference", bv.toJson());
        prefEditor.apply();
    }

    public enum WeatherProvider {OPEN_WEATHER_MAP, DARK_SKY, BRIGHT_SKY, MET_NO, OPEN_METEO}

    public enum ScreenProtectionModes {NONE, MOVE, FADE}
}
