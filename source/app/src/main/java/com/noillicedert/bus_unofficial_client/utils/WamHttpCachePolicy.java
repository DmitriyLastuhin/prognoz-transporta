package com.noillicedert.bus_unofficial_client.utils;

import java.util.Locale;

/**
 * Срок свежести статических справочников города для HTTP-кэша.
 *
 * Сервер отдаёт getStations.php, getRoutes.php и getRouteNodes.php
 * с Cache-Control: max-age=0 и без ETag/Last-Modified, поэтому OkHttp сам
 * такие ответы не кэширует. Для успешных JSON-массивов этих адресов
 * задаётся собственный небольшой срок годности.
 *
 * config.js сюда не входит: сервер сам разрешает его кэшировать на час
 * и даёт ETag, поэтому для него действуют обычные правила HTTP-кэша.
 * Прогнозы, координаты машин и остальные динамические ответы не входят.
 */
public final class WamHttpCachePolicy {

    /** Остановки и список маршрутов меняются редко. */
    public static final int STOPS_AND_ROUTES_SECONDS = 6 * 60 * 60;
    /** Геометрия конкретного маршрута ещё статичнее. */
    public static final int ROUTE_NODES_SECONDS = 24 * 60 * 60;

    private WamHttpCachePolicy() {
    }

    /**
     * Сколько секунд ответ адреса можно считать свежим.
     *
     * @return 0 — свой срок не задавать, использовать заголовки сервера
     *         (или не кэшировать вовсе).
     */
    public static int freshnessSeconds(String url) {
        if (url == null) {
            return 0;
        }
        String path = url.toLowerCase(Locale.ROOT);
        int hash = path.indexOf('#');
        if (hash >= 0) {
            path = path.substring(0, hash);
        }
        int query = path.indexOf('?');
        if (query >= 0) {
            path = path.substring(0, query);
        }
        if (path.endsWith("/getstations.php") || path.endsWith("/getroutes.php")) {
            return STOPS_AND_ROUTES_SECONDS;
        }
        if (path.endsWith("/getroutenodes.php")) {
            return ROUTE_NODES_SECONDS;
        }
        return 0;
    }
}
