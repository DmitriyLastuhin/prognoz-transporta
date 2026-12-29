package com.noillicedert.bus_unofficial_client.recycler;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.noillicedert.bus_unofficial_client.WamTripStops;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class TripStopDiffCallbackTest {

    private static List<WamTripStops.Stop> twoStops() {
        return Arrays.asList(
                new WamTripStops.Stop(300, "Первая", "в сторону центра", 0),
                new WamTripStops.Stop(500, "Вторая", "в сторону центра", 1));
    }

    @Test
    public void arrivalUpdateKeepsSameStopButRebindsTime() {
        List<WamTripStops.Stop> oldStops = twoStops();
        List<WamTripStops.Stop> newStops = Arrays.asList(
                new WamTripStops.Stop(240, "Первая", "в сторону центра", 0),
                new WamTripStops.Stop(500, "Вторая", "в сторону центра", 1));
        TripStopDiffCallback callback = new TripStopDiffCallback(oldStops, newStops);

        assertTrue(callback.areItemsTheSame(0, 0));
        assertFalse(callback.areContentsTheSame(0, 0));
        assertTrue(callback.areContentsTheSame(1, 1));
    }

    @Test
    public void removingFirstStopChangesPositionDependentLabel() {
        List<WamTripStops.Stop> oldStops = twoStops();
        List<WamTripStops.Stop> newStops = Arrays.asList(
                new WamTripStops.Stop(500, "Вторая", "в сторону центра", 1));
        TripStopDiffCallback callback = new TripStopDiffCallback(oldStops, newStops);

        assertTrue(callback.areItemsTheSame(1, 0));
        assertFalse(callback.areContentsTheSame(1, 0));
    }
}
