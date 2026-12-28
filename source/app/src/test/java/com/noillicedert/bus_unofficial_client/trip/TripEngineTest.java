package com.noillicedert.bus_unofficial_client.trip;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class TripEngineTest {

    @Test
    public void ignoresEmptyNamesAndStopsAtTheSamePlace() {
        List<TripStop> stops = Arrays.asList(
                new TripStop("1", "Первая", 55.0, 37.0),
                new TripStop("2", "", 55.0, 37.0),
                new TripStop("3", "Первая", 55.0001, 37.0001),
                new TripStop("4", "Вторая", 55.02, 37.02));
        TripEngine engine = new TripEngine(stops);
        assertEquals(2, engine.getStopCount());
    }

    @Test
    public void settingValuesAreClamped() {
        TripEngine engine = new TripEngine(Collections.<TripStop>emptyList());
        engine.setApproachMeters(1);
        assertEquals(80, engine.getApproachMeters());
        engine.setApproachMeters(100000);
        assertEquals(600, engine.getApproachMeters());
    }

    @Test
    public void rejectsInaccurateFixWithoutChangingState() {
        TripEngine engine = new TripEngine(Collections.singletonList(
                new TripStop("1", "Остановка", 55.001, 37.0)));
        assertTrue(engine.onFix(55.0, 37.0, 500.0, 10_000L, 5.0, 0.0).isEmpty());
        assertFalse(engine.snapshot().hasFix);
    }

    @Test
    public void announcesApproachThenArrivalOnlyOnce() {
        TripEngine engine = new TripEngine(Collections.singletonList(
                new TripStop("1", "Остановка", 55.001, 37.0)));

        List<TripEngine.Event> first = engine.onFix(55.0, 37.0, 5.0, 10_000L, 5.0, 0.0);
        assertEquals(1, first.size());
        assertEquals(TripEngine.EVENT_APPROACH, first.get(0).type);

        List<TripEngine.Event> second = engine.onFix(55.0005, 37.0, 5.0, 12_000L, 5.0, 0.0);
        assertEquals(1, second.size());
        assertEquals(TripEngine.EVENT_ARRIVE, second.get(0).type);

        assertTrue(engine.onFix(55.0005, 37.0, 5.0, 14_000L, 5.0, 0.0).isEmpty());
    }
}
