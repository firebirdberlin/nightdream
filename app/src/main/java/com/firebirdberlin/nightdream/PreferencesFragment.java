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

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.ext.SdkExtensions;
import android.provider.MediaStore;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.firebirdberlin.nightdream.BillingHelperActivity;
import com.firebirdberlin.nightdream.models.CopyImagesDataHolder;
import com.firebirdberlin.nightdream.models.ParticleEffect;
import com.firebirdberlin.nightdream.models.ThemePreset;
import com.firebirdberlin.nightdream.repositories.ThemePresetManager;
import com.firebirdberlin.nightdream.receivers.PowerConnectionReceiver;
import com.firebirdberlin.nightdream.receivers.WakeUpReceiver;
import com.firebirdberlin.nightdream.services.ImageCopyService;
import com.firebirdberlin.nightdream.services.ScreenWatcherService;
import com.firebirdberlin.nightdream.ui.ClockLayout;
import com.firebirdberlin.nightdream.ui.ClockLayoutPreviewPreference;
import com.firebirdberlin.nightdream.ui.ThemePreviewPreference;
import com.firebirdberlin.nightdream.util.DevicePolicyWrapper;
import com.firebirdberlin.nightdream.viewmodels.RSSViewModel;
import com.firebirdberlin.nightdream.widget.ClockWidgetProvider;
import com.google.android.material.snackbar.Snackbar;
import com.rarepebble.colorpicker.ColorPreference;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Vector;

import de.firebirdberlin.preference.InlineSeekBarPreference;

public class PreferencesFragment extends PreferenceFragmentCompat {
    private Intent intentImageCopyService;

    private ImageCopyService copyService = null;
    private boolean bound = false;

