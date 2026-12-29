package com.noillicedert.bus_unofficial_client.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class WamHttpCachePolicyTest {

    @Test
    public void staticDirectoriesHaveOwnFreshness() {
        assertEquals(WamHttpCachePolicy.STOPS_AND_ROUTES_SECONDS,
                WamHttpCachePolicy.freshnessSeconds(
                        "https://bus62.ru/novocheb/php%20direct/getStations.php?city=novocheb&info=01234&"));
        assertEquals(WamHttpCachePolicy.STOPS_AND_ROUTES_SECONDS,
                WamHttpCachePolicy.freshnessSeconds(
                        "http://bus19.ru/php/getRoutes.php?city=abakan&info=01234&"));
        assertEquals(WamHttpCachePolicy.ROUTE_NODES_SECONDS,
                WamHttpCachePolicy.freshnessSeconds(
                        "https://bus62.ru/novocheb/php/getRouteNodes.php?city=novocheb&type=0&rid=152"));
        assertEquals(WamHttpCachePolicy.STOPS_AND_ROUTES_SECONDS,
                WamHttpCachePolicy.freshnessSeconds(
                        "https://bus62.ru/novocheb/php/GETROUTES.PHP?city=novocheb#fragment"));
    }

    @Test
    public void forecastsAndConfigAreNotOverridden() {
        assertEquals(0, WamHttpCachePolicy.freshnessSeconds(
                "https://bus62.ru/novocheb/config.js"));
        assertEquals(0, WamHttpCachePolicy.freshnessSeconds(
                "https://bus62.ru/novocheb/php%20direct/getStationForecasts.php?sid=1&type=0&city=novocheb"));
        assertEquals(0, WamHttpCachePolicy.freshnessSeconds(
                "https://bus62.ru/novocheb/php/getVehiclesMarkers.php?rids=1-0&city=novocheb"));
        assertEquals(0, WamHttpCachePolicy.freshnessSeconds(
                "https://bus62.ru/novocheb/php/getVehicleForecasts.php?vid=1&type=0&city=novocheb"));
        assertEquals(0, WamHttpCachePolicy.freshnessSeconds(
                "https://example.test/getStations.php.bak"));
        assertEquals(0, WamHttpCachePolicy.freshnessSeconds(null));
    }
}
