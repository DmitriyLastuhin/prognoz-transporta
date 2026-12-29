package com.noillicedert.bus_unofficial_client.activities;

import android.content.Context;
import android.util.Log;
import com.noillicedert.bus_unofficial_client.entities.NewCity;
import com.noillicedert.bus_unofficial_client.entities.NewRoute;
import com.noillicedert.bus_unofficial_client.entities.TransportMarkerInfo;
import com.noillicedert.bus_unofficial_client.utils.HtmlHelper;
import com.noillicedert.bus_unofficial_client.utils.Storage;
import com.noillicedert.bus_unofficial_client.utils.WamHttpCancel;
import java.net.URL;
import java.net.UnknownHostException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.util.GeoPoint;

/**
 * Фоновая загрузка координат машин для карты маршрутов.
 *
 * Не удерживает Activity: город, маршруты, курс и время последнего запроса
 * передаются снимком. Курс и маркеры применяет Activity в главном потоке
 * после проверки поколения запроса.
 */
final class VehicleMarkersLoader {
    private static final String TAG = "VehicleMarkersLoader";
    private static final long CURSOR_WINDOW_MS = 180000L;

    private VehicleMarkersLoader() {
    }

    static final class Request {
        final Context appContext;
        final NewCity cityConfig;
        final ArrayList<NewRoute> routes;
        final int previousCurk;
        final long lastUpdateTimeMs;
        final WamHttpCancel cancel;

        Request(Context appContext, NewCity cityConfig, List<NewRoute> routes,
                int previousCurk, long lastUpdateTimeMs, WamHttpCancel cancel) {
            this.appContext = appContext;
            this.cityConfig = cityConfig;
            this.routes = new ArrayList<>(routes);
            this.previousCurk = previousCurk;
            this.lastUpdateTimeMs = lastUpdateTimeMs;
            this.cancel = cancel;
        }
    }

    static final class CursorState {
        final int cursor;
        final boolean staleReset;
        final boolean recreateView;

        CursorState(int cursor, boolean staleReset, boolean recreateView) {
            this.cursor = cursor;
            this.staleReset = staleReset;
            this.recreateView = recreateView;
        }
    }

    static final class Result {
        final ArrayList<TransportMarkerInfo> markers;
        final int nextCurk;
        final boolean staleReset;
        final boolean recreateView;
        final boolean noInternet;

        Result(ArrayList<TransportMarkerInfo> markers, int nextCurk,
                boolean staleReset, boolean recreateView, boolean noInternet) {
            this.markers = markers;
            this.nextCurk = nextCurk;
            this.staleReset = staleReset;
            this.recreateView = recreateView;
            this.noInternet = noInternet;
        }
    }

    static CursorState resolveCursor(int previousCurk, long lastUpdateTimeMs, long nowMs) {
        int cursor = previousCurk;
        boolean staleReset = false;
        if (lastUpdateTimeMs > 0L && nowMs - lastUpdateTimeMs > CURSOR_WINDOW_MS) {
            cursor = 0;
            staleReset = true;
        }
        return new CursorState(cursor, staleReset, cursor == 0);
    }

    static Result load(Request request) {
        long now = System.currentTimeMillis();
        CursorState state = resolveCursor(request.previousCurk,
                request.lastUpdateTimeMs, now);
        int nextCurk = state.cursor;
        boolean noInternet = false;
        ArrayList<TransportMarkerInfo> markers = new ArrayList<>();
        try {
            HashMap<String, NewRoute> byRoute = new HashMap<>(request.routes.size());
            HashMap<Integer, Integer> colorsByType = new HashMap<>();
            StringBuilder ids = new StringBuilder();
            for (NewRoute route : request.routes) {
                int type = route.getIntType();
                if (!colorsByType.containsKey(type)) {
                    colorsByType.put(type,
                            Storage.getTransportColor(request.appContext, type));
                }
                String key = route.getId() + "-" + route.getRouteId().getSimpleType();
                byRoute.put(key, route);
                ids.append(key).append(',');
            }
            ids.deleteCharAt(ids.length() - 1);
            JSONObject response = new JSONObject(HtmlHelper.getResponse(new URL(
                    request.cityConfig.getVehicleMarkersUrl(
                            ids.toString(), state.cursor)), false, request.cancel));
            nextCurk = response.getInt("maxk");
            JSONArray animations = response.getJSONArray("anims");
            SimpleDateFormat format = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.US);
            for (int i = 0; i < animations.length(); i++) {
                JSONObject item = animations.getJSONObject(i);
                String board = item.getString("gos_num");
                GeoPoint position = new GeoPoint(item.getInt("lat"), item.getInt("lon"));
                int direction = item.getInt("dir");
                Date lastTime = format.parse(item.getString("lasttime"));
                int routeId = item.getInt("rid");
                int routeIntType = Storage.getRouteIntType(item.getString("rtype"));
                String key = routeId + "-" + (routeIntType == 8 ? "1" : "0");
                String vehicleId = item.getString("id");
                NewRoute route = byRoute.get(key);
                markers.add(new TransportMarkerInfo(board, position, direction, route,
                        colorsByType.get(route.getIntType()), vehicleId, lastTime));
            }
        } catch (UnknownHostException error) {
            noInternet = true;
            Log.w(TAG, "vehicle markers unavailable", error);
        } catch (Exception error) {
            Log.e(TAG, "vehicle markers parse failed", error);
        }
        return new Result(markers, nextCurk, state.staleReset,
                state.recreateView, noInternet);
    }
}