    private final ServiceConnection copyServiceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            Log.d(TAG, "onServiceConnected");
            ImageCopyService.LocalBinder b = (ImageCopyService.LocalBinder) binder;
            copyService = b.getService();
            bound = true;
            updateChooseDirectoryEnabledState();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            Log.d(TAG, "onServiceDisconnected");
            copyService = null;
            bound = false;
            updateChooseDirectoryEnabledState();
        }
    };

    public static final String TAG = "PreferencesFragment";
    public static final String PREFS_KEY = "NightDream preferences";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Vector<AlertDialog> dialogs = new Vector<>();
    Snackbar snackbar;
    String rootKey;
    DaydreamSettingsObserver daydreamSettingsObserver = null;
    private Settings settings = null;
    private Context mContext = null;
    private DevicePolicyWrapper devicePolicyWrapper;
    Preference.OnPreferenceClickListener purchasePreferenceClickListener =
            preference -> {
                String key = preference.getKey();
                Log.i(TAG, "open billing dialog for " + key);
                PreferencesActivity activity = ((PreferencesActivity) mContext);
                if ("donation_play".equals(key)){
                    activity.showPurchaseDialog();
                } else {
                    activity.showSubscriptionDialog();
                }
                return true;
            };
    SharedPreferences.OnSharedPreferenceChangeListener prefChangedListener =
            new SharedPreferences.OnSharedPreferenceChangeListener() {
                @Override
                public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
                    if (sharedPreferences == null || key == null) return;
                    if (isAdded() && "clock".equals(rootKey)) {
                        View v = getView();
                        if (v != null) {
                            v.post(
                                    () -> {
                                        ClockLayoutPreviewPreference preview = findPreference("clockLayoutPreview");
                                        if (preview != null) {
                                            preview.invalidate();
                                        }
                                    }
                            );
                        }

                    }
                    settings = new Settings(mContext);

                    switch (key) {
                        case "brightness_offset":
                            int offsetInt = sharedPreferences.getInt("brightness_offset", 0);
                            settings.setBrightnessOffset(offsetInt / 100.f);
                            break;
                        case "autoBrightness":
                            InlineSeekBarPreference pref = findPreference("brightness_offset");
                            // reset the brightness level
                            settings.setBrightnessOffset(0.8f);
                            if (pref != null) {
                                pref.setProgress(80);
                            }
                            setupBrightnessControls(sharedPreferences);
                            break;
                        case "minBrightness":
                            int value = sharedPreferences.getInt("minBrightness", 1);
                            settings.setNightModeBrightness(value / 100.f);
                            break;
                        case "nightModeBrightnessInt":
                            int value1 = sharedPreferences.getInt("nightModeBrightnessInt", 0);
                            settings.setNightModeBrightness(value1 / 100.f);
                            break;
                        case "backgroundMode":
                            setupBackgroundImageControls(sharedPreferences);
                            break;
                        case "clockLayout":
                            Log.d(TAG, String.format("%s = %s", key, sharedPreferences.getString(key, "none")));
                            resetScaleFactor(sharedPreferences);
                            break;
                        case "nightModeActivationMode":
                            setupNightModePreferences(sharedPreferences);
                            break;
                        case "useDeviceLock":
                            setupDeviceAdministratorPermissions(sharedPreferences);
                            break;
                        case "handle_power":
                        case "standbyEnabledWhileDisconnected":
                        case "scheduledAutoStartEnabled":
                        case "autostartForNotifications":
                            setupStandByService(sharedPreferences);
                            break;
                        case "Night.muteRinger":
                            setupNotificationAccessPermission(sharedPreferences, "Night.muteRuteRinger");
                            break;
                        case "activateDoNotDisturb":
                            setupNotificationAccessPermission(sharedPreferences, "activateDoNotDisturb");
                            break;
                        case "enableRSS":
                            if (settings.isRssEnabled()) {
                                RSSViewModel.loadDataPeriodicFromWorker(mContext, (LifecycleOwner) mContext);
                            } else {
                                RSSViewModel.stopWorker();
                            }
                            break;
                        case "rssURL":
                        case "rssCharSetMode":
                            if (settings.isRssEnabled()) {
                                RSSViewModel.refreshDataFromWorker(mContext);
                            }
                            break;
                        case "rssIntervalMode":
                            RSSViewModel.setIntervalMode(settings.rssIntervalMode);
                            break;
                        case "rssTickerSpeed":
                            RSSViewModel.setTickerSpeed(settings.rssTickerSpeed);
                            break;
                        case "rssTextSizeMode":
                            RSSViewModel.setTextSize(settings.rssTextSize);
                            break;
                        case "showCalendarEvents:6":
                            if (settings.getShowCalendarEvents(ClockLayout.LAYOUT_ID_CALENDAR) && !settings.hasPermission(Manifest.permission.READ_CALENDAR)) {
                                readCalendarPermission.launch(Manifest.permission.READ_CALENDAR);
                            }
                            break;
                        case "activeThemePreset":
                            setupThemeControls();
                            break;
                    }

                    Log.i(TAG, "prefChangedListener called. Key: " + key);

                    // update all widgets via intent, so the are repainted with current settings
                    ClockWidgetProvider.updateAllWidgets(mContext);
                }
            };

    private final Runnable runnableNotificationAccessChanged = new Runnable() {
        @Override
        public void run() {
            handler.removeCallbacks(runnableNotificationAccessChanged);
            if (!"notifications".equals(rootKey) || !isAdded()) {
                return;
            }
            Log.i(TAG, "Runnable called");
            Preference preference = findPreference("showNotification");

            if (preference != null) {
                if (isNotificationAccessDenied()) {
                    preference.setSummary(getString(R.string.showNotificationsAccessNotGranted));
                    preference.setEnabled(false);
                } else {
                    preference.setSummary(getString(R.string.showNotificationsAccessGranted));
                    preference.setEnabled(true);
                }
                handler.postDelayed(runnableNotificationAccessChanged, 2000);
            }
        }
    };

    private final ActivityResultLauncher<String> readCalendarPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), result -> {
                if (result) {
                    Log.d(TAG, "readCalendarPermission: PERMISSION GRANTED");
                } else {
                    Log.d(TAG, "readCalendarPermission: PERMISSION DENIED");
                    Toast.makeText(getActivity(), "Permission denied !", Toast.LENGTH_LONG).show();
                }
            });

    private final ActivityResultLauncher<String> readExternalStoragePermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), result -> {
                if (result) {
                    Log.d(TAG, "readExternalStoragePermission: PERMISSION GRANTED");
                } else {
                    Log.d(TAG, "readExternalStoragePermission: PERMISSION DENIED");
                    Toast.makeText(getActivity(), "Permission denied !", Toast.LENGTH_LONG).show();
                }
            });

    private final ActivityResultLauncher<String> importClockConfigLauncher = registerForActivityResult(
            new ActivityResultContracts.GetContent(),
            uri -> {
                if (uri != null) {
                    ClockLayoutPreviewPreference preview = findPreference("clockLayoutPreview");
                    if (preview != null) {
                        preview.importConfigFromUri(uri);
                    }
                }
            }
    );

    ActivityResultLauncher<PickVisualMediaRequest> pickMedia =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                // Callback is invoked after the user selects a media item or closes the
                // photo picker.
                if (uri != null) {
                    Log.d("PhotoPicker", "Selected URI: " + uri);
                    File directory = new File(mContext.getFilesDir() + "/backgroundImages");
                    Utility.prepareDirectory(directory);
                    String activeThemeId = ThemePresetManager.getActivePresetId(mContext);
                    String prefix = ThemePreset.PRESET_NONE.equals(activeThemeId) ? "" : "theme_" + activeThemeId + "_";
                    Utility.copyToDirectory(mContext, uri, directory, prefix + "image_0.jpg");
                } else {
                    Log.d("PhotoPicker", "No media selected");
                }
            });

    // Registers a photo picker activity launcher
    // We use OpenMultipleDocuments instead of PickMultipleVisualMedia to allow "select all" and access to the exif location
    private final ActivityResultLauncher<String[]> pickBackgroundImages =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), uris -> {
                if (uris != null && !uris.isEmpty()) {
                    Log.d("OpenMultipleDocuments", "Number of items selected: " + uris.size());
                    File directory = new File(mContext.getFilesDir() + "/backgroundImages");
                    Utility.prepareDirectory(directory);
                    copyService.copyImages(uris, directory);
                } else {
                    Log.d("OpenMultipleDocuments", "No media selected");
                }
            });

    // Launcher for the permission
    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                pickBackgroundImages.launch(new String[]{"image/*"});
            });

    private final ActivityResultLauncher<Intent> exportFileLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                    Uri uri = result.getData().getData();
                    ExportPreferences export = new ExportPreferences(getActivity());
                    export.exportToFile(uri);
                }
            });

    private final ActivityResultLauncher<Intent> importFileLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                    Uri uri = result.getData().getData();
                    ImportPreferences importPrefs = new ImportPreferences(getActivity());
                    importPrefs.executeImport(uri, () -> {
                        if (getActivity() != null) {
                            getActivity().recreate();
                        }
                    });
                }
            });


    private void updateChooseDirectoryEnabledState() {
        Preference chooseDirectory = findPreference("chooseDirectoryBackgroundImage");
        if (chooseDirectory != null) {
            Boolean isRunning = CopyImagesDataHolder.getInstance().getImageCopyServiceStatus().getValue();
            boolean running = (isRunning != null && isRunning);
            chooseDirectory.setEnabled(bound && !running);
        }
    }

    int getMaxNumImages() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                && SdkExtensions.getExtensionVersion(Build.VERSION_CODES.R) >= 2) {
            return MediaStore.getPickImagesMaxLimit();
        }
        return 100;
    }

    boolean isNotificationAccessDenied() {
        NotificationManager n = (NotificationManager) mContext.getSystemService(Context.NOTIFICATION_SERVICE);
        return !n.isNotificationPolicyAccessGranted();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onAttach(@NonNull Activity activity) {
        super.onAttach(activity);
        mContext = activity;
        devicePolicyWrapper = new DevicePolicyWrapper(activity);
    }

    @Override
    public void onAttach(@NonNull Context context) {
        super.onAttach(context);
        mContext = context;
        devicePolicyWrapper = new DevicePolicyWrapper(context);
    }

    @Override
    public void onDetach() {
        super.onDetach();
        dismissSnackBar();
        closeAlertDialogs();
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        Log.d(TAG, "onCreate");
        super.onCreate(savedInstanceState);

        intentImageCopyService = new Intent(mContext, ImageCopyService.class);

        //Bind ImageCopyService
        if(mContext.bindService(intentImageCopyService, copyServiceConnection, Context.BIND_AUTO_CREATE)){
            Log.d(TAG, "Bind Service successful");
        } else {
            Log.d(TAG, "Bind Service failed");
        }
    }

    @Override
    public void onStart() {
        super.onStart();

        daydreamSettingsObserver = new DaydreamSettingsObserver(new Handler(Looper.getMainLooper()));
        mContext.getContentResolver().registerContentObserver(
                android.provider.Settings.Secure.getUriFor("screensaver_enabled"),
                true,
                daydreamSettingsObserver);
        mContext.getContentResolver().registerContentObserver(
                android.provider.Settings.Secure.getUriFor("screensaver_components"),
                true,
                daydreamSettingsObserver);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();

        if (bound) {
            mContext.unbindService(copyServiceConnection);
            bound = false;
        }

        try {
            mContext.getContentResolver().unregisterContentObserver(daydreamSettingsObserver);
        } catch (IllegalArgumentException | NullPointerException ignored) {

        }
    }

    private void resetAlwaysOnModeIfNotPurchased() {
        if (isPurchased(PurchaseManager.ITEM_ACTIONS)) {
            return;
        }
        SharedPreferences prefs = getPreferenceManager().getSharedPreferences();
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean("standbyEnabledWhileDisconnected", false);
        editor.putBoolean("scheduledAutoStartEnabled", false);
        editor.apply();
    }

    private void resetUseDeviceLockIfNotPurchased() {
        if (isPurchased(PurchaseManager.ITEM_ACTIONS)) {
            return;
        }
        SharedPreferences prefs = getPreferenceManager().getSharedPreferences();
        SharedPreferences.Editor editor = prefs.edit();
        editor.putBoolean("useDeviceLock", false);
        editor.apply();
        setupDeviceAdministratorPermissions(prefs);
    }

    void onPurchasesInitialized() {
        resetAlwaysOnModeIfNotPurchased();
        resetUseDeviceLockIfNotPurchased();
    }

    private void togglePurchasePreferences() {
        boolean isPurchasedDonation = isPurchased(PurchaseManager.ITEM_DONATION);
        boolean isPurchasedWeather = isPurchased(PurchaseManager.ITEM_WEATHER_DATA);
        boolean isPurchasedActions = isPurchased(PurchaseManager.ITEM_ACTIONS);
        Log.i(TAG, "actions: " + isPurchasedActions);
        Log.i(TAG, "weather: " + isPurchasedWeather);
        Log.i(TAG, "donation: " + isPurchasedDonation);
        enablePreference("expert_screen", isPurchasedActions);
        enablePreference("scheduled_autostart_screen", isPurchasedActions);
        enablePreference("activateDoNotDisturb", isPurchasedActions);
        enablePreference("speakTime", isPurchasedActions);
        enablePreference("useDeviceLock", isPurchasedActions);
        enablePreference("category_notifications", isPurchasedActions);
        enablePreference("enableRSS", isPurchasedActions);

        boolean enableNightMode =
                isPurchasedActions
                        || Utility.wasInstalledBefore(mContext, 2019, 11, 15);
        enablePreference("category_night_mode_display_management", enableNightMode);

        showPreference("donation_category", !isPurchasedDonation);
        showPreference("purchaseDesignPackage", !isPurchasedWeather);

        showPreference("purchaseActions", !isPurchasedActions);
        showPreference("purchaseActions2", !isPurchasedActions);
        showPreference("purchaseActions3", !isPurchasedActions);
        showPreference("purchaseProRss", !isPurchasedActions);

        boolean isEligibleThemes = ThemePresetManager.isUserEligible(mContext);
        showPreference("purchaseThemes", !isEligibleThemes);
        enablePreference("activeThemePreset", isEligibleThemes);
        enablePreference("reset_theme_defaults", isEligibleThemes);
        enablePreference("theme_animation_enabled", isEligibleThemes);
        enablePreference("theme_particle_effect", isEligibleThemes);
        enablePreference("theme_animation_only_charging", isEligibleThemes);
    }

    private boolean isPurchased(String sku) {
        PurchaseManager purchaseManager = PurchaseManager.getInstance(mContext);
        return purchaseManager.isPurchased(sku);
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Log.d(TAG, "onCreatePreferences called. Initial rootKey: " + rootKey);
        handler.removeCallbacks(runnableNotificationAccessChanged);

        // Get rootKey from arguments bundle first, if available
        Bundle arguments = getArguments();
        if (arguments != null && arguments.containsKey("rootKey")) {
            rootKey = getArguments().getString("rootKey");
            Log.d(TAG, "onCreatePreferences: rootKey from arguments: " + rootKey);
        }

        this.rootKey = rootKey; // Update fragment's internal rootKey
        getPreferenceManager().setSharedPreferencesName(PREFS_KEY);

        if (rootKey != null && !rootKey.isEmpty()) {
            Log.d(TAG, "onCreatePreferences: Handling specific rootKey: " + rootKey);
            switch (rootKey) {
                case "autostart":
                    setPreferencesFromResource(R.xml.preferences_autostart, rootKey);

                    if (! isIgnoringBatteryOptimization()) {
                        showPreference("startBatteryOptimization");
                    } else {
                        hidePreference("startBatteryOptimization");
                    }
                    break;
                case "clock":
                    setPreferencesFromResource(R.xml.preferences_clock, rootKey);
                    ClockLayoutPreviewPreference clockPreview = findPreference("clockLayoutPreview");
                    if (clockPreview != null) {
                        clockPreview.setImportAction(() -> importClockConfigLauncher.launch("application/json"));
                    }
                    break;
                case "background":
                    setPreferencesFromResource(R.xml.preferences_background, rootKey);
                    break;
                case "rss":
                    setPreferencesFromResource(R.xml.preferences_rss, rootKey);
                    break;
                case "brightness":
                    setPreferencesFromResource(R.xml.preferences_brightness, rootKey);
                    break;
                case "behaviour":
                    setPreferencesFromResource(R.xml.preferences_behaviour, rootKey);
                    break;
                case "nightmode":
                    setPreferencesFromResource(R.xml.preferences_nightmode, rootKey);
                    break;
                case "notifications":
                    setPreferencesFromResource(R.xml.preferences_notifications, rootKey);

                    Preference showNotificationPreference = findPreference("showNotification");
                    if (showNotificationPreference != null) {
                        handler.post(runnableNotificationAccessChanged);
                    }

                    if (showNotificationPreference != null) {

                        if (isNotificationAccessDenied()) {
                            showNotificationPreference.setSummary(getString(R.string.showNotificationsAccessNotGranted));
                            showNotificationPreference.setEnabled(false);

                            AlertDialog.Builder builder = new AlertDialog.Builder(mContext);
                            builder.setTitle(getString(R.string.showNotificationsAccessNotGranted))
                                    .setMessage(getString(R.string.showNotificationsAlertText))
                                    .setPositiveButton(android.R.string.ok, null)
                                    .setIcon(android.R.drawable.ic_dialog_alert);
                            AlertDialog alertdialog = builder.create();
                            dialogs.add(alertdialog);
                            alertdialog.show();
                        } else {
                            showNotificationPreference.setSummary(getString(R.string.showNotificationsAccessGranted));
                            showNotificationPreference.setEnabled(true);
                        }
                    }
                    break;
                case "help":
                    setPreferencesFromResource(R.xml.preferences_help_feedback, rootKey);
                    break;
                case "themes":
                    setPreferencesFromResource(R.xml.preferences_themes, rootKey);
                    setupThemeControls();
                    break;
                case "about":
                    setPreferencesFromResource(R.xml.preferences_about, rootKey);
                    break;
                default:
                    Log.d(TAG, "onCreatePreferences: Unknown rootKey: " + rootKey + ". Loading main preferences.");
                    setPreferencesFromResource(R.xml.preferences, null);
                    break;
            }
        } else {
            Log.d(TAG, "onCreatePreferences: rootKey is null or empty. Loading main preferences.");
            setPreferencesFromResource(R.xml.preferences, null);
        }

        initPurchasePreference("purchaseActions");
        initPurchasePreference("purchaseActions2");
        initPurchasePreference("purchaseActions3");
        initPurchasePreference("purchaseProRss");
        initPurchasePreference("donation_play");
        initPurchasePreference("purchaseDesignPackage");
        initPurchasePreference("purchaseDesignPackageBackground");
        initPurchasePreference("purchaseThemes");
    }

    @Override
    public boolean onPreferenceTreeClick(Preference preference) {
        if (preference != null && rootKey == null) {
            dismissSnackBar();
        }

        return super.onPreferenceTreeClick(preference);
    }

    @Override
    public void onResume() {
        Log.d(TAG, "onResume");
        super.onResume();
        init();
    }

    @Override
    public void onPause() {
        super.onPause();
        SharedPreferences prefs = getPreferenceManager().getSharedPreferences();
        if (prefs != null) {
            prefs.unregisterOnSharedPreferenceChangeListener(prefChangedListener);
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        view.post(() -> {
            final RecyclerView recyclerView = getListView();
            if (recyclerView != null) {
                recyclerView.setPadding(recyclerView.getPaddingLeft(), 0, recyclerView.getPaddingRight(), recyclerView.getPaddingBottom());
            }
        });
    }

    private void init() {
        Log.d(TAG, "init rootkey: " + rootKey);
        final Context context = mContext;

        togglePurchasePreferences();
        settings = new Settings(mContext);

        SharedPreferences prefs = getPreferenceManager().getSharedPreferences();
        if (prefs != null) {
            prefs.registerOnSharedPreferenceChangeListener(prefChangedListener);
        }

        Resources res = getResources();
        boolean enabled = res.getBoolean(R.bool.use_NotificationListenerService);
        if (!enabled) {
            removePreference("startNotificationService");
            removePreference("autostartForNotifications");
        }

        Bundle arguments = getArguments();
        if (arguments != null && arguments.containsKey("rootKey")) {
            rootKey = getArguments().getString("rootKey");
            Log.d(TAG, "init getArgument: " + rootKey);
        }

        if ("autostart".equals(rootKey)) {
            Preference prefHandlePower = findPreference("handle_power");
            if (prefHandlePower != null) {
                prefHandlePower.setOnPreferenceChangeListener((preference, new_value) -> {
                    boolean on = Boolean.parseBoolean(new_value.toString());
                    Utility.toggleComponentState(context, PowerConnectionReceiver.class, on);
                    return true;
                });
            }
        } else if ("background".equals(rootKey)) {
            setupBackgroundImageControls(prefs);
            Preference chooseImage = findPreference("chooseBackgroundImage");
            if (chooseImage != null) {
                chooseImage.setOnPreferenceClickListener(preference -> {
                    pickMedia.launch(
                            new PickVisualMediaRequest.Builder()
                            .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                            .build()
                    );
                    return true;
                });
            }
            Preference chooseDirectory = findPreference("chooseDirectoryBackgroundImage");
            if (chooseDirectory != null) {
                updateChooseDirectoryEnabledState();

                CopyImagesDataHolder.getInstance().getImageCopyServiceStatus().observe(this, serviceStatus-> {
                    Log.d(TAG,"serviceStatus: "+serviceStatus);
                    if (serviceStatus) {
                        CopyImagesDataHolder.getInstance().getImageProcessed().observe(this, imageProcessed -> {
                            chooseDirectory.setSummary(getString(R.string.copy_images, imageProcessed, CopyImagesDataHolder.getInstance().getImageUriSize().getValue()));
                            chooseDirectory.setEnabled(false);
                        });
                    }
                    else {
                        chooseDirectory.setSummary("");
                        updateChooseDirectoryEnabledState();
                    }
                });

                chooseDirectory.setOnPreferenceClickListener(preference -> {
                    if (com.firebirdberlin.nightdream.BuildConfig.ENABLE_MEDIA_LOCATION && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        if (ContextCompat.checkSelfPermission(mContext, Manifest.permission.ACCESS_MEDIA_LOCATION)
                                == PackageManager.PERMISSION_GRANTED) {
                            // permission granted
                            pickBackgroundImages.launch(new String[]{"image/*"});
                        } else {
                            // permission not granted
                            requestPermissionLauncher.launch(Manifest.permission.ACCESS_MEDIA_LOCATION);
                        }
                    } else {
                        pickBackgroundImages.launch(new String[]{"image/*"});
                    }
                    return true;
                });
            } else{
                Log.e(TAG,"Preference chooseDirectory is null");
            }
        } else if ("brightness".equals(rootKey)) {
            setupBrightnessControls(prefs);
            setupLightSensorPreferences();
        } else if ("behaviour".equals(rootKey)) {
            initUseDeviceLockPreference();
        } else if ("nightmode".equals(rootKey)) {
            setupLightSensorPreferences();
            setupNightModePreferences(prefs);
        } else if ("help".equals(rootKey)) {
            setupFeedbackPreferences();
        } else if ("about".equals(rootKey)) {
            setupAboutPreferences();
        } else {
            // main page
            setupDaydreamPreferences();
            setupTranslationRequest();
            setupNotificationCategory();
            setupBackgroundCategory();
        }


        if (Utility.isEmpty(rootKey) || "autostart".equals(rootKey)) {
            conditionallyShowSnackBar();
        }

        if (isAdded() && Utility.isEmpty(rootKey)) {
            conditionallyShowSnackBarPurchase();
        }
    }

    private void initPurchasePreference(String key) {
        Preference purchasePreference = findPreference(key);
        if (purchasePreference != null) {
            purchasePreference.setOnPreferenceClickListener(purchasePreferenceClickListener);
        }
    }

    private void setupFeedbackPreferences() {
        Preference bugReport = findPreference("bug_report");
        if (bugReport != null) {
            bugReport.setOnPreferenceClickListener(preference -> {
                sendEmail("Bug report: version " + BuildConfig.VERSION_NAME);
                return true;
            });
        }

        Preference featureRequest = findPreference("feature_request");
        if (featureRequest != null) {
            featureRequest.setOnPreferenceClickListener(preference -> {
                sendEmail("Feature request");
                return true;
            });
        }
    }

    private void setupAboutPreferences() {
        Preference recommendApp = findPreference("recommendApp");
        if (recommendApp != null) {
            recommendApp.setOnPreferenceClickListener(preference -> {
                recommendApp();
                return true;
            });
        }

        Preference exportPreferences = findPreference("exportPreferences");
        if (exportPreferences != null) {
            exportPreferences.setOnPreferenceClickListener(preference -> {
                String date = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.getDefault()).format(new Date());
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("application/x-nightdream-backup");
                intent.putExtra(Intent.EXTRA_TITLE, String.format("nightdream_backup_%s.ndb", date));
                exportFileLauncher.launch(intent);
                return true;
            });
        }

        Preference sendPreferencesEmail = findPreference("sendPreferencesEmail");
        if (sendPreferencesEmail != null) {
            sendPreferencesEmail.setOnPreferenceClickListener(preference -> {
                ExportPreferences export = new ExportPreferences(getActivity());
                export.sendViaEmail();
                return true;
            });
        }

        Preference importPreferences = findPreference("importPreferences");
        if (importPreferences != null) {
            importPreferences.setOnPreferenceClickListener(preference -> {
                ImportPreferences importPrefs = new ImportPreferences(getActivity());
                if (!importPrefs.canImport()) {
                    PreferencesActivity activity = ((PreferencesActivity) mContext);
                    if (activity != null) {
                        activity.showSubscriptionDialog();
                    }
                } else {
                    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("*/*");
                    importFileLauncher.launch(intent);
                }
                return true;
            });
        }

        Preference uninstallApp = findPreference("uninstallApp");
        if (uninstallApp != null) {
            uninstallApp.setOnPreferenceClickListener(preference -> {
                uninstallApplication();
                return true;
            });
        }
        Preference resetToDefaults = findPreference("reset_to_defaults");
        if (resetToDefaults != null) {

            resetToDefaults.setOnPreferenceClickListener(preference -> {
                AlertDialog.Builder builder = new AlertDialog.Builder(mContext);
                builder.setTitle(getResources().getString(R.string.confirm_reset))
                        .setMessage(getResources().getString(R.string.confirm_reset_question))
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(android.R.string.ok, (dialog, whichButton) -> {
                            settings.clear();
                            getPreferenceScreen().removeAll();
                            WakeUpReceiver.cancelAlarm(mContext);
                            DataSource db = new DataSource(mContext);
                            db.open();
                            db.dropData();
                            db.close();
                            PreferencesActivity activity = ((PreferencesActivity) mContext);
                            activity.recreate(); // Changed from initFragment() to recreate()
                        });

                AlertDialog alertdialog = builder.create();
                dialogs.add(alertdialog);
                alertdialog.show();

                return true;
            });

        }
    }

    private void setupLightSensorPreferences() {
        if (Utility.getLightSensor(mContext) == null) {
            Log.d(TAG, "no light sensor");

            ListPreference nightModePref = findPreference("nightModeActivationMode");
            if (nightModePref != null) {
                nightModePref.setEntries(
                        new String[]{
                                getString(R.string.night_mode_activation_manual),
                                getString(R.string.night_mode_activation_scheduled),
                        }
                );
                nightModePref.setEntryValues(new String[]{"0", "2"});
            }
        }
    }

    private void setupTranslationRequest() {
        if (!Utility.languageIs("de", "en")) {
            showPreference("translations_wanted");
        }
    }

    private void setupNotificationCategory() {
        Resources res = getResources();
        boolean enabled = res.getBoolean(R.bool.use_NotificationListenerService);
        if (!enabled) {
            hidePreference("notifications");
        } else {
            showPreference("notifications");
        }
    }

    private void setupBackgroundCategory() {
        if (Utility.isLowRamDevice(mContext)) {
            hidePreference("background");
        } else {
            showPreference("background");
        }
    }

    private void recommendApp() {
        String body = "https://firebirdberlin.github.io/nightdream/";
        String subject = getResources().getString(R.string.recommend_app_subject);
        String description = getResources().getString(R.string.recommend_app_desc);
        Intent sharingIntent = new Intent(Intent.ACTION_SEND);
        sharingIntent.setType("text/plain");
        sharingIntent.putExtra(Intent.EXTRA_SUBJECT, subject);
        sharingIntent.putExtra(Intent.EXTRA_TEXT, body);
        startActivity(Intent.createChooser(sharingIntent, description));
    }

    private void setupBrightnessControls(SharedPreferences prefs) {
        if (!isAdded()) return;
        Preference brightnessOffset = findPreference("brightness_offset");
        if (brightnessOffset == null) {
            return;
        }
        boolean hasLightSensor = (Utility.getLightSensor(mContext) != null);
        boolean on = prefs.getBoolean("autoBrightness", false) && hasLightSensor;

        showPreference("autoBrightness", hasLightSensor);
        String title = getString(R.string.brightness);
        if (on) {
            title = getString(R.string.brightness_offset);
        }
        brightnessOffset.setTitle(title);
        PreferenceScreen category = findPreference("brightness");
        if (category == null) return;

        removePreference("maxBrightnessBattery");
        removePreference("nightModeBrightnessInt");
        removePreference("maxBrightness");
        removePreference("minBrightness");
        float nightModeBrightness = prefs.getFloat("nightModeBrightness", 0.01f);
        SharedPreferences.Editor prefEditor = prefs.edit();
        if (on) {
            prefEditor.putInt("minBrightness", (int) (100 * nightModeBrightness));
            prefEditor.apply();

            InlineSeekBarPreference prefMinBrightness = new InlineSeekBarPreference(mContext);
            prefMinBrightness.setKey("minBrightness");
            prefMinBrightness.setTitle(getString(R.string.minBrightness));
            prefMinBrightness.setSummary("");
            prefMinBrightness.setRange(-100, 100);
            prefMinBrightness.setDefaultValue(0);
            prefMinBrightness.setIconSpaceReserved(false);

            InlineSeekBarPreference prefMaxBrightness = new InlineSeekBarPreference(mContext);
            prefMaxBrightness.setKey("maxBrightness");
            prefMaxBrightness.setTitle(getString(R.string.maxBrightness));
            prefMaxBrightness.setSummary("");
            prefMaxBrightness.setRange(1, 100);
            prefMaxBrightness.setDefaultValue(50);
            prefMaxBrightness.setIconSpaceReserved(false);

            category.addPreference(prefMinBrightness);
            category.addPreference(prefMaxBrightness);
        } else {
            prefEditor.putInt("nightModeBrightnessInt", (int) (100 * nightModeBrightness));
            prefEditor.apply();
            InlineSeekBarPreference prefNightModeBrightness = new InlineSeekBarPreference(mContext);
            prefNightModeBrightness.setKey("nightModeBrightnessInt");
            prefNightModeBrightness.setTitle(getString(R.string.brightness_night_mode));
            prefNightModeBrightness.setSummary("");
            prefNightModeBrightness.setRange(-100, 100);
            prefNightModeBrightness.setDefaultValue(0);
            prefNightModeBrightness.setIconSpaceReserved(false);
            category.addPreference(prefNightModeBrightness);
        }

        InlineSeekBarPreference prefMaxBrightnessBattery = new InlineSeekBarPreference(mContext);
        prefMaxBrightnessBattery.setKey("maxBrightnessBattery");
        prefMaxBrightnessBattery.setTitle(getString(R.string.maxBrightnessBattery));
        prefMaxBrightnessBattery.setSummary("");
        prefMaxBrightnessBattery.setRange(1, 100);
        prefMaxBrightnessBattery.setDefaultValue(25);
        prefMaxBrightnessBattery.setIconSpaceReserved(false);
        category.addPreference(prefMaxBrightnessBattery);
    }

    private void setupBackgroundImageControls(SharedPreferences prefs) {
        String selection = prefs.getString("backgroundMode", "1");
        showPreference("chooseBackgroundImage", "3".equals(selection));

        boolean on = "2".equals(selection);
        showPreference("gradientStartColor", on);
        showPreference("gradientEndColor", on);

        on = "4".equals(selection);
        showPreference("backgroundImageDuration", on);
        showPreference("backgroundImageZoomIn", on);
        showPreference("backgroundImageFadeIn", on);
        showPreference("backgroundImageMoveIn", on);
        showPreference("backgroundMovein", on);
        showPreference("backgroundImageFilter", on);
        showPreference("backgroundEXIF", on);
        showPreference("chooseDirectoryBackgroundImage", on);

        on = Utility.equalsAny(selection, "3", "4");
        showPreference("autoAccentColor", on);
        showPreference("slideshowStyle", on);
        showPreference("hideBackgroundImage", !"1".equals(selection));
        showPreference("clockBackgroundTransparency", !"1".equals(selection));

        boolean isPurchasedWeather = isPurchased(PurchaseManager.ITEM_WEATHER_DATA);
        showPreference("purchaseDesignPackageBackground", "4".equals(selection) && !isPurchasedWeather);
        boolean shallEnable = !"4".equals(selection) || isPurchasedWeather;
        enablePreference("autoAccentColor", shallEnable);
        enablePreference("backgroundEXIF", shallEnable);
        enablePreference("backgroundImageDuration", shallEnable);
        enablePreference("backgroundImageFadeIn", shallEnable);
        enablePreference("backgroundImageFilter", shallEnable);
        enablePreference("backgroundImageMoveIn", shallEnable);
        enablePreference("backgroundImageZoomIn", shallEnable);
        enablePreference("backgroundMovein", shallEnable);
        enablePreference("chooseDirectoryBackgroundImage", shallEnable);
        enablePreference("hideBackgroundImage", shallEnable);
        enablePreference("slideshowStyle", shallEnable);
    }

    private void setupNightModePreferences(SharedPreferences prefs) {
        int nightModeActivationMode = Integer.parseInt(prefs.getString("nightModeActivationMode", "1"));
        Log.i(TAG, "setupNightModePreferences " + nightModeActivationMode);
        enablePreference(
                "nightmode_timerange",
                nightModeActivationMode == Settings.NIGHT_MODE_ACTIVATION_SCHEDULED
        );
    }

    private void initUseDeviceLockPreference() {
        SwitchPreferenceCompat pref = findPreference("useDeviceLock");
        if (pref == null) {
            return;
        }

        if ("noGms".equals(BuildConfig.FLAVOR)) {
            pref.setVisible(false);
        }

        if (pref.isChecked() && !devicePolicyWrapper.isAdminActive()) {
            pref.setChecked(false);
        }
    }

    private void setupStandByService(SharedPreferences sharedPreferences) {
        Log.d(TAG, "setupStandByService()");
        if (!isAdded()) return;
        boolean on = isAutostartActivated(sharedPreferences);
        int newState = on ?
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED :
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED;

        if (!on) {
            ScreenWatcherService.stop(mContext);
        }

        PackageManager pm = mContext.getPackageManager();
        pm.setComponentEnabledSetting(
                new ComponentName(mContext, ScreenWatcherService.class),
                newState,
                PackageManager.DONT_KILL_APP
        );

        if (on) {
            ScreenWatcherService.start(mContext);
        }
        conditionallyShowSnackBar();
    }

    private boolean isAutostartActivated(SharedPreferences sharedPreferences) {
        if (Build.VERSION.SDK_INT >= 29 && Utility.isLowRamDevice(mContext)) return false;

        return (
                sharedPreferences.getBoolean("handle_power", false)
                        || sharedPreferences.getBoolean("standbyEnabledWhileDisconnected", false)
                        || sharedPreferences.getBoolean("scheduledAutoStartEnabled", false)
                        || sharedPreferences.getBoolean("autostartForNotifications", false)
        );
    }

    private boolean isIgnoringBatteryOptimization() {
        PowerManager powerManager = (PowerManager) mContext.getSystemService(Context.POWER_SERVICE);
        return (powerManager.isIgnoringBatteryOptimizations(mContext.getPackageName()));

    }

    private void setupNotificationAccessPermission(SharedPreferences sharedPreferences, String preferenceKey) {
        if (!isAdded()) return;
        boolean on = sharedPreferences.getBoolean(preferenceKey, false);
        NotificationManager notificationManager =
                (NotificationManager) mContext.getSystemService(Context.NOTIFICATION_SERVICE);
        if (on && !notificationManager.isNotificationPolicyAccessGranted()) {

            Intent intent =
                    new Intent(android.provider.Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS);

            startActivity(intent);
        }
    }

    private void setupDeviceAdministratorPermissions(SharedPreferences sharedPreferences) {
        if (isAdded()) {
            boolean shallUseDeviceLock = sharedPreferences.getBoolean("useDeviceLock", false);
            devicePolicyWrapper.setupDeviceAdministratorPermissions(shallUseDeviceLock);
        }
    }

    private void uninstallApplication() {
        devicePolicyWrapper.removeActiveAdmin();
        Uri packageURI = Uri.parse("package:" + NightDreamActivity.class.getPackage().getName());
        Intent intent = new Intent(Intent.ACTION_DELETE, packageURI);
        startActivity(intent);
    }

    private void resetScaleFactor(SharedPreferences sharedPreferences) {
        SharedPreferences.Editor prefEditor = sharedPreferences.edit();
        // reset custom scaling
        prefEditor.putFloat("scaleClockLandscape", -1.f);
        prefEditor.putFloat("scaleClockPortrait", -1.f);
        prefEditor.putFloat("scaleClock", -1.f);
        // reset custom translation
        prefEditor.remove("xPosition");
        prefEditor.remove("xPositionLandscape");
        prefEditor.remove("xPositionPortrait");
        prefEditor.remove("yPosition");
        prefEditor.remove("yPositionLandscape");
        prefEditor.remove("yPositionPortrait");
        prefEditor.apply();
    }

    private void enablePreference(String key, boolean on) {
        Preference preference = findPreference(key);
        if (preference != null) {
            preference.setEnabled(on);
        } else {
            Log.w(TAG, "WARNING: preference " + key + " not found.");
        }
    }

    private void showPreference(String key, boolean visible) {
        Preference preference = findPreference(key);
        if (preference != null) {
            preference.setVisible(visible);
        }
    }

    private void showPreference(String key) {
        Preference preference = findPreference(key);
        if (preference != null) {
            preference.setVisible(true);
        }
    }

    private void hidePreference(String key) {
        Preference preference = findPreference(key);
        if (preference != null) {
            preference.setVisible(false);
        }
    }

    private void removePreference(String key) {
        Preference preference = findPreference(key);
        removePreference(preference);
    }

    private void removePreference(Preference preference) {
        PreferenceGroup parent = getParent(getPreferenceScreen(), preference);
        if (parent != null) {
            parent.removePreference(preference);
        }
    }

    private PreferenceGroup getParent(PreferenceGroup root, Preference preference) {
        for (int i = 0; i < root.getPreferenceCount(); i++) {
            Preference p = root.getPreference(i);
            if (p == preference) {
                return root;
            }
            if (p instanceof PreferenceGroup) {
                PreferenceGroup parent = getParent((PreferenceGroup) p, preference);
                if (parent != null) {
                    return parent;
                }
            }
        }
        return null;
    }

    @Override
    public void onDisplayPreferenceDialog(Preference preference) {
        if (preference instanceof ColorPreference) {
            ColorPreference cp = (ColorPreference) preference;
            cp.showDialog(this, 0);
        } else super.onDisplayPreferenceDialog(preference);
    }

    private void setupDaydreamPreferences() {
        if (!isAdded()) {
            return;
        }

        if (Build.VERSION.SDK_INT >= 29 && Utility.isLowRamDevice(mContext)) {
            hidePreference("autostart");
        }

        enablePreference("autostart", !Utility.isConfiguredAsDaydream(mContext));
        Preference pref = findPreference("autostart");
        if (pref == null) {
            return;
        }
        boolean on = pref.isEnabled();
        String summary = on ? "" : getString(R.string.autostart_message_disabled);
        pref.setSummary(summary);
    }

    private void conditionallyShowSnackBar() {
        Log.i(TAG, "conditionallyShowSnackBar");
        SharedPreferences settings = mContext.getSharedPreferences(PREFS_KEY, 0);
        if (
                !Utility.hasPermissionCanDrawOverlays(mContext)
                        && !Utility.isLowRamDevice(mContext)
                        && isAutostartActivated(settings)
        ) {
            Activity activity = getActivity();
            if (activity == null) return;
            View view = activity.findViewById(android.R.id.content);
            snackbar = Snackbar.make(view, R.string.permission_request_overlays, Snackbar.LENGTH_INDEFINITE);
            int color = Utility.getRandomMaterialColor(mContext);
            int textColor = Utility.getContrastColor(color);
            View snackbarView = snackbar.getView();
            snackbarView.setBackgroundColor(color);
            snackbar.setActionTextColor(textColor);

            TextView tv = snackbarView.findViewById(R.id.snackbar_text);
            tv.setTextColor(textColor);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.0f);
            tv.setSingleLine(false);

            // Adjust the bottom margin of the Snackbar's view.
            // This will push the Snackbar up, revealing the content below it.
            ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) snackbarView.getLayoutParams();
            if (params != null) {
                params.bottomMargin = 75;
                snackbarView.setLayoutParams(params);
            }

            snackbar.setAction(android.R.string.ok, new CanDrawOverlaysPermissionListener());
            snackbar.show();
        } else {
            dismissSnackBar();
        }
    }

    private void conditionallyShowSnackBarPurchase() {
        SharedPreferences settings = mContext.getSharedPreferences(PREFS_KEY, 0);
        Log.d(TAG, "days: " + Utility.getDaysSinceFirstInstall(mContext));
        long lastTimeShown = settings.getLong("purchaseSnackBarTimestamp", 0L);
        long timeSinceShown = System.currentTimeMillis() - lastTimeShown;
        Log.i(TAG, "timeSinceShown: " + Utility.getDaysSinceFirstInstall(mContext));
        long daysInstalled = Utility.getDaysSinceFirstInstall(mContext);
        if (
                (snackbar != null && snackbar.isShown())
                        || Utility.isAirplaneModeOn(mContext)
                        || "noGms".equalsIgnoreCase(BuildConfig.FLAVOR)
                        || isPurchased(PurchaseManager.ITEM_ONE_YEAR_SUBSCRIPTION)
                        || isPurchased(PurchaseManager.ITEM_DONATION)
                        || isPurchased(PurchaseManager.ITEM_PRO)
                        || (isPurchased(PurchaseManager.ITEM_WEB_RADIO) && isPurchased(PurchaseManager.ITEM_WEATHER_DATA))
                        || daysInstalled < 4
                        || timeSinceShown < 60000 * 60 * 12 // 12 hours
        ) {
            return;
        }
        View view = getActivity().findViewById(android.R.id.content);
        snackbar = Snackbar.make(view, R.string.buy_upgrade_summary, Snackbar.LENGTH_INDEFINITE);
        int color = Utility.getRandomMaterialColor(mContext);
        int textColor = Utility.getContrastColor(color);
        View snackbarView = snackbar.getView();
        snackbarView.setBackgroundColor(color);

        // Adjust the bottom margin of the Snackbar's view.
        // This will push the Snackbar up, revealing the content below it.
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) snackbarView.getLayoutParams();
        if (params != null) {
            params.bottomMargin = 75; // Example value, adjust as needed
            snackbarView.setLayoutParams(params);
        }

        snackbar.setActionTextColor(textColor);

        TextView tv = snackbarView.findViewById(R.id.snackbar_text);
        tv.setTextColor(textColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.0f);
        tv.setSingleLine(false);

        snackbar.setAction(android.R.string.ok, new BuyUpgradeListener());
        snackbar.setDuration(10000);
        snackbar.show();
        SharedPreferences.Editor prefEditor = settings.edit();
        prefEditor.putLong("purchaseSnackBarTimestamp", System.currentTimeMillis());
        prefEditor.apply();
    }

    void dismissSnackBar() {
        if (snackbar != null && snackbar.isShown()) {
            snackbar.dismiss();
            snackbar = null;
        }
    }

    public void closeAlertDialogs() {
        for (AlertDialog dialog : dialogs)
            if ((dialog != null) && dialog.isShowing()) {
                dialog.dismiss();
            }
    }

    private String getDeviceInfo() {
        return String.format(
                Locale.US,
                "\n\n\n--- Device Information ---\n" +
                        "Manufacturer: %s\n" +
                        "Model: %s\n" +
                        "Flavor: %s\n" +
                        "Android Version: %s (API %d)\n" +
                        "App Version: %s (%d)\n",
                Build.MANUFACTURER,
                Build.MODEL,
                BuildConfig.FLAVOR,
                Build.VERSION.RELEASE,
                Build.VERSION.SDK_INT,
                BuildConfig.VERSION_NAME,
                BuildConfig.VERSION_CODE
        );
    }

    private void sendEmail(String subject) {
        String body = getDeviceInfo();
        String uriString = "mailto:night-clock@googlegroups.com" +
                "?subject=" + Uri.encode(subject) +
                "&body=" + Uri.encode(body);
        Intent intent = new Intent(Intent.ACTION_SENDTO);
        intent.setData(Uri.parse(uriString));
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException ex) {
            Toast.makeText(mContext, "There are no email clients installed.", Toast.LENGTH_SHORT).show();
        }
    }

    private class DaydreamSettingsObserver extends ContentObserver {
        DaydreamSettingsObserver(Handler handler) {
            super(handler);
        }

        @Override
        public void onChange(boolean selfChange) {
            super.onChange(selfChange);
            setupDaydreamPreferences();
        }
    }

    public class CanDrawOverlaysPermissionListener implements View.OnClickListener {
        @Override
        public void onClick(View v) {
            if (isAdded()) {
                Utility.requestPermissionCanDrawOverlays(mContext);
            }
        }
    }

    public class BuyUpgradeListener implements View.OnClickListener {
        @Override
        public void onClick(View v) {
            if (isAdded()) {
                PreferencesActivity activity = ((PreferencesActivity) mContext);
                activity.showSubscriptionDialog();

            }
        }
    }

    private void setupThemeControls() {
        ThemePreviewPreference previewPref = findPreference("themePreview");
        ListPreference activeThemePref = findPreference("activeThemePreset");
        Preference resetPref = findPreference("reset_theme_defaults");
        SwitchPreferenceCompat animEnabledPref = findPreference("theme_animation_enabled");
        ListPreference particleEffectPref = findPreference("theme_particle_effect");
        SwitchPreferenceCompat animOnlyChargingPref = findPreference("theme_animation_only_charging");

        SharedPreferences prefs = ThemePresetManager.getPreferences(mContext);
        boolean isEligible = ThemePresetManager.isUserEligible(mContext);

        showPreference("purchaseThemes", !isEligible);
        enablePreference("activeThemePreset", isEligible);
        enablePreference("reset_theme_defaults", isEligible);
        enablePreference("theme_animation_enabled", isEligible);
        enablePreference("theme_particle_effect", isEligible);
        enablePreference("theme_animation_only_charging", isEligible);

        if (previewPref != null) {
            String activeId = ThemePresetManager.getActivePresetId(mContext);
            previewPref.setIsUserEligible(isEligible);
            previewPref.setSelectedThemeId(activeId);
            previewPref.setOnUpgradeClickListener(() -> {
                if (isAdded() && getActivity() instanceof PreferencesActivity) {
                    ((PreferencesActivity) getActivity()).showSubscriptionDialog();
                }
            });
            previewPref.setOnApplyThemeListener(themeId -> {
                SharedPreferences preferences = getPreferenceManager().getSharedPreferences();
                if (preferences != null) {
                    preferences.unregisterOnSharedPreferenceChangeListener(prefChangedListener);
                }
                ThemePresetManager.switchTheme(mContext, themeId);
                setupThemeControls();
                if (preferences != null) {
                    preferences.registerOnSharedPreferenceChangeListener(prefChangedListener);
                }
                if (getView() != null) {
                    Snackbar.make(getView(), R.string.theme_updated, Snackbar.LENGTH_SHORT).show();
                }
            });
        }

        if (animEnabledPref != null) {
            animEnabledPref.setChecked(prefs.getBoolean("theme_animation_enabled", false));
        }
        if (particleEffectPref != null) {
            ParticleEffect particleEffect = ParticleEffect.fromPreference(prefs, "theme_particle_effect", ParticleEffect.SNOW);
            particleEffectPref.setValue(ParticleEffect.toPreferenceValue(particleEffect));
        }
        if (animOnlyChargingPref != null) {
            animOnlyChargingPref.setChecked(prefs.getBoolean("theme_animation_only_charging", false));
        }

        if (activeThemePref != null) {
            String activeId = ThemePresetManager.getActivePresetId(mContext);
            activeThemePref.setValue(activeId);
            activeThemePref.setOnPreferenceChangeListener((preference, newValue) -> {
                String newThemeId = (String) newValue;
                SharedPreferences preferences = getPreferenceManager().getSharedPreferences();
                if (preferences != null) {
                    preferences.unregisterOnSharedPreferenceChangeListener(prefChangedListener);
                }
                ThemePresetManager.switchTheme(mContext, newThemeId);
                setupThemeControls();
                if (preferences != null) {
                    preferences.registerOnSharedPreferenceChangeListener(prefChangedListener);
                }
                if (getView() != null) {
                    Snackbar.make(getView(), R.string.theme_updated, Snackbar.LENGTH_SHORT).show();
                }
                return true;
            });
        }

        if (resetPref != null) {
            resetPref.setOnPreferenceClickListener(p -> {
                SharedPreferences preferences = getPreferenceManager().getSharedPreferences();
                if (preferences != null) {
                    preferences.unregisterOnSharedPreferenceChangeListener(prefChangedListener);
                }
                ThemePresetManager.resetActiveThemeDefaults(mContext);
                setupThemeControls();
                if (preferences != null) {
                    preferences.registerOnSharedPreferenceChangeListener(prefChangedListener);
                }
                if (getView() != null) {
                    Snackbar.make(getView(), R.string.theme_reset_to_defaults, Snackbar.LENGTH_SHORT).show();
                }
                return true;
            });
        }
    }
}
