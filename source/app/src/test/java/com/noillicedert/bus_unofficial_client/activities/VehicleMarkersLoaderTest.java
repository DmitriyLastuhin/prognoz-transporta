package com.noillicedert.bus_unofficial_client.activities;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VehicleMarkersLoaderTest {

    @Test
    public void freshCursorIsKeptAndViewIsUpdated() {
        long now = 1_000_000L;
        VehicleMarkersLoader.CursorState state =
                VehicleMarkersLoader.resolveCursor(17, now - 10_000L, now);

        assertEquals(17, state.cursor);
        assertFalse(state.staleReset);
        assertFalse(state.recreateView);
    }

    @Test
    public void staleCursorIsResetAndMapIsRecreated() {
        long now = 1_000_000L;
        VehicleMarkersLoader.CursorState state =
                VehicleMarkersLoader.resolveCursor(17, now - 180_001L, now);

        assertEquals(0, state.cursor);
        assertTrue(state.staleReset);
        assertTrue(state.recreateView);
    }

    @Test
    public void cursorZeroRecreatesMapEvenWithRecentUpdate() {
        VehicleMarkersLoader.CursorState state =
                VehicleMarkersLoader.resolveCursor(0, 1_000_000L, 1_000_000L);

        assertEquals(0, state.cursor);
        assertFalse(state.staleReset);
        assertTrue(state.recreateView);
    }

    @Test
    public void noPreviousUpdateKeepsCursorWithoutStaleReset() {
        VehicleMarkersLoader.CursorState state =
                VehicleMarkersLoader.resolveCursor(17, 0L, 1_000_000L);

        assertEquals(17, state.cursor);
        assertFalse(state.staleReset);
        assertFalse(state.recreateView);
    }
}
