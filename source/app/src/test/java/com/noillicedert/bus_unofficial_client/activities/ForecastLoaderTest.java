package com.noillicedert.bus_unofficial_client.activities;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.noillicedert.bus_unofficial_client.entities.NewRoute;
import com.noillicedert.bus_unofficial_client.entities.RoutesList;
import com.noillicedert.bus_unofficial_client.entities.Transport;
import java.util.ArrayList;
import java.util.Arrays;
import org.junit.Test;

public class ForecastLoaderTest {

    private static NewRoute route(int id, String type, String number) {
        return new NewRoute(id, type, "Маршрут " + number, number, 1, 2);
    }

    private static Transport transport(NewRoute route, String vehicle, int minutes) {
        // Для группировки нужны только route, vehicleId, time и вычисляемый ключ.
        return new Transport(minutes * 60, route, vehicle, "", 0);
    }

    @Test
    public void groupsTripsByRouteAndSortsGroupsByNearestArrival() {
        NewRoute bus10 = route(10, "А", "10");
        NewRoute trolley4 = route(20, "Т", "4");
        Transport busLate = transport(bus10, "b2", 8);
        Transport trolleyFirst = transport(trolley4, "t1", 2);
        Transport busNear = transport(bus10, "b1", 3);
        Transport trolleySecond = transport(trolley4, "t2", 7);

        ArrayList<ArrayList<Transport>> result = ForecastLoader.groupForecast(
                Arrays.asList(busLate, trolleySecond, busNear, trolleyFirst), null);

        assertEquals(2, result.size());
        assertEquals("t1", result.get(0).get(0).vehicleId);
        assertEquals("t2", result.get(0).get(1).vehicleId);
        assertEquals("b1", result.get(1).get(0).vehicleId);
        assertEquals("b2", result.get(1).get(1).vehicleId);
    }

    @Test
    public void routesFromChosenListGoFirst() {
        NewRoute first = route(10, "А", "10");
        NewRoute preferred = route(20, "Т", "4");
        RoutesList chosen = new RoutesList(7L, "Избранный маршрут");
        chosen.add(preferred);

        ArrayList<ArrayList<Transport>> result = ForecastLoader.groupForecast(
                Arrays.asList(transport(first, "a1", 1),
                        transport(preferred, "t1", 12)), chosen);

        assertEquals("t1", result.get(0).get(0).vehicleId);
        assertEquals("a1", result.get(1).get(0).vehicleId);
        assertTrue(result.size() == 2);
    }
}
