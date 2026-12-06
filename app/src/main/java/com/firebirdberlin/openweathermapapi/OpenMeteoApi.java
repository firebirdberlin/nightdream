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

package com.firebirdberlin.openweathermapapi;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import androidx.annotation.Keep;

import com.firebirdberlin.nightdream.util.HttpReader;
import com.firebirdberlin.openweathermapapi.models.City;
import com.firebirdberlin.openweathermapapi.models.WeatherEntry;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Keep
public class OpenMeteoApi {
    private static final String ENDPOINT = "https://api.open-meteo.com/v1/forecast";
    private static final String CACHE_FILE = "OpenMeteoApi";
    private static final long CACHE_VALIDITY_TIME = WeatherEntry.REQUEST_INTERVAL - 1;
    private static final String TAG = OpenMeteoApi.class.getSimpleName();
    private static long requestTimestamp = 0L;

    public static WeatherEntry fetchCurrentWeatherData(Context context, City city) {
        String responseText = fetchWeatherData(context, city);
        if (responseText == null || responseText.isEmpty()) {
            return null;
        }
        Data data = new Gson().fromJson(responseText, Data.class);
        if (data != null && data.current != null) {
            return data.current.toWeatherEntry(city, requestTimestamp);
        }
        return null;
    }

    public static List<WeatherEntry> fetchHourlyWeatherData(Context context, City city) {
        String responseText = fetchWeatherData(context, city);
        if (responseText == null || responseText.isEmpty()) {
            return new ArrayList<>();
        }
        Gson gson = new GsonBuilder().create();
        Data data = gson.fromJson(responseText, Data.class);

        if (data != null && data.isValid()) {
            return data.hourly.toWeatherEntries(city, requestTimestamp);
        }
        return new ArrayList<>();
    }

    private static String fetchWeatherData(Context context, City city) {
        String responseText;

        float lat = (float) city.lat;
        float lon = (float) city.lon;
        Log.d(TAG, "fetchWeatherData(" + lat + "," + lon + ")");
        String cacheFileName = String.format(
                Locale.getDefault(), "%s_%3.2f_%3.2f.txt", CACHE_FILE, lat, lon
        );

        HttpReader httpReader = new HttpReader(context, cacheFileName);
        httpReader.setCacheExpirationTimeMillis(CACHE_VALIDITY_TIME);
        URL url;
        try {
            url = getUrlForecast(lat, lon);
            responseText = httpReader.readUrl(url.toString(), false);
            requestTimestamp = httpReader.getRequestTimestamp();
        } catch (MalformedURLException e) {
            Log.e(TAG, "Malformed URL for OpenMeteo API", e);
            return null;
        }

        return responseText;
    }

    private static URL getUrlForecast(float lat, float lon) throws MalformedURLException {
        Uri builtUri = Uri.parse(ENDPOINT).buildUpon()
                .appendQueryParameter("latitude", String.valueOf(lat))
                .appendQueryParameter("longitude", String.valueOf(lon))
                .appendQueryParameter("current",
                        "temperature_2m,relative_humidity_2m,apparent_temperature," +
                        "precipitation,weather_code,cloud_cover,wind_speed_10m,wind_direction_10m,is_day")
                .appendQueryParameter("hourly",
                        "temperature_2m,relative_humidity_2m,apparent_temperature," +
                        "precipitation,weather_code,cloud_cover,wind_speed_10m,wind_direction_10m,is_day")
                .appendQueryParameter("wind_speed_unit", "ms")
                .appendQueryParameter("timeformat", "unixtime")
                .build();
        return new URL(builtUri.toString());
    }

    public static String wmoToIconCode(int weatherCode, int isDay) {
        String suffix = (isDay == 1) ? "d" : "n";
        switch (weatherCode) {
            case 0:
                return "01" + suffix;
            case 1:
            case 2:
                return "02" + suffix;
            case 3:
                return "04" + suffix;
            case 45:
            case 48:
                return "50" + suffix;
            case 51:
            case 53:
            case 55:
            case 80:
            case 81:
            case 82:
                return "09" + suffix;
            case 56:
            case 57:
            case 66:
            case 67:
            case 71:
            case 73:
            case 75:
            case 77:
            case 85:
            case 86:
                return "13" + suffix;
            case 61:
            case 63:
            case 65:
                return "10" + suffix;
            case 95:
            case 96:
            case 99:
                return "11" + suffix;
            default:
                return "01" + suffix;
        }
    }

    public static String wmoToMeteoconsSymbol(int weatherCode, int isDay) {
        switch (weatherCode) {
            case 0:
                return (isDay == 1) ? "B" : "C";
            case 1:
            case 2:
                return (isDay == 1) ? "H" : "I";
            case 3:
                return "Y";
            case 45:
            case 48:
                return "M";
            case 51:
            case 53:
            case 55:
            case 61:
            case 63:
            case 65:
            case 80:
            case 81:
            case 82:
                return "R";
            case 56:
            case 57:
            case 66:
            case 67:
                return "X";
            case 71:
            case 73:
            case 75:
            case 77:
            case 85:
            case 86:
                return "W";
            case 95:
            case 96:
            case 99:
                return "0";
            default:
                return (isDay == 1) ? "B" : "C";
        }
    }

