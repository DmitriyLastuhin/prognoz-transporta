package com.noillicedert.bus_unofficial_client.utils;

/**
 * Проверяет значение столбца coords перед использованием.
 *
 * В базе координаты маршрута хранятся как JSON-массив точек. После старых
 * версий там могут остаться NULL, пустая строка или HTML-ответ сервера.
 */
public final class RouteCoords {
    private RouteCoords() {
    }

    /** Возвращает обрезанную строку, если это похоже на JSON-массив, иначе null. */
    public static String usable(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() < 2 || trimmed.charAt(0) != '[') {
            return null;
        }
        return trimmed;
    }
}
