package com.noillicedert.bus_unofficial_client.activities;

import android.content.Context;
import android.util.Log;
import com.noillicedert.bus_unofficial_client.entities.NewCity;
import com.noillicedert.bus_unofficial_client.entities.NewRoute;
import com.noillicedert.bus_unofficial_client.entities.NewStop;
import com.noillicedert.bus_unofficial_client.entities.RoutesList;
import com.noillicedert.bus_unofficial_client.entities.Transport;
import com.noillicedert.bus_unofficial_client.utils.ForecastCache;
import com.noillicedert.bus_unofficial_client.utils.HtmlHelper;
import com.noillicedert.bus_unofficial_client.utils.Storage;
import com.noillicedert.bus_unofficial_client.utils.WamHttpCancel;
import com.noillicedert.bus_unofficial_client.utils.db.CityDatabaseHelper;
import java.io.IOException;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Чтение прогноза и координат машин в фоне.
 *
 * Экземпляр не хранит Activity: запрос содержит только application context,
 * снимок данных остановки и фильтр. Результат публикует Activity после
 * проверки поколения запроса. Это позволяет отменить загрузку при уходе с
 * экрана, не рисуя устаревший ответ и не удерживая уничтоженную Activity.
 */
final class ForecastLoader {
    private static final String TAG = "ForecastLoader";
    private static final long CACHE_MAX_AGE_MS = 5L * 60L * 1000L;

    private ForecastLoader() {
    }

    static final class Request {
        final Context appContext;
        final CityDatabaseHelper cityDB;
        final NewCity cityConfig;
        final NewStop stop;
        final RoutesList filter;
        final WamHttpCancel cancel;

        Request(Context appContext, CityDatabaseHelper cityDB, NewCity cityConfig,
                NewStop stop, RoutesList filter, WamHttpCancel cancel) {
            this.appContext = appContext;
            this.cityDB = cityDB;
            this.cityConfig = cityConfig;
            this.stop = stop;
            this.filter = filter;
            this.cancel = cancel;
        }
    }

    static final class Result {
        final ArrayList<ArrayList<Transport>> allForecast;
        final ArrayList<Transport> transportForMap;
        final boolean replaceTransportForMap;
        final boolean noInternet;
        final boolean loadFailed;
        final boolean fromCache;
        final boolean staleExpired;
        final long calendarTime;
        final long cacheTime;

        Result(ArrayList<ArrayList<Transport>> allForecast,
                ArrayList<Transport> transportForMap, boolean replaceTransportForMap,
                boolean noInternet, boolean loadFailed, boolean fromCache,
                boolean staleExpired, long calendarTime, long cacheTime) {
            this.allForecast = allForecast;
            this.transportForMap = transportForMap;
            this.replaceTransportForMap = replaceTransportForMap;
            this.noInternet = noInternet;
            this.loadFailed = loadFailed;
            this.fromCache = fromCache;
            this.staleExpired = staleExpired;
            this.calendarTime = calendarTime;
            this.cacheTime = cacheTime;
        }
    }

