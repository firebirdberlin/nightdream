/*
 * NightDream
 * Copyright (C) 2026 Stefan Fruhner
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 3
 * of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 */

package com.firebirdberlin.radiostreamapi;

import android.util.Log;

import androidx.annotation.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Detects advertisements in raw ICY stream metadata blocks without Android/UI dependencies.
 */
public class IcyAdDetector {

    private static final String TAG = IcyAdDetector.class.getSimpleName();
    public static final String AD_TITLE = "[WERBUNG]";
    public static final long FALLBACK_BUFFER_MS = 1000L;

    private static final Pattern ADW_AD_PATTERN =
            Pattern.compile("adw_ad='true'", Pattern.CASE_INSENSITIVE);
    private static final Pattern INSERTION_TYPE_PATTERN =
            Pattern.compile("insertionType='(preroll|midroll|postroll)'",
                    Pattern.CASE_INSENSITIVE);
    private static final Pattern STREAM_TITLE_AD_PATTERN =
            Pattern.compile("\\b(Werbung|Werbeblock|Advert|Advertisement|Commercial)\\b",
                    Pattern.CASE_INSENSITIVE);
    private static final Pattern DURATION_MS_PATTERN =
            Pattern.compile("durationMilliseconds='?(\\d+)'?", Pattern.CASE_INSENSITIVE);

    private boolean adActive = false;
    private long fallbackDelayMs = -1L;

    /**
     * Evaluates an ICY metadata block and updates the internal ad state.
     *
     * @param rawMetadata complete raw ICY metadata string, may be {@code null}
     * @param streamTitle parsed {@code StreamTitle} value, may be {@code null}
     * @return {@code true} if an advertisement is currently active
     */
    public boolean processMetadata(@Nullable String rawMetadata, @Nullable String streamTitle) {
        Log.d(TAG, "processMetadata rawMetadata=" + rawMetadata);
        adActive = isAdBlock(rawMetadata, streamTitle);
        if (adActive) {
            long durationMs = extractDurationMilliseconds(rawMetadata);
            fallbackDelayMs = (durationMs >= 0L) ? durationMs + FALLBACK_BUFFER_MS : -1L;
        } else {
            fallbackDelayMs = -1L;
        }
        return adActive;
    }

    /**
     * Checks whether the given ICY metadata block represents an advertisement.
     *
     * @param rawMetadata complete raw ICY metadata string, may be {@code null}
     * @param streamTitle parsed {@code StreamTitle} value, may be {@code null}
     * @return {@code true} if any ad marker is matched
     */
    public static boolean isAdBlock(@Nullable String rawMetadata, @Nullable String streamTitle) {
        if (rawMetadata != null) {
            if (ADW_AD_PATTERN.matcher(rawMetadata).find()) {
                return true;
            }
            if (INSERTION_TYPE_PATTERN.matcher(rawMetadata).find()) {
                return true;
            }
        }
        if (streamTitle != null && !streamTitle.isEmpty()) {
            return STREAM_TITLE_AD_PATTERN.matcher(streamTitle).find();
        }
        return false;
    }

    /**
     * Extracts {@code durationMilliseconds} from a raw ICY metadata block if present.
     *
     * @param rawMetadata complete raw ICY metadata string, may be {@code null}
     * @return duration in milliseconds, or {@code -1} if absent or invalid
     */
    public static long extractDurationMilliseconds(@Nullable String rawMetadata) {
        if (rawMetadata == null || rawMetadata.isEmpty()) {
            return -1L;
        }
        Matcher matcher = DURATION_MS_PATTERN.matcher(rawMetadata);
        if (!matcher.find()) {
            return -1L;
        }
        String value = matcher.group(1);
        if (value == null) {
            return -1L;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return -1L;
        }
    }

    public boolean isAdActive() {
        return adActive;
    }

    /**
     * Returns the fallback timeout delay in milliseconds ({@code durationMilliseconds + 1000}),
     * or {@code -1} if no fallback timer should be scheduled.
     */
    public long getFallbackDelayMs() {
        return fallbackDelayMs;
    }

    /**
     * Ends the active advertisement state when the fallback timer expires.
     */
    public void onFallbackTimeout() {
        reset();
    }

    /**
     * Resets the detector state (e.g. on station switch or playback stop).
     */
    public void reset() {
        adActive = false;
        fallbackDelayMs = -1L;
    }

    /**
     * Prefixes {@code streamTitle} with {@link #AD_TITLE} while an ad is active,
     * otherwise returns {@code streamTitle}.
     *
     * @param streamTitle current parsed stream title, may be {@code null}
     * @return title to display in UI and notification
     */
    @Nullable
    public String resolveDisplayTitle(@Nullable String streamTitle) {
        if (!adActive) {
            return streamTitle;
        }
        if (streamTitle == null || streamTitle.isEmpty()) {
            return AD_TITLE;
        }
        return AD_TITLE + " " + streamTitle;
    }
}
