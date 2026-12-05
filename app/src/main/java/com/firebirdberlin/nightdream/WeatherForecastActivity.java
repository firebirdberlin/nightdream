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
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import android.graphics.drawable.GradientDrawable;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.tabs.TabLayoutMediator;

import com.firebirdberlin.dwd.PollenExposureRequestTask;
import com.firebirdberlin.nightdream.airquality.AirQualityData;
import com.firebirdberlin.nightdream.airquality.AirQualityRequestTask;
import com.firebirdberlin.nightdream.models.FontCache;
import com.firebirdberlin.nightdream.services.ScreenWatcherService;
import com.firebirdberlin.nightdream.ui.DirectionIconView;
import com.firebirdberlin.openweathermapapi.ForecastRequestTask;
import com.firebirdberlin.openweathermapapi.ForecastRequestTaskToday;
import com.firebirdberlin.openweathermapapi.GeocoderApi;
import com.firebirdberlin.openweathermapapi.WeatherLocationDialogFragment;
import com.firebirdberlin.openweathermapapi.models.City;
import com.firebirdberlin.openweathermapapi.models.WeatherEntry;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class WeatherForecastActivity
        extends BillingHelperActivity
        implements ForecastRequestTask.AsyncResponse,
        ForecastRequestTaskToday.AsyncResponse,
        PollenExposureRequestTask.AsyncResponse,
        AirQualityRequestTask.AsyncResponse,
        WeatherLocationDialogFragment.WeatherLocationDialogListener {
    private static final String TAG = WeatherForecastActivity.class.getSimpleName();
    final int PERMISSIONS_REQUEST_ACCESS_LOCATION = 4000;
    final int MENU_ITEM_SEARCH = 3000;
    final int MENU_ITEM_ENABLE_GPS = 3001;
    final int MENU_ITEM_LOCATION_0 = 3002;
    final int MENU_ITEM_LOCATION_1 = 3003;
    final int MENU_ITEM_LOCATION_2 = 3004;
    final int MENU_ITEM_LOCATION_3 = 3005;
    final int MENU_ITEM_LOCATION_4 = 3006;
    final int MENU_ITEM_PREFERENCES = 3007;
    final int[] MENU_ITEMS_LOCATION = new int[]{
            MENU_ITEM_LOCATION_0,
            MENU_ITEM_LOCATION_1,
            MENU_ITEM_LOCATION_2,
            MENU_ITEM_LOCATION_3,
            MENU_ITEM_LOCATION_4,
    };
    private Settings settings;
    private boolean locationAccessGranted = false;
    private boolean autoLocationEnabled = false;
    private ArrayList<City> cities = null;
    private City selectedCity = null;
    private Snackbar snackbar;
    private WeatherForecastTabAdapter adapter;
    private TabLayout tabLayout;
    private ViewPager2 viewPager;
    private WeatherEntry todayWeatherEntry = null;
    private List<WeatherEntry> forecastWeatherEntries = null;
    private PollenExposure pollenExposureResult = null;

    public PollenExposure getPollenExposureResult() {
        return pollenExposureResult;
    }

    public City getSelectedCity() {
        return selectedCity;
    }

    private LocationManager locationManager = null;
    private static final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final LocationListener locationListener = new LocationListener() {
        @Override
        public void onLocationChanged(@NonNull final Location location) {
            Log.d(TAG, "onLocationChanged");
            if (locationManager != null && locationListener != null) {
                locationManager.removeUpdates(locationListener);
            }
            executorService.execute(() -> {
                City city = GeocoderApi.findCityByCoordinates(
                        getApplicationContext(),
                        location.getLatitude(),
                        location.getLongitude()
                );
                final City resolvedCity;
                if (city == null) {
                    resolvedCity = new City();
                    resolvedCity.lat = location.getLatitude();
                    resolvedCity.lon = location.getLongitude();
                    resolvedCity.name = "current";
                } else {
                    if (Utility.isEmpty(city.name)) {
                        city.name = "current";
                    }
                    resolvedCity = city;
                }

                runOnUiThread(() -> {
                    selectedCity = resolvedCity;
                    Log.i(TAG, "location updated " + resolvedCity.toJson());
                    requestWeather(resolvedCity);
                });
            });
        }

        @Override
        @SuppressWarnings("deprecation")
        public void onStatusChanged(String s, int i, Bundle bundle) {
        }

        @Override
        public void onProviderEnabled(@NonNull String s) {
        }

        @Override
        public void onProviderDisabled(@NonNull String s) {
        }
    };

    static {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
    }

    public static void start(Context context) {
        Intent intent = new Intent(context, WeatherForecastActivity.class);
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Log.d(TAG, "onCreate");
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_weather_forecast);
        viewPager = findViewById(R.id.viewPager);
        tabLayout = findViewById(R.id.tabLayout);
        cities = Settings.getFavoriteWeatherLocations(this);
    }

    @Override
    protected void onStart() {
        super.onStart();
        Log.d(TAG, "onStart()");
        locationAccessGranted = hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION);
        settings = new Settings(this);
        settings.initWeatherAutoLocationEnabled();
        selectedCity = settings.getCityForWeather();
        autoLocationEnabled = settings.getWeatherAutoLocationEnabled();
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        adapter = new WeatherForecastTabAdapter(this);
        adapter.addFragment(new WeatherForecastTabWeather(), getResources().getString(R.string.forecast));
        adapter.addFragment(new WeatherForecastTabPollen(), getResources().getString(R.string.showPollen));

        viewPager.setAdapter(adapter);
        new TabLayoutMediator(tabLayout, viewPager, (tab, position) -> {
            tab.setText(adapter.getTitle(position));
        }).attach();
        updateTabVisibility(selectedCity, null);
    }

    @Override
    public void onResume() {
        Log.d(TAG, "onResume()");
        super.onResume();
        settings = new Settings(this);
        if (todayWeatherEntry != null) {
            onRequestFinished(todayWeatherEntry);
        }
        if (forecastWeatherEntries != null) {
            onRequestFinished(forecastWeatherEntries);
        }
        if (pollenExposureResult != null) {
            onRequestFinished(pollenExposureResult);
        }
    }

    @SuppressWarnings("ConstantConditions")
    void init() {
        Log.d(TAG, "init()");

        if (!isPurchased(PurchaseManager.ITEM_WEATHER_DATA)) {
            adapter = new WeatherForecastTabAdapter(this);
            adapter.addFragment(
                    new WeatherForecastTabPreview(),
                    getResources().getString(R.string.forecast));

            runOnUiThread(() -> {
                viewPager.setAdapter(adapter);
                new TabLayoutMediator(tabLayout, viewPager, (tab, position) -> {
                    tab.setText(adapter.getTitle(position));
                }).attach();
                if (tabLayout != null) {
                    tabLayout.setVisibility(View.GONE);
                }
            });

            ((WeatherForecastTabPreview) adapter.getFragment(0)).setupForecastPreview(settings);
            actionBarSetup("Ecotopia");

            WeatherEntry fakeToday = new WeatherEntry();
            fakeToday.cityName = "Ecotopia";
            fakeToday.temperature = 293.15;
            fakeToday.apparentTemperature = 292.15;
            fakeToday.humidity = 53;
            fakeToday.clouds = 71;
            fakeToday.windSpeed = 3.4;
            fakeToday.windDirection = 247;
            fakeToday.weatherIcon = "04n";
            fakeToday.weatherIconMeteoconsSymbol = "Y";
            fakeToday.description = "scattered clouds";
            fakeToday.timestamp = System.currentTimeMillis() / 1000;
            onRequestFinished(fakeToday);
        } else {
            runOnUiThread(() -> {
                viewPager.setAdapter(adapter);
                new TabLayoutMediator(tabLayout, viewPager, (tab, position) -> {
                    tab.setText(adapter.getTitle(position));
                }).attach();
                updateTabVisibility(selectedCity, null);
            });

            if ((autoLocationEnabled && !locationAccessGranted) || (!autoLocationEnabled && selectedCity == null)) {
                Log.i(TAG, "Showing weather location dialog for manual search.");
                showWeatherLocationDialog();
            } else if (autoLocationEnabled && locationAccessGranted) {
                Log.i(TAG, "starting with auto location (GPS)");
                getWeatherForCurrentLocation();
            } else { // This means !autoLocationEnabled && selectedCity != null
                Log.i(TAG, "starting with " + selectedCity.toJson());
                addToFavoriteCities(selectedCity);
                requestWeather(selectedCity);
            }

            conditionallyShowSnackBar();
        }
    }

    public void onRequestFinished(WeatherEntry entry) {
        this.todayWeatherEntry = entry;
        LinearLayout todayView = findViewById(R.id.todayView);
        if (todayView == null) return;
        todayView.removeAllViews();
        if (entry == null || !entry.isValid()) {
            return;
        }
        Log.d(TAG, "onRequestFinished() WeatherEntry: " + entry);

        View summaryView = LayoutInflater.from(this)
                .inflate(R.layout.layout_weather_summary_today, todayView, false);

        TextView summaryIcon = summaryView.findViewById(R.id.summaryIcon);
        TextView summaryTemperature = summaryView.findViewById(R.id.summaryTemperature);
        TextView summaryDescription = summaryView.findViewById(R.id.summaryDescription);
        TextView summaryHumidity = summaryView.findViewById(R.id.summaryHumidity);
        TextView summarySunrise = summaryView.findViewById(R.id.summarySunrise);
        TextView summarySunset = summaryView.findViewById(R.id.summarySunset);
        TextView summaryMoonrise = summaryView.findViewById(R.id.summaryMoonrise);
        TextView summaryMoonset = summaryView.findViewById(R.id.summaryMoonset);
        TextView summaryMoonPhase = summaryView.findViewById(R.id.summaryMoonPhase);
        DirectionIconView summaryWindDirection = summaryView.findViewById(R.id.summaryWindDirection);
        TextView summaryWind = summaryView.findViewById(R.id.summaryWind);
        TextView summaryRainIcon = summaryView.findViewById(R.id.summaryRainIcon);
        TextView summaryRainText = summaryView.findViewById(R.id.summaryRainText);
        View summaryRainLayout = summaryView.findViewById(R.id.summaryRainLayout);

        Typeface typeface = FontCache.get(this, "fonts/meteocons.ttf");
        if (summaryIcon != null) {
            summaryIcon.setTypeface(typeface);
            summaryIcon.setText(entry.weatherIconMeteoconsSymbol);
        }

        if (summaryRainIcon != null) {
            summaryRainIcon.setTypeface(typeface);
        }

        if (summaryRainLayout != null) {
            if (entry.rain3h > 0.) {
                if (summaryRainIcon != null) summaryRainIcon.setText("R");
                if (summaryRainText != null) {
                    summaryRainText.setText(
                            String.format(Locale.getDefault(), "%.1f mm", entry.rain3h));
                }
                summaryRainLayout.setVisibility(View.VISIBLE);
            } else if (entry.rain1h > 0.) {
                if (summaryRainIcon != null) summaryRainIcon.setText("R");
                if (summaryRainText != null) {
                    summaryRainText.setText(
                            String.format(Locale.getDefault(), "%.1f mm", entry.rain1h));
                }
                summaryRainLayout.setVisibility(View.VISIBLE);
            } else {
                summaryRainLayout.setVisibility(View.GONE);
            }
        }

        if (summaryTemperature != null) {
            summaryTemperature.setText(entry.formatTemperatureText(
                    settings.temperatureUnit, settings.showApparentTemperature));
        }

        if (summaryDescription != null) {
            summaryDescription.setText(entry.description);
            summaryDescription.setVisibility(
                    !Utility.isEmpty(entry.description) ? View.VISIBLE : View.GONE);
        }

        if (summaryHumidity != null) {
            String humidityText = entry.formatHumidityText();
            if (!Utility.isEmpty(humidityText)) {
                summaryHumidity.setText(humidityText);
                summaryHumidity.setVisibility(View.VISIBLE);
            } else {
                summaryHumidity.setVisibility(View.GONE);
            }
        }

        String timeFormat = settings.getFullTimeFormat();
        Calendar mCalendar = Calendar.getInstance();

        if (summarySunrise != null) {
            mCalendar.setTimeInMillis(entry.getSunriseTime());
            summarySunrise.setText(Utility.formatTime(timeFormat, mCalendar));
        }

        if (summarySunset != null) {
            mCalendar.setTimeInMillis(entry.getSunsetTime());
            summarySunset.setText(Utility.formatTime(timeFormat, mCalendar));
        }

        boolean moonUp = entry.isMoonUp();

        if (summaryMoonrise != null) {
            // up:   last rise (past)
            // down: next rise (future)
            long moonrise = entry.getMoonriseTime();
            if (moonrise != 0L) {
                mCalendar.setTimeInMillis(moonrise);
                summaryMoonrise.setText(Utility.formatTime(timeFormat, mCalendar));
            } else {
                summaryMoonrise.setText("-");
            }
        }
        if (summaryMoonset != null) {
            // up:   next set
            // down: first set after the next rise (always after the rise shown above)
            long moonset = entry.getMoonsetTime();
            if (moonset != 0L) {
                mCalendar.setTimeInMillis(moonset);
//                String text = Utility.formatTime(timeFormat, mCalendar);

//                java.util.Calendar ref = java.util.Calendar.getInstance();
//                ref.setTimeInMillis(entry.timestamp * 1000L);
//                if (mCalendar.get(java.util.Calendar.DAY_OF_YEAR) != ref.get(java.util.Calendar.DAY_OF_YEAR)
//                        || mCalendar.get(java.util.Calendar.YEAR) != ref.get(java.util.Calendar.YEAR)) {
//                    text += " +1";
//                }
//                summaryMoonset.setText(text);
                mCalendar.setTimeInMillis(moonset);
                summaryMoonset.setText(Utility.formatTime(timeFormat, mCalendar));
            } else {
                summaryMoonset.setText("-");
            }
        }

        if (summaryMoonPhase != null) {
            org.shredzone.commons.suncalc.MoonIllumination illumination = entry.getMoonIllumination();
            double fraction = illumination.getFraction();
            String moonEmoji = getMoonEmoji(illumination.getPhase());
            summaryMoonPhase.setText(String.format(Locale.getDefault(), "%s %d%%", moonEmoji, Math.round(fraction * 100)));
        }

        if (summaryWindDirection != null) {
            summaryWindDirection.setColor(Color.WHITE);
            summaryWindDirection.setMode(settings.windDirectionIconMode);
            summaryWindDirection.setDirection(entry.windDirection);
        }

        if (summaryWind != null) {
            summaryWind.setText(formatWindText(entry, settings.speedUnit));
        }

        todayView.addView(summaryView);

        new AirQualityRequestTask(this, this).execute(entry.lat, entry.lon);

        settings.setWeatherEntry(entry);
        ScreenWatcherService.updateNotification(
                getApplicationContext(), entry, settings.temperatureUnit);
    }

    private String formatWindText(WeatherEntry entry, int speedUnit) {
        String windSpeedBeaufort = String.format(
                Locale.getDefault(),
                "%d Bft",
                WindSpeedConversion.metersPerSecondToBeaufort(entry.windSpeed)
        );
        String formatted = entry.formatWindText(speedUnit);
        return switch (speedUnit) {
            case WeatherEntry.MILES_PER_HOUR, WeatherEntry.KM_PER_HOUR, WeatherEntry.KNOT ->
                    String.format("%s (%s)", formatted, windSpeedBeaufort);
            default -> String.format(
                    Locale.getDefault(),
                    "%.1f m/s (%s)",
                    entry.windSpeed,
                    windSpeedBeaufort
            );
        };
    }

    public void onRequestFinished(List<WeatherEntry> entries) {
        Log.i(TAG, "onRequestFinished()");
        this.forecastWeatherEntries = entries;
        if (!entries.isEmpty()) {
            WeatherEntry firstEntry = entries.get(0);
            String cityName = firstEntry.cityName;
            if (Utility.isEmpty(cityName) || "current".equals(cityName)) {
                if (!autoLocationEnabled && selectedCity != null) {
                    cityName = selectedCity.name;
                }
            }
            if (Utility.isEmpty(cityName) || "current".equals(cityName)) {
                cityName = getString(R.string.weather_current_location);
            }
            actionBarSetup(cityName);
        }
        if (adapter == null || adapter.getItemCount() <= 0) {
            return;
        }
        try {
            ((WeatherForecastTabWeather) adapter.getFragment(0)).onRequestFinished(entries, settings);
        } catch (ClassCastException e) {
            Log.e(TAG, "ClasscastException e");
        }

    }

    @Override
    public void onRequestError(@NonNull Exception exception) {
        Log.e(TAG, "onRequestError", exception);
    }

    private void actionBarSetup(String subtitle) {
        ActionBar ab = getSupportActionBar();
        if (ab != null) {
            ab.setTitle(R.string.forecast);
            ab.setSubtitle(subtitle);
        }
    }

    public void onRequestFinished(PollenExposure result) {
        Log.d(TAG, "onRequestFinished(PollenExposure)");
        pollenExposureResult = result;
        if (adapter == null || adapter.getItemCount() <= 1) {
            updateTabVisibility(selectedCity, result);
            return;
        }
        Fragment fragment = adapter.getFragment(1);
        if (fragment instanceof WeatherForecastTabPollen) {
            ((WeatherForecastTabPollen) fragment).onRequestFinished(selectedCity, result);
        }
        updateTabVisibility(selectedCity, result);
    }

    @SuppressWarnings("unused")
    private void updateTabVisibility(@Nullable City city, @Nullable PollenExposure result) {
        if (tabLayout == null) return;
        boolean isGermany = City.isGermany(city);

        if (!isGermany) {
            tabLayout.setVisibility(View.GONE);
            return;
        }

        if (adapter != null && adapter.getItemCount() > 1) {
            tabLayout.setVisibility(View.VISIBLE);
        } else {
            tabLayout.setVisibility(View.GONE);
        }
    }

    @Override
    public void onRequestFinished(@Nullable AirQualityData result) {
        Log.d(TAG, "onRequestFinished(AirQualityData): " + result);
        View todayView = findViewById(R.id.todayView);
        if (todayView == null) return;
        FrameLayout container = todayView.findViewById(R.id.airQualityContainer);
        if (container == null) return;
        container.removeAllViews();

        if (result == null || !result.hasAnyData()) {
            container.setVisibility(View.GONE);
            return;
        }

        View aqView = LayoutInflater.from(this)
                .inflate(R.layout.layout_air_quality_summary, container, false);

        TextView stationText = aqView.findViewById(R.id.airQualityStationText);
        TextView lqiBadge = aqView.findViewById(R.id.airQualityLqiBadge);
        TextView pm25 = aqView.findViewById(R.id.airQualityPm25);
        TextView pm10 = aqView.findViewById(R.id.airQualityPm10);
        TextView no2 = aqView.findViewById(R.id.airQualityNo2);
        TextView o3 = aqView.findViewById(R.id.airQualityO3);
        View infoButton = aqView.findViewById(R.id.airQualityInfoButton);

        if (stationText != null) {
            String stationStr = result.stationName + " ("
                    + String.format(Locale.getDefault(), "%.1f km", result.distanceKm) + ")";
            if (!Utility.isEmpty(result.timeEndCet)) {
                String timeStr = result.timeEndCet;
                if (timeStr.length() >= 16) {
                    timeStr = timeStr.substring(11, 16);
                }
                stationStr += " • " + timeStr + " Uhr";
            }
            stationText.setText(stationStr);
        }

        if (lqiBadge != null) {
            LqiStyle style = getLqiStyle(result.lqiIndex);
            lqiBadge.setText(style.textResId);
            GradientDrawable bg = (GradientDrawable) lqiBadge.getBackground().mutate();
            bg.setColor(style.color);
        }

        if (pm25 != null) pm25.setText(AirQualityData.formatValue(result.pm25));
        if (pm10 != null) pm10.setText(AirQualityData.formatValue(result.pm10));
        if (no2 != null) no2.setText(AirQualityData.formatValue(result.no2));
        if (o3 != null) o3.setText(AirQualityData.formatValue(result.o3));

        if (infoButton != null) {
            infoButton.setOnClickListener(v -> showAirQualityInfoDialog());
        }

        container.addView(aqView);
        container.setVisibility(View.VISIBLE);
    }

    private void showAirQualityInfoDialog() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.air_quality_info_title)
                .setMessage(getString(R.string.air_quality_info_dialog_text)
                        + "\n\n" + getString(R.string.air_quality_attribution))
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    void addToFavoriteCities(City city) {
        if (city != null && cities != null) {
            Log.i(TAG, "addToFavoriteCities(" + city.toJson() + ")");
            if (!cities.contains(city)) {
                cities.add(city);
                while (cities.size() > MENU_ITEMS_LOCATION.length) {
                    cities.remove(0);
                }
            }
            selectedCity = city;
            Settings.setFavoriteWeatherLocations(this, cities);
            invalidateOptionsMenu();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (locationManager != null && locationListener != null) {
            locationManager.removeUpdates(locationListener);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        if (cities != null) {
            for (int i = 0; i < cities.size(); i++) {
                City city = cities.get(i);
                if (city != null) {
                    menu.add(Menu.NONE, MENU_ITEMS_LOCATION[i], Menu.NONE, city.name)
                            .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
                }
            }
        }
        menu.add(Menu.NONE, MENU_ITEM_ENABLE_GPS, Menu.NONE, getString(R.string.weather_current_location))
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
        menu.add(Menu.NONE, MENU_ITEM_SEARCH, Menu.NONE, getString(R.string.weather_city_id_title))
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
        menu.add(Menu.NONE, MENU_ITEM_PREFERENCES, Menu.NONE, getString(R.string.preferences))
                .setIcon(R.drawable.ic_settings)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);

        int num_items = cities.size() + 3;
        for (int i = 0; i < cities.size(); i++) {
            City city = cities.get(i);
            final MenuItem item = menu.getItem(i);
            item.setCheckable(true);
            item.setChecked(city.equals(selectedCity) && !autoLocationEnabled);
        }
        menu.getItem(num_items - 3).setCheckable(true);
        menu.getItem(num_items - 3).setChecked(locationAccessGranted && autoLocationEnabled);

        boolean on = isPurchased(PurchaseManager.ITEM_WEATHER_DATA);
        for (int i = 0; i < num_items; i++) {
            menu.getItem(i).setEnabled(on);
        }
        MenuItem item = menu.getItem(num_items - 1);
        item.setVisible(on);

        return true;
    }

    void setAutoLocationEnabled(boolean autoLocationEnabled) {
        this.autoLocationEnabled = autoLocationEnabled;
        settings.setWeatherAutoLocationEnabled(autoLocationEnabled);
        if (autoLocationEnabled) {
            settings.setWeatherLocation(null);
        }
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        switch (item.getItemId()) {
            case MENU_ITEM_PREFERENCES:
                WeatherPreferenceActivity.start(this);
                return true;
            case MENU_ITEM_SEARCH:
                showWeatherLocationDialog();
                invalidateOptionsMenu();
                return true;
            case MENU_ITEM_ENABLE_GPS:
                autoLocationEnabled = !autoLocationEnabled;
                setAutoLocationEnabled(autoLocationEnabled);
                getWeatherForCurrentLocation();
                invalidateOptionsMenu();
                return true;
            case MENU_ITEM_LOCATION_0:
                onWeatherLocationSelected(cities.get(0));
                return true;
            case MENU_ITEM_LOCATION_1:
                onWeatherLocationSelected(cities.get(1));
                return true;
            case MENU_ITEM_LOCATION_2:
                onWeatherLocationSelected(cities.get(2));
                return true;
            case MENU_ITEM_LOCATION_3:
                onWeatherLocationSelected(cities.get(3));
                return true;
            case MENU_ITEM_LOCATION_4:
                onWeatherLocationSelected(cities.get(4));
                return true;
            default:
                return false;
        }
    }

    private void showWeatherLocationDialog() {
        FragmentManager fm = getSupportFragmentManager();
        WeatherLocationDialogFragment dialog = new WeatherLocationDialogFragment();
        dialog.show(fm, "weather_location_selection_dialog");
    }

    public void onWeatherLocationSelected(City city) {
        Log.d(TAG, "onWeatherLocationSelected");

        setAutoLocationEnabled(false);
        settings.setWeatherLocation(city);
        selectedCity = city;
        addToFavoriteCities(city);
        requestWeather(city);
    }

    @SuppressLint("MissingPermission")
    private void getWeatherForCurrentLocation() {
        if (!hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            requestPermissions(
                    new String[]{Manifest.permission.ACCESS_COARSE_LOCATION},
                    PERMISSIONS_REQUEST_ACCESS_LOCATION
            );
            return;
        }
        Log.i(TAG, "searching location");
        getLastKnownLocation();
        try {
            locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER, 0, 0, locationListener
            );
        } catch (RuntimeException e) {
            Log.e(TAG, "RuntimeException");
        }
    }

    private void getLastKnownLocation() {
        if (!hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            return;
        }
        List<String> providers = locationManager.getProviders(true);
        for (String provider : providers) {
            if (LocationManager.GPS_PROVIDER.equals(provider)) {
                continue;
            }
            @SuppressLint("MissingPermission")
            Location location = locationManager.getLastKnownLocation(provider);
            if (location == null) continue;
            if (locationManager != null && locationListener != null) {
                locationManager.removeUpdates(locationListener);
            }
            executorService.execute(() -> {
                City city = GeocoderApi.findCityByCoordinates(
                        getApplicationContext(),
                        location.getLatitude(),
                        location.getLongitude()
                );
                final City resolvedCity;
                if (city == null) {
                    resolvedCity = new City();
                    resolvedCity.lat = location.getLatitude();
                    resolvedCity.lon = location.getLongitude();
                    resolvedCity.name = "current";
                } else {
                    if (Utility.isEmpty(city.name)) {
                        city.name = "current";
                    }
                    resolvedCity = city;
                }

                runOnUiThread(() -> {
                    selectedCity = resolvedCity;
                    Log.i(TAG, "last known location updated " + resolvedCity.toJson());
                    requestWeather(resolvedCity);
                });
            });
            break;
        }
    }

    void requestWeather(City city) {
        if (!isPurchased(PurchaseManager.ITEM_WEATHER_DATA)) {
            return;
        }
        if (city != null) {
            pollenExposureResult = null;
            new ForecastRequestTask(this, settings.getWeatherProvider(), this).execute(city.toJson());
            new ForecastRequestTaskToday(this, settings.getWeatherProvider(), this).execute(city.toJson());
            Log.i(TAG, "requesting pollen data for " + city.toJson());
            new PollenExposureRequestTask(this, this).execute(city.lat, city.lon);
            updateTabVisibility(city, null);
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults
    ) {
        if (requestCode == PERMISSIONS_REQUEST_ACCESS_LOCATION) {// If request is cancelled, the result arrays are empty.
            if (grantResults.length > 0 &&
                    grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Permission is granted. Continue the action or workflow
                // in your app.
                Log.i(TAG, "Permission granted");
                locationAccessGranted = true;
                autoLocationEnabled = true;
                getWeatherForCurrentLocation();
                // initTabView(new City());
            } else {
                // Explain to the user that the feature is unavailable because
                // the features requires a permission that the user has denied.
                // At the same time, respect the user's decision. Don't link to
                // system settings in an effort to convince the user to change
                // their decision.
                locationAccessGranted = false;
                if (cities != null && !cities.isEmpty()) {
                    City firstCity = cities.get(0);
                    if (firstCity != null) {
                        Log.i(TAG, "Permission denied, activating first favorite location: " + firstCity.name);
                        onWeatherLocationSelected(firstCity);
                    }
                }
            }
            invalidateOptionsMenu();
            return;
        }
        // Other 'case' lines to check for other
        // permissions this app might request.
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    @Override
    protected void onItemPurchased(String sku) {
        super.onItemPurchased(sku);
        init();
        invalidateOptionsMenu();
        City city = settings.getCityForWeather();
        if (!autoLocationEnabled && city == null) {
            showWeatherLocationDialog();
        }
    }

    protected void onPurchasesInitialized() {
        Log.i(TAG, "onPurchasesInitialized");
        super.onPurchasesInitialized();

        // Use post to ensure this runs after the view hierarchy is attached and laid out
        if (viewPager != null) {
            viewPager.post(() -> {
                init();
                invalidateOptionsMenu();
            });
        } else {
            // Fallback if onCreate hasn't finished yet (unlikely here but safe)
            init();
            invalidateOptionsMenu();
        }
    }

    private boolean isLocationProviderEnabled() {
        if (locationManager == null) {
            return false;
        }
        boolean gpsEnabled = false;
        boolean networkEnabled = false;
        try {
            gpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        } catch (Exception e) {
            Log.e(TAG, "Error checking GPS provider", e);
        }
        try {
            networkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
        } catch (Exception e) {
            Log.e(TAG, "Error checking network provider", e);
        }
        return gpsEnabled || networkEnabled;
    }

    private void conditionallyShowSnackBar() {
        if (!isLocationProviderEnabled()) {
            View view = findViewById(android.R.id.content);
            snackbar = Snackbar.make(view, R.string.permission_request_location_mode, Snackbar.LENGTH_INDEFINITE);
            int color = Utility.getRandomMaterialColor(this);
            int textColor = Utility.getContrastColor(color);
            View snackbarView = snackbar.getView();
            snackbarView.setBackgroundColor(color);
            snackbar.setActionTextColor(textColor);

            TextView tv = snackbarView.findViewById(com.google.android.material.R.id.snackbar_text);
            tv.setTextColor(textColor);

            snackbar.setAction(R.string.action_change, new LocationProviderSettingListener());
            snackbar.show();
        }
    }

    private String getMoonEmoji(double phaseDegrees) {
        // map -180..180 (new moon at ±180, full moon at 0) to 0..1 (new moon at 0, full at 0.5)
        double cycle = ((phaseDegrees + 180.0) % 360.0 + 360.0) % 360.0 / 360.0;

        if (cycle < 0.03 || cycle > 0.97) {
            return "🌑";
        } else if (cycle < 0.22) {
            return "🌒"; // waxing crescent
        } else if (cycle < 0.28) {
            return "🌓"; // first quarter
        } else if (cycle < 0.47) {
            return "🌔"; // waxing gibbous
        } else if (cycle < 0.53) {
            return "🌕";
        } else if (cycle < 0.72) {
            return "🌖"; // waning gibbous
        } else if (cycle < 0.78) {
            return "🌗"; // last quarter
        } else {
            return "🌘"; // waning crescent
        }
    }

    // LQI: Luftqualitätsindex (Air Quality Index)
    private record LqiStyle(int color, int textResId) {}

    private LqiStyle getLqiStyle(int lqiIndex) {
        return switch (lqiIndex) {
            case AirQualityData.LQI_VERY_GOOD ->
                    new LqiStyle(Color.parseColor("#00B0F0"), R.string.air_quality_lqi_1);
            case AirQualityData.LQI_GOOD ->
                    new LqiStyle(Color.parseColor("#4DAF4A"), R.string.air_quality_lqi_2);
            case AirQualityData.LQI_MODERATE ->
                    new LqiStyle(Color.parseColor("#F1C40F"), R.string.air_quality_lqi_3);
            case AirQualityData.LQI_POOR ->
                    new LqiStyle(Color.parseColor("#E67E22"), R.string.air_quality_lqi_4);
            case AirQualityData.LQI_VERY_POOR ->
                    new LqiStyle(Color.parseColor("#E74C3C"), R.string.air_quality_lqi_5);
            default ->
                    new LqiStyle(Color.GRAY, R.string.air_quality_lqi_unknown);
        };
    }

    void dismissSnackBar() {
        if (snackbar != null && snackbar.isShown()) {
            snackbar.dismiss();
            snackbar = null;
        }
    }

    public class LocationProviderSettingListener implements View.OnClickListener {

        @Override
        public void onClick(View v) {
            Intent viewIntent = new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS);
            startActivity(viewIntent);
        }
    }
}