    static Result load(Request request) {
        boolean noInternet = false;
        boolean loadFailed = false;
        boolean fromCache = false;
        boolean staleExpired = false;
        boolean replaceTransportForMap = false;
        long cacheTime = 0L;
        long calendarTime = System.currentTimeMillis();
        long deadlineNanos = HtmlHelper.newNetworkDeadlineNanos();
        ArrayList<Transport> transportForMap = new ArrayList<>();
        TreeMap<String, ArrayList<Transport>> grouped = new TreeMap<>();
        try {
            String response;
            try {
                response = HtmlHelper.getResponse(new URL(
                        request.cityConfig.getStationForecastUrl(request.stop.getStopId())),
                        false, request.cancel, deadlineNanos);
                if (response == null || response.trim().length() == 0) {
                    throw new IOException("empty forecast response");
                }
            } catch (Exception networkError) {
                ForecastCache.Entry cached = ForecastCache.load(request.appContext,
                        request.cityConfig.getId(), request.stop.getStopId());
                if (cached == null) {
                    if (networkError instanceof UnknownHostException) {
                        noInternet = true;
                    } else {
                        loadFailed = true;
                    }
                    Log.w(TAG, "forecast unavailable and no cache", networkError);
                    return new Result(new ArrayList<>(), transportForMap, false,
                            noInternet, loadFailed, false, false, calendarTime, cacheTime);
                }
                response = cached.body;
                cacheTime = cached.savedAt;
                noInternet = true;
                calendarTime = cached.savedAt;
                if (System.currentTimeMillis() - cached.savedAt > CACHE_MAX_AGE_MS) {
                    staleExpired = true;
                    return new Result(new ArrayList<>(), transportForMap, false,
                            noInternet, loadFailed, false, true, calendarTime, cacheTime);
                }
                fromCache = true;
            }
            if (fromCache) {
                calendarTime = cacheTime;
            } else {
                calendarTime = System.currentTimeMillis();
                ForecastCache.save(request.appContext, request.cityConfig.getId(),
                        request.stop.getStopId(), response);
            }

            HashSet<Integer> routeIds = new HashSet<>();
            JSONArray forecast = new JSONArray(response);
            HashMap<String, Transport> byVehicle = new HashMap<>();
            for (int i = 0; i < forecast.length(); i++) {
                JSONObject item = forecast.getJSONObject(i);
                int arrt = item.getInt("arrt");
                String lastStop = item.getString("lastst");
                int routeId = item.getInt("rid");
                routeIds.add(routeId);
                String vehicleId = item.getString("vehid");
                String routeType = item.getString("rtype");
                NewRoute route = request.cityDB.getRoute(routeId, routeType);
                Transport transport = new Transport(arrt, route, vehicleId, lastStop,
                        Storage.getTransportColor(request.appContext, routeType));
                String direction = item.optString("where", "").trim();
                if (direction.length() == 0 && route != null) {
                    NewStop lastStation = request.cityDB.getLastStation(route);
                    if (lastStation != null && lastStation.getName() != null) {
                        String last = lastStation.getName().trim();
                        if (last.length() > 0 && (request.stop == null
                                || !last.equals(request.stop.getName()))) {
                            direction = last;
                        }
                    }
                }
                transport.addDirection(direction);
                if (arrt <= 30 && request.stop != null) {
                    transport.stop = request.stop.getName();
                }
                byVehicle.put(vehicleId, transport);
            }
            Iterator<NewRoute> routeIterator = request.cityDB
                    .getMergedRoutesListForStop(request.stop.getStopId()).getRoutes().iterator();
            while (routeIterator.hasNext()) {
                routeIds.add(routeIterator.next().getId());
            }
            ArrayList<Transport> onMap = new ArrayList<>();
            try {
                if (routeIds.size() > 0) {
                    StringBuilder ids = new StringBuilder();
                    for (Integer routeId : routeIds) {
                        ids.append(routeId).append('-')
                                .append(request.stop.getStopId().getType()).append(',');
                    }
                    JSONObject markers = new JSONObject(HtmlHelper.getResponse(new URL(
                            request.cityConfig.getVehicleMarkersUrl(
                                    ids.substring(0, ids.length() - 1))),
                            false, request.cancel, deadlineNanos));
                    if (markers.has("anims")) {
                        JSONArray animations = markers.getJSONArray("anims");
                        for (int i = 0; i < animations.length(); i++) {
                            JSONObject item = animations.getJSONObject(i);
                            String id = item.getString("id");
                            int lon = item.getInt("lon");
                            int lat = item.getInt("lat");
                            int routeId = item.getInt("rid");
                            String board = item.getString("gos_num");
                            String routeType = item.getString("rtype");
                            int dir = item.getInt("dir");
                            if (byVehicle.containsKey(id)) {
                                Transport transport = byVehicle.get(id);
                                transport.addGosNum(board);
                                transport.addCoords(lon, lat);
                                transport.addDirectory(dir);
                                onMap.add(transport);
                            } else {
                                Transport transport = new Transport(
                                        request.cityDB.getRoute(routeId, routeType),
                                        lon, lat, board);
                                transport.vehicleId = id;
                                transport.addDirectory(dir);
                                onMap.add(transport);
                            }
                        }
                    }
                }
            } catch (Exception markerError) {
                Log.w(TAG, "vehicle markers unavailable; showing forecast without them", markerError);
            }
            transportForMap = onMap;
            replaceTransportForMap = true;
            ArrayList<Transport> sorted = new ArrayList<>(byVehicle.values());
            Collections.sort(sorted, new Comparator<Transport>() {
                @Override
                public int compare(Transport first, Transport second) {
                    return Integer.compare(first.getTime(), second.getTime());
                }
            });
            for (Transport transport : sorted) {
                String key = transport.getUniqStr();
                ArrayList<Transport> group = grouped.get(key);
                if (group == null) {
                    group = new ArrayList<>();
                    grouped.put(key, group);
                }
                group.add(transport);
            }
        } catch (Exception error) {
            Log.e(TAG, "forecast load failed", error);
            loadFailed = true;
        }
        return new Result(orderGroups(grouped, request.filter), transportForMap,
                replaceTransportForMap, noInternet, loadFailed, fromCache,
                staleExpired, calendarTime, cacheTime);
    }

