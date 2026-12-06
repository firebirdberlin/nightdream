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

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

@RunWith(JUnit4.class)
public class OpenMeteoApiTest {

    @Test
    public void testWmoToIconCode() {
        assertEquals("01d", OpenMeteoApi.wmoToIconCode(0, 1));
        assertEquals("01n", OpenMeteoApi.wmoToIconCode(0, 0));
        assertEquals("02d", OpenMeteoApi.wmoToIconCode(2, 1));
        assertEquals("04d", OpenMeteoApi.wmoToIconCode(3, 1));
        assertEquals("50d", OpenMeteoApi.wmoToIconCode(45, 1));
        assertEquals("10d", OpenMeteoApi.wmoToIconCode(61, 1));
        assertEquals("13d", OpenMeteoApi.wmoToIconCode(71, 1));
        assertEquals("11d", OpenMeteoApi.wmoToIconCode(95, 1));
    }

    @Test
    public void testWmoToMeteoconsSymbol() {
        assertEquals("B", OpenMeteoApi.wmoToMeteoconsSymbol(0, 1));
        assertEquals("C", OpenMeteoApi.wmoToMeteoconsSymbol(0, 0));
        assertEquals("H", OpenMeteoApi.wmoToMeteoconsSymbol(2, 1));
        assertEquals("Y", OpenMeteoApi.wmoToMeteoconsSymbol(3, 1));
        assertEquals("M", OpenMeteoApi.wmoToMeteoconsSymbol(45, 1));
        assertEquals("R", OpenMeteoApi.wmoToMeteoconsSymbol(61, 1));
        assertEquals("W", OpenMeteoApi.wmoToMeteoconsSymbol(71, 1));
        assertEquals("0", OpenMeteoApi.wmoToMeteoconsSymbol(95, 1));
    }

    @Test
    public void testWmoToDescription() {
        assertEquals("Clear sky", OpenMeteoApi.wmoToDescription(0));
        assertEquals("Overcast", OpenMeteoApi.wmoToDescription(3));
        assertEquals("Fog", OpenMeteoApi.wmoToDescription(45));
        assertEquals("Slight rain", OpenMeteoApi.wmoToDescription(61));
        assertEquals("Thunderstorm", OpenMeteoApi.wmoToDescription(95));
    }
}
