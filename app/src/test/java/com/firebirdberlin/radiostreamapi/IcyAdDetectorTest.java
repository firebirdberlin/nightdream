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

import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class IcyAdDetectorTest {

    private IcyAdDetector detector;

    @Before
    public void setUp() {
        detector = new IcyAdDetector();
    }

    @Test
    public void detectsAdwAdFlag() {
        String raw = "StreamTitle='';adw_ad='true';durationMilliseconds='25000';";
        assertTrue(detector.processMetadata(raw, ""));
        assertTrue(detector.isAdActive());
        assertEquals("[WERBUNG] Real Song", detector.resolveDisplayTitle("Real Song"));
        assertEquals("[WERBUNG]", detector.resolveDisplayTitle(""));
        assertEquals("[WERBUNG]", detector.resolveDisplayTitle(null));
        assertEquals(26000L, detector.getFallbackDelayMs());
    }

    @Test
    public void detectsInsertionTypes() {
        String[] types = {"preroll", "midroll", "postroll"};
        for (String type : types) {
            String raw = "StreamTitle='Spot';insertionType='" + type + "';";
            assertTrue("Should detect " + type, detector.processMetadata(raw, "Spot"));
            assertTrue(detector.isAdActive());
        }
    }

    @Test
    public void detectsWholeWordKeywordsCaseInsensitive() {
        String[] adTitles = {
                "Werbung",
                "Jetzt kommt werbung!",
                "WERBEBLOCK",
                "Short advert here",
                "Advertisement Break",
                "Commercial"
        };
        for (String title : adTitles) {
            assertTrue("Should detect: " + title, detector.processMetadata(null, title));
            assertEquals("[WERBUNG] " + title, detector.resolveDisplayTitle(title));
        }
    }

    @Test
    public void doesNotMatchPartialWords() {
        assertFalse(detector.processMetadata(null, "Bewerbungsgespräch"));
        assertFalse(detector.processMetadata(null, "Adventure Time"));
        assertFalse(detector.processMetadata(null, "Commercialize"));
    }

    @Test
    public void emptyStreamTitleAloneIsNotAnAd() {
        assertFalse(detector.processMetadata("StreamTitle='';", ""));
        assertFalse(detector.processMetadata(null, ""));
        assertFalse(detector.processMetadata(null, null));
        assertFalse(detector.isAdActive());
    }

    @Test
    public void nextCleanBlockEndsAd() {
        detector.processMetadata("StreamTitle='Werbung';adw_ad='true';", "Werbung");
        assertTrue(detector.isAdActive());

        detector.processMetadata("StreamTitle='Artist - Song';", "Artist - Song");
        assertFalse(detector.isAdActive());
        assertEquals(-1L, detector.getFallbackDelayMs());
        assertEquals("Artist - Song", detector.resolveDisplayTitle("Artist - Song"));
    }

    @Test
    public void fallbackTimeoutEndsAd() {
        String raw = "StreamTitle='';adw_ad='true';durationMilliseconds='15000';";
        detector.processMetadata(raw, "");
        assertTrue(detector.isAdActive());
        assertEquals(16000L, detector.getFallbackDelayMs());

        detector.onFallbackTimeout();
        assertFalse(detector.isAdActive());
        assertEquals(-1L, detector.getFallbackDelayMs());
        assertNull(detector.resolveDisplayTitle(null));
    }

    @Test
    public void resetClearsAdStateAndTimer() {
        String raw = "StreamTitle='Werbung';durationMilliseconds='30000';";
        detector.processMetadata(raw, "Werbung");
        assertTrue(detector.isAdActive());
        assertEquals(31000L, detector.getFallbackDelayMs());

        detector.reset();
        assertFalse(detector.isAdActive());
        assertEquals(-1L, detector.getFallbackDelayMs());
    }

    @Test
    public void extractDurationWithoutQuotes() {
        assertEquals(12345L,
                IcyAdDetector.extractDurationMilliseconds("durationMilliseconds=12345;"));
        assertEquals(-1L, IcyAdDetector.extractDurationMilliseconds("StreamTitle='Song';"));
    }
}