    /**
     * Сортирует машины по времени и объединяет рейсы одного маршрута.
     * Выбранный список маршрутов идёт первым, как и до выноса загрузки.
     */
    private static ArrayList<ArrayList<Transport>> orderGroups(
            TreeMap<String, ArrayList<Transport>> grouped, RoutesList filter) {
        TreeSet<ArrayList<Transport>> sorted = new TreeSet<>(new GroupComparator(filter));
        sorted.addAll(grouped.values());
        return new ArrayList<>(sorted);
    }

    static ArrayList<ArrayList<Transport>> groupForecast(
            List<Transport> transports, RoutesList filter) {
        ArrayList<Transport> sorted = new ArrayList<>(transports);
        Collections.sort(sorted, new Comparator<Transport>() {
            @Override
            public int compare(Transport first, Transport second) {
                return Integer.compare(first.getTime(), second.getTime());
            }
        });
        TreeMap<String, ArrayList<Transport>> grouped = new TreeMap<>();
        for (Transport transport : sorted) {
            String key = transport.getUniqStr();
            ArrayList<Transport> group = grouped.get(key);
            if (group == null) {
                group = new ArrayList<>();
                grouped.put(key, group);
            }
            group.add(transport);
        }
        return orderGroups(grouped, filter);
    }

    private static final class GroupComparator implements Comparator<ArrayList<Transport>> {
        private final RoutesList filter;

        GroupComparator(RoutesList filter) {
            this.filter = filter;
        }

        @Override
        public int compare(ArrayList<Transport> first, ArrayList<Transport> second) {
            if (filter != null) {
                boolean firstPreferred = containsRoute(filter, first);
                boolean secondPreferred = containsRoute(filter, second);
                if (firstPreferred && secondPreferred) {
                    return compareTime(first, second);
                }
                if (firstPreferred) {
                    return -1;
                }
                if (secondPreferred) {
                    return 1;
                }
            }
            return compareTime(first, second);
        }

        private int compareTime(ArrayList<Transport> first, ArrayList<Transport> second) {
            int firstTime = first.get(0).getTime();
            int secondTime = second.get(0).getTime();
            if (firstTime == secondTime) {
                firstTime--;
            }
            return Integer.compare(firstTime, secondTime);
        }

        private boolean containsRoute(RoutesList list, ArrayList<Transport> group) {
            Transport transport = group.get(0);
            for (NewRoute route : list) {
                if (route.getNum().equals(transport.route.getNum())
                        && route.getType().equals(transport.route.getType())) {
                    return true;
                }
            }
            return false;
        }
    }
}
