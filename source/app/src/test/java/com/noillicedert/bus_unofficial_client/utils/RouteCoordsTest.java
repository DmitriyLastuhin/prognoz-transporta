package com.noillicedert.bus_unofficial_client.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class RouteCoordsTest {

    @Test
    public void rejectsNullOrNonArray() {
        assertNull(RouteCoords.usable(null));
        assertNull(RouteCoords.usable(""));
        assertNull(RouteCoords.usable("   "));
        assertNull(RouteCoords.usable("Ошибка соединения"));
        assertNull(RouteCoords.usable("{\"coords\":[]}"));
        assertNull(RouteCoords.usable("["));
    }

    @Test
    public void acceptsAndTrimsCoordinateArray() {
        assertEquals("[{\"lat\":1,\"lng\":2}]",
                RouteCoords.usable("  [{\"lat\":1,\"lng\":2}] \n"));
        assertEquals("[]", RouteCoords.usable("[]"));
    }
}