    public static String wmoToDescription(int weatherCode) {
        switch (weatherCode) {
            case 0:
                return "Clear sky";
            case 1:
                return "Mainly clear";
            case 2:
                return "Partly cloudy";
            case 3:
                return "Overcast";
            case 45:
                return "Fog";
            case 48:
                return "Depositing rime fog";
            case 51:
                return "Light drizzle";
            case 53:
                return "Moderate drizzle";
            case 55:
                return "Dense drizzle";
            case 56:
                return "Light freezing drizzle";
            case 57:
                return "Dense freezing drizzle";
            case 61:
                return "Slight rain";
            case 63:
                return "Moderate rain";
            case 65:
                return "Heavy rain";
            case 66:
                return "Light freezing rain";
            case 67:
                return "Heavy freezing rain";
            case 71:
                return "Slight snow fall";
            case 73:
                return "Moderate snow fall";
            case 75:
                return "Heavy snow fall";
            case 77:
                return "Snow grains";
            case 80:
                return "Slight rain showers";
            case 81:
                return "Moderate rain showers";
            case 82:
                return "Violent rain showers";
            case 85:
                return "Slight snow showers";
            case 86:
                return "Heavy snow showers";
            case 95:
                return "Thunderstorm";
            case 96:
                return "Thunderstorm with hail";
            case 99:
                return "Thunderstorm with heavy hail";
            default:
                return "Unknown";
        }
    }

    @Keep
    static class Data {
        Current current;
        Hourly hourly;

        boolean isValid() {
            return hourly != null && hourly.time != null && !hourly.time.isEmpty();
        }
    }

    @Keep
    static class Current {
        long time;
        double temperature_2m;
        int relative_humidity_2m;
        double apparent_temperature;
        int is_day;
        double precipitation;
        int weather_code;
        int cloud_cover;
        double wind_speed_10m;
        int wind_direction_10m;

        WeatherEntry toWeatherEntry(City city, long reqTimestamp) {
            WeatherEntry entry = new WeatherEntry();
            entry.cityID = 0;
            entry.cityName = city.name;
            entry.lat = (float) city.lat;
            entry.lon = (float) city.lon;
            entry.request_timestamp = reqTimestamp;
            entry.timestamp = time;

            entry.temperature = temperature_2m + 273.15;
            entry.apparentTemperature = apparent_temperature + 273.15;
            entry.humidity = relative_humidity_2m;
            entry.clouds = cloud_cover;
            entry.rain1h = precipitation;
            entry.rain3h = -1;
            entry.windSpeed = wind_speed_10m;
            entry.windDirection = wind_direction_10m;
            entry.weatherIcon = wmoToIconCode(weather_code, is_day);
            entry.weatherIconMeteoconsSymbol = wmoToMeteoconsSymbol(weather_code, is_day);
            entry.description = wmoToDescription(weather_code);

            return entry;
        }
    }

    @Keep
    static class Hourly {
        List<Long> time;
        List<Double> temperature_2m;
        List<Integer> relative_humidity_2m;
        List<Double> apparent_temperature;
        List<Integer> is_day;
        List<Double> precipitation;
        List<Integer> weather_code;
        List<Integer> cloud_cover;
        List<Double> wind_speed_10m;
        List<Integer> wind_direction_10m;

        List<WeatherEntry> toWeatherEntries(City city, long reqTimestamp) {
            List<WeatherEntry> entries = new ArrayList<>();
            if (time == null) {
                return entries;
            }

            for (int i = 0; i < time.size(); i++) {
                WeatherEntry entry = new WeatherEntry();
                entry.cityID = 0;
                entry.cityName = city.name;
                entry.lat = (float) city.lat;
                entry.lon = (float) city.lon;
                entry.request_timestamp = reqTimestamp;
                entry.timestamp = time.get(i);

                if (temperature_2m != null && i < temperature_2m.size()) {
                    entry.temperature = temperature_2m.get(i) + 273.15;
                }
                if (apparent_temperature != null && i < apparent_temperature.size()) {
                    entry.apparentTemperature = apparent_temperature.get(i) + 273.15;
                }
                if (relative_humidity_2m != null && i < relative_humidity_2m.size()) {
                    entry.humidity = relative_humidity_2m.get(i);
                }
                if (cloud_cover != null && i < cloud_cover.size()) {
                    entry.clouds = cloud_cover.get(i);
                }
                if (precipitation != null && i < precipitation.size()) {
                    entry.rain1h = precipitation.get(i);
                }
                entry.rain3h = -1;
                if (wind_speed_10m != null && i < wind_speed_10m.size()) {
                    entry.windSpeed = wind_speed_10m.get(i);
                }
                if (wind_direction_10m != null && i < wind_direction_10m.size()) {
                    entry.windDirection = wind_direction_10m.get(i);
                }

                int isDayVal = (is_day != null && i < is_day.size()) ? is_day.get(i) : 1;
                int weatherCodeVal = (weather_code != null && i < weather_code.size()) ? weather_code.get(i) : 0;

                entry.weatherIcon = wmoToIconCode(weatherCodeVal, isDayVal);
                entry.weatherIconMeteoconsSymbol = wmoToMeteoconsSymbol(weatherCodeVal, isDayVal);
                entry.description = wmoToDescription(weatherCodeVal);

                entries.add(entry);
            }
            return entries;
        }
    }
}
