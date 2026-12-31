/*
 * NightDream
 * Copyright (C) 2026 Stefan Fruhner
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

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PreferencesFragmentTest {
    @Test
    public void idleServiceDoesNotUnlockSlideshowSelection() {
        assertFalse(PreferencesFragment.canSelectSlideshowImages(false, true, false));
    }

    @Test
    public void unlockedSlideshowRequiresAnIdleBoundService() {
        assertFalse(PreferencesFragment.canSelectSlideshowImages(true, false, false));
        assertFalse(PreferencesFragment.canSelectSlideshowImages(true, true, true));
        assertTrue(PreferencesFragment.canSelectSlideshowImages(true, true, false));
    }
}
