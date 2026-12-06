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

package com.firebirdberlin.nightdream.util;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.CalendarContract;
import android.util.Log;

import androidx.core.content.ContextCompat;

import com.firebirdberlin.nightdream.events.AppEventBus;
import com.firebirdberlin.nightdream.events.OnCalendarEventsLoadedEvent;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Calendar;
import java.util.HashSet;
import java.util.concurrent.TimeUnit;

/**
 * A utility class to load calendar events.
 */
public class CalendarEventLoader {

    private static final String TAG = CalendarEventLoader.class.getSimpleName();
    private static final long CACHE_DURATION_MS = TimeUnit.MINUTES.toMillis(30);

    private static CalendarEvents cachedEvents;
    private static long lastCacheTimeMillis = 0;
    private static boolean permissionWasGranted = false;
    private static boolean observerRegistered = false;

    public static class CalendarEvents {
        public final HashSet<LocalDate> oneTimeEvents;
        public final HashSet<LocalDate> recurringEvents;

        CalendarEvents(HashSet<LocalDate> oneTimeEvents, HashSet<LocalDate> recurringEvents) {
            this.oneTimeEvents = oneTimeEvents;
            this.recurringEvents = recurringEvents;
        }
    }

    public static synchronized void invalidateCache() {
        cachedEvents = null;
        lastCacheTimeMillis = 0;
    }

    /**
     * Loads one-time and recurring calendar events within a specified time range, using a cache.
     * The cache is invalidated every 30 minutes, or when calendar data changes or permissions are granted.
     *
     * @param context The context.
     * @return A CalendarEvents object containing sets of days for one-time and recurring events.
     */
    public static synchronized CalendarEvents loadEvents(Context context) {
        boolean hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR)
                == PackageManager.PERMISSION_GRANTED;

        if (!hasPermission) {
            Log.w(TAG, "READ_CALENDAR permission not granted. Cannot load events.");
            permissionWasGranted = false;
            cachedEvents = null;
            return new CalendarEvents(new HashSet<>(), new HashSet<>());
        }

        if (!permissionWasGranted) {
            permissionWasGranted = true;
            invalidateCache();
        }

        if (!observerRegistered && context.getApplicationContext() != null) {
            try {
                observerRegistered = true;
                context.getApplicationContext().getContentResolver().registerContentObserver(
                        CalendarContract.Events.CONTENT_URI,
                        true,
                        new ContentObserver(new Handler(Looper.getMainLooper())) {
                            @Override
                            public void onChange(boolean selfChange) {
                                super.onChange(selfChange);
                                Log.d(TAG, "Calendar data changed. Invalidating cache and publishing event.");
                                invalidateCache();
                                new Thread(() -> {
                                    loadEvents(context);
                                    AppEventBus.publish(new OnCalendarEventsLoadedEvent());
                                }).start();
                            }
                        }
                );
            } catch (Exception e) {
                Log.e(TAG, "Failed to register content observer for calendar", e);
            }
        }

        long currentTimeMillis = System.currentTimeMillis();
        if (cachedEvents != null && (currentTimeMillis - lastCacheTimeMillis) < CACHE_DURATION_MS) {
            Log.d(TAG, "Returning cached calendar events.");
            return cachedEvents;
        }

        Log.d(TAG, "Cache expired, cleared, or permission newly granted. Fetching real calendar events.");

        HashSet<LocalDate> eventDays = new HashSet<>();
        HashSet<LocalDate> recurringEventDays = new HashSet<>();

        Calendar beginTime = Calendar.getInstance();
        beginTime.add(Calendar.MONTH, -3);
        long startMillis = beginTime.getTimeInMillis();

        Calendar endTime = Calendar.getInstance();
        endTime.add(Calendar.YEAR, 1);
        long endMillis = endTime.getTimeInMillis();

        ContentResolver cr = context.getContentResolver();

        final String[] INSTANCE_PROJECTION = new String[]{
                CalendarContract.Instances.BEGIN,          // 0: The start time of the instance
                CalendarContract.Instances.EVENT_ID,       // 1: The original event's ID
                CalendarContract.Events.RRULE              // 2: The recurrence rule
        };

        Uri.Builder builder = CalendarContract.Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(builder, startMillis);
        ContentUris.appendId(builder, endMillis);

        Cursor cursor = null;
        try {
            cursor = cr.query(
                    builder.build(),
                    INSTANCE_PROJECTION,
                    null,
                    null,
                    null
            );
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    long beginVal = cursor.getLong(0);
                    String rrule = cursor.getString(2);

                    boolean isRecurring = (rrule != null && !rrule.isEmpty());

                    LocalDate day = Instant.ofEpochMilli(beginVal)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate();

                    if (isRecurring) {
                        recurringEventDays.add(day);
                    } else {
                        eventDays.add(day);
                    }
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Error querying calendar instances", e);
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }

        cachedEvents = new CalendarEvents(eventDays, recurringEventDays);
        lastCacheTimeMillis = currentTimeMillis;
        AppEventBus.publish(new OnCalendarEventsLoadedEvent());
        return cachedEvents;
    }
}
