package com.noillicedert.bus_unofficial_client.activities;

import android.util.Log;
import com.noillicedert.bus_unofficial_client.entities.NewCity;
import com.noillicedert.bus_unofficial_client.entities.NewStop;
import com.noillicedert.bus_unofficial_client.utils.HtmlHelper;
import com.noillicedert.bus_unofficial_client.utils.WamHttpCancel;
import java.net.URL;
import java.util.TreeMap;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Загружает следующие остановки выбранного рейса для карты маршрута.
 *
 * Не удерживает Activity: в запросе только город и идентификаторы машины и
 * типа маршрута. Результат — упорядоченные по времени прибытия остановки либо
 * пустая карта, если ответ недоступен или не разобран.
 */
final class VehicleForecastLoader {
    private static final String TAG = "VehicleForecastLoader";

    private VehicleForecastLoader() {
    }

    static final class Request {
        final NewCity cityConfig;
        final String vehicleId;
        final String routeType;
        final WamHttpCancel cancel;

        Request(NewCity cityConfig, String vehicleId, String routeType, WamHttpCancel cancel) {
            this.cityConfig = cityConfig;
            this.vehicleId = vehicleId;
            this.routeType = routeType;
            this.cancel = cancel;
        }
    }

    static TreeMap<Integer, NewStop> load(Request request) {
        TreeMap<Integer, NewStop> stops = new TreeMap<>();
        try {
            JSONArray array = new JSONArray(HtmlHelper.getResponse(new URL(
                    request.cityConfig.getVehicleForecastUrl(
                            request.vehicleId, request.routeType)), false, request.cancel));
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                int arrivalSeconds = item.getInt("arrt");
                stops.put(arrivalSeconds, new NewStop(42, "А",
                        item.getString("stname"), item.getString("stdescr"),
                        Integer.parseInt(item.getString("lat0")),
                        Integer.parseInt(item.getString("lng0"))));
            }
        } catch (Exception error) {
            Log.w(TAG, "vehicle forecast unavailable", error);
        }
        return stops;
    }
}
