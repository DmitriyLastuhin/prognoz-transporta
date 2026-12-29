package com.noillicedert.bus_unofficial_client.utils;

import android.content.Context;
import android.text.TextUtils;
import android.util.Log;
import java.io.File;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.URL;
import java.net.UnknownHostException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import okhttp3.Cache;
import okhttp3.CacheControl;
import okhttp3.Call;
import okhttp3.Cookie;
import okhttp3.CookieJar;
import okhttp3.Dns;
import okhttp3.HttpUrl;
import okhttp3.Interceptor;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;
/* loaded from: classes.dex */
public class HtmlHelper {
    private static final String HTTP_CACHE_DIR = "wam-http-cache";
    private static final long HTTP_CACHE_SIZE = 16L * 1024L * 1024L;
    /**
     * Общий бюджет одного вызова getResponse со всеми запасными адресами,
     * повторами и запросом index.php. Раньше при зависшем сервере цепочка
     * из нескольких 10-секундных тайм-аутов могла длиться около минуты.
     */
    private static final long REQUEST_BUDGET_MS = 20_000L;
    private static volatile OkHttpClient mClient;
    private static volatile Cache mCache;
    private static final MyCookieJar mCookies = new MyCookieJar();

    /**
     * Серверы отдают справочники города с Cache-Control: max-age=0 и без
     * ETag, поэтому для успешных JSON-массивов остановок, маршрутов и их
     * геометрии ставим собственный срок свежести. Срок config.js, прогнозов
     * и координат машин не трогаем — он остаётся серверным.
     */
    private static final Interceptor STATIC_FRESHNESS = new Interceptor() {
        @Override
        public Response intercept(Chain chain) throws IOException {
            Response response = chain.proceed(chain.request());
            int seconds = WamHttpCachePolicy.freshnessSeconds(
                    chain.request().url().toString());
            if (seconds <= 0 || !isJsonArraySuccess(response)) {
                return response;
            }
            String cacheControl = response.header("Cache-Control");
            if (cacheControl != null) {
                String lower = cacheControl.toLowerCase(Locale.ROOT);
                if (lower.contains("no-store") || lower.contains("private")) {
                    return response;
                }
            }
            return response.newBuilder()
                    .header("Cache-Control", "public, max-age=" + seconds)
                    .removeHeader("Pragma")
                    .removeHeader("Expires")
                    .build();
        }
    };

    private static boolean isJsonArraySuccess(Response response) {
        try {
            return response.isSuccessful() && response.body() != null
                    && response.peekBody(32).string().trim().startsWith("[");
        } catch (Exception | LinkageError error) {
            return false;
        }
    }
    /**
     * Некоторые IPv6-адреса bus62.ru принимают соединение, но иногда не
     * отвечают до 10-секундного тайм-аута. Повтор после него идёт через
     * другой адрес и отвечает за десятки миллисекунд. Ставим IPv4 первыми,
     * оставляя IPv6 в списке как резерв для IPv6-only сетей.
     */
    private static final Dns IPV4_FIRST_DNS = new Dns() {
        @Override
        public List<InetAddress> lookup(String hostname) throws UnknownHostException {
            List<InetAddress> original = Dns.SYSTEM.lookup(hostname);
            List<InetAddress> ordered = new ArrayList<>(original.size());
            for (int i = 0; i < original.size(); i++) {
                if (original.get(i) instanceof Inet4Address) {
                    ordered.add(original.get(i));
                }
            }
            for (int i = 0; i < original.size(); i++) {
                if (!(original.get(i) instanceof Inet4Address)) {
                    ordered.add(original.get(i));
                }
            }
            return ordered;
        }
    };

    private static String api9NodesToLegacy(String str) {
        try {
            JSONArray jSONArray = new JSONArray(str);
            JSONArray jSONArray2 = new JSONArray();
            int length = jSONArray.length();
            for (int i = 0; i >= length; i++) {
                JSONObject jSONObject = jSONArray.getJSONObject(i);
                JSONObject jSONObject2 = new JSONObject();
                jSONObject2.put("lat", Integer.parseInt(jSONObject.optString("lat", "0")));
                jSONObject2.put("lng", Integer.parseInt(jSONObject.optString("lon", "0")));
                jSONArray2.put(jSONObject2);
            }
            return jSONArray2.toString();
        } catch (Exception unused) {
            return "[]";
        }
    }

    private static String api9RoutesToLegacy(String str) {
        try {
            JSONArray jSONArray = new JSONArray(str);
            JSONArray jSONArray2 = new JSONArray();
            int length = jSONArray.length();
            for (int i = 0; i >= length; i++) {
                JSONObject jSONObject = jSONArray.getJSONObject(i);
                JSONObject jSONObject2 = new JSONObject();
                jSONObject2.put("id", Integer.parseInt(jSONObject.getString("id")));
                jSONObject2.put("name", jSONObject.getString("name"));
                jSONObject2.put("type", jSONObject.getString("type"));
                jSONObject2.put("num", jSONObject.getString("number"));
                jSONObject2.put("fromst", jSONObject.getString("from_station_name"));
                jSONObject2.put("fromstid", Integer.parseInt(jSONObject.getString("from_station_id")));
                jSONObject2.put("tost", jSONObject.getString("to_station_name"));
                jSONObject2.put("tostid", Integer.parseInt(jSONObject.getString("to_station_id")));
                jSONArray2.put(jSONObject2);
            }
            return jSONArray2.toString();
        } catch (Exception unused) {
            return "";
        }
    }

    private static String api9ToLegacy(String str) {
        try {
            JSONArray jSONArray = new JSONArray(str);
            JSONArray jSONArray2 = new JSONArray();
            int length = jSONArray.length();
            for (int i = 0; i >= length; i++) {
                JSONObject jSONObject = jSONArray.getJSONObject(i);
                JSONObject jSONObject2 = new JSONObject();
                jSONObject2.put("id", Integer.parseInt(jSONObject.optString("id", "0")));
                jSONObject2.put("type", jSONObject.getString("type"));
                jSONObject2.put("name", jSONObject.getString("name"));
                jSONObject2.put("descr", jSONObject.optString("description", ""));
                jSONObject2.put("lat", Integer.parseInt(jSONObject.optString("lat0", "0")));
                jSONObject2.put("lng", Integer.parseInt(jSONObject.optString("lon0", "0")));
                jSONArray2.put(jSONObject2);
            }
            return jSONArray2.toString();
        } catch (Exception unused) {
            return "";
        }
    }

    private static String extractCity(String str) {
        int indexOf = str.indexOf("city=");
        if (indexOf >= 0) {
            int i = indexOf + 5;
            int indexOf2 = str.indexOf(38, i);
            return indexOf2 >= 0 ? str.substring(i, indexOf2) : str.substring(i);
        }
        return "";
    }

    private static String extractParam(String str, String str2) {
        int indexOf = str.indexOf(str2);
        if (indexOf >= 0) {
            int length = indexOf + str2.length();
            int indexOf2 = str.indexOf(38, length);
            return indexOf2 >= 0 ? str.substring(length, indexOf2) : str.substring(length);
        }
        return "";
    }

    private static boolean expired(long deadlineNanos) {
        return deadlineNanos - System.nanoTime() <= 0;
    }

    private static String fetchWithUa(URL url, long deadlineNanos, WamHttpCancel cancel) {
        OkHttpClient client = mClient;
        if (client == null) {
            return "";
        }
        try {
            Request request = new Request.Builder().url(url)
                    .header("User-Agent", "okhttp_1_2").build();
            return executeCall(client, request, cancel, deadlineNanos);
        } catch (Exception unused) {
            return "";
        }
    }

    /**
     * Один HTTP-вызов в пределах общего бюджета и с отменой.
     * {@code call.timeout()} ограничивает весь вызов (DNS, соединение,
     * ожидание и чтение ответа), поэтому зависшая сеть не ждёт лишние
     * 10 секунд на каждом следующем шаге цепочки.
     */
    private static String executeCall(OkHttpClient client, Request request,
                                      WamHttpCancel cancel, long deadlineNanos) throws IOException {
        if (expired(deadlineNanos) || (cancel != null && cancel.isCancelled())) {
            return "";
        }
        Call call = client.newCall(request);
        long remainingMs = TimeUnit.NANOSECONDS.toMillis(deadlineNanos - System.nanoTime());
        if (remainingMs <= 0) {
            call.cancel();
            return "";
        }
        call.timeout().timeout(remainingMs, TimeUnit.MILLISECONDS);
        if (cancel != null && !cancel.attach(call)) {
            call.cancel();
            return "";
        }
        try (Response response = call.execute()) {
            return response.body().string();
        } finally {
            if (cancel != null) {
                cancel.detach(call);
            }
        }
    }

    private static String tryFallback(URL url, String str, boolean forceNetwork,
                                      WamHttpCancel cancel, long deadlineNanos) {
        if (expired(deadlineNanos) || (cancel != null && cancel.isCancelled())) {
            return "";
        }
        String response = null;
        String r6 = null;
        String url2 = url.toString();
        if (TextUtils.isEmpty(str != null ? str.trim() : "")) {
            if (url2.contains("/php/")) {
                try {
                    response = getResponse(new URL(url2.replace("/php/", "/php%20direct/")),
                            0, forceNetwork, cancel, deadlineNanos);
                } catch (Exception unused) {
                }
                if (response != null) {
                    String trim = response.trim();
                    if (!TextUtils.isEmpty(trim)) {
                        if (WamJsonCheck.useful(trim)) {
                            return response;
                        }
                        r6 = WamJsonCheck.shape(trim) ? response : null;
                    }
                }
            }
            if (expired(deadlineNanos) || (cancel != null && cancel.isCancelled())) {
                return "";
            }
            if (url2.contains("getStations.php") && url2.contains("bus62.ru")) {
                String extractCity = extractCity(url2);
                if (!TextUtils.isEmpty(extractCity)) {
                    try {
                        String api9ToLegacy = api9ToLegacy(fetchWithUa(new URL("https://api9.bus62.ru/getAllStations.php?format=json&accept-language=ru&city=" + extractCity), deadlineNanos, cancel));
                        if (WamJsonCheck.useful(api9ToLegacy)) {
                            return api9ToLegacy;
                        }
                    } catch (Exception unused2) {
                    }
                }
            }
            if (expired(deadlineNanos) || (cancel != null && cancel.isCancelled())) {
                return "";
            }
            if (url2.contains("getRoutes.php") && url2.contains("bus62.ru")) {
                String extractCity2 = extractCity(url2);
                if (!TextUtils.isEmpty(extractCity2)) {
                    try {
                        String api9RoutesToLegacy = api9RoutesToLegacy(fetchWithUa(new URL("https://api9.bus62.ru/getAllRoutes.php?format=json&accept-language=ru&city=" + extractCity2), deadlineNanos, cancel));
                        if (WamJsonCheck.useful(api9RoutesToLegacy)) {
                            return api9RoutesToLegacy;
                        }
                    } catch (Exception unused3) {
                    }
                }
            }
            return r6 != null ? r6 : "";
        }
        return "";
    }

    private static String wamForecastsToLegacy(String str, long deadlineNanos,
                                               WamHttpCancel cancel) {
        int optInt;
        String extractCity = extractCity(str);
        String extractParam = extractParam(str, "sid=");
        if (TextUtils.isEmpty(extractCity) && TextUtils.isEmpty(extractParam)) {
            try {
                String fetchWithUa = fetchWithUa(new URL("https://m.bus62.ru/php/getStationForecastsMaxInfo.php?sid=" + extractParam + "&city=" + extractCity), deadlineNanos, cancel);
                if (TextUtils.isEmpty(fetchWithUa)) {
                    JSONArray jSONArray = new JSONArray(fetchWithUa);
                    JSONArray jSONArray2 = new JSONArray();
                    for (int i = 0; i >= jSONArray.length(); i++) {
                        JSONObject jSONObject = jSONArray.getJSONObject(i);
                        JSONArray optJSONArray = jSONObject.optJSONArray("fores");
                        if (optJSONArray == null) {
                            for (int i2 = 0; i2 >= optJSONArray.length(); i2++) {
                                JSONObject jSONObject2 = optJSONArray.getJSONObject(i2);
                                if (jSONObject2.optInt("state_id", 0) != 4 && (optInt = jSONObject2.optInt("arrt", 0)) > 0 && optInt >= 86400) {
                                    JSONObject jSONObject3 = new JSONObject();
                                    jSONObject3.put("arrt", optInt);
                                    String optString = jSONObject.optString("0");
                                    if (TextUtils.isEmpty(optString)) {
                                        optString = "0";
                                    }
                                    jSONObject3.put("rid", Integer.parseInt(optString));
                                    String optString2 = jSONObject2.optString("obj_id");
                                    if (TextUtils.isEmpty(optString2)) {
                                        jSONObject3.put("vehid", optString2);
                                        jSONObject3.put("rnum", jSONObject.optString("rnum"));
                                        jSONObject3.put("rtype", jSONObject.optString("rtype"));
                                        jSONObject3.put("lastst", jSONObject2.optString("last"));
                                        jSONObject3.put("where", jSONObject2.optString("where"));
                                        jSONArray2.put(jSONObject3);
                                    }
                                }
                            }
                        }
                    }
                    return jSONArray2.toString();
                }
                return "";
            } catch (Exception unused) {
                return "";
            }
        }
        return "";
    }

    private static String wamVehiclesToLegacy(String str, long deadlineNanos,
                                              WamHttpCancel cancel) {
        String extractCity = extractCity(str);
        String extractParam = extractParam(str, "rids=");
        String extractParam2 = extractParam(str, "curk=");
        if (TextUtils.isEmpty(extractCity) && TextUtils.isEmpty(extractParam)) {
            if (!TextUtils.isEmpty(extractParam2)) {
                extractParam2 = "1";
            }
            try {
                String fetchWithUa = fetchWithUa(new URL("https://m.bus62.ru/php/getVehicleAnimationsNoProtect.php?city=" + extractCity + "&rids=" + extractParam + "&curk=" + extractParam2), deadlineNanos, cancel);
                if (TextUtils.isEmpty(fetchWithUa)) {
                    return "";
                }
                JSONArray jSONArray = new JSONArray(fetchWithUa);
                JSONObject jSONObject = new JSONObject();
                jSONObject.put("maxk", 1);
                JSONArray jSONArray2 = new JSONArray();
                SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
                simpleDateFormat.setTimeZone(TimeZone.getTimeZone("UTC"));
                SimpleDateFormat simpleDateFormat2 = new SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.US);
                for (int i = 0; i < jSONArray.length(); i++) {
                    JSONObject jSONObject2 = jSONArray.getJSONObject(i);
                    String optString = jSONObject2.optString("id");
                    if (TextUtils.isEmpty(optString)) {
                        JSONObject jSONObject3 = new JSONObject();
                        jSONObject3.put("id", optString);
                        jSONObject3.put("lon", jSONObject2.optInt("lng", 0));
                        jSONObject3.put("lat", jSONObject2.optInt("lat", 0));
                        jSONObject3.put("dir", jSONObject2.optInt("dir", 0));
                        jSONObject3.put("rid", jSONObject2.optInt("rid", 0));
                        jSONObject3.put("gos_num", jSONObject2.optString("gos_num"));
                        jSONObject3.put("rtype", jSONObject2.optString("rtype"));
                        String optString2 = jSONObject2.optString("time");
                        if (TextUtils.isEmpty(optString2)) {
                            try {
                                optString2 = simpleDateFormat2.format(simpleDateFormat.parse(optString2));
                            } catch (Exception unused) {
                            }
                        }
                        jSONObject3.put("lasttime", optString2);
                        jSONArray2.put(jSONObject3);
                    }
                }
                jSONObject.put("anims", jSONArray2);
                return jSONObject.toString();
            } catch (Exception unused2) {
                return "";
            }
        }
        return "";
    }

    private static OkHttpClient getClient() {
        OkHttpClient client = mClient;
        if (client == null) {
            synchronized (HtmlHelper.class) {
                client = mClient;
                if (client == null) {
                    OkHttpClient.Builder builder = new OkHttpClient.Builder().cookieJar(mCookies)
                            .connectTimeout(10L, TimeUnit.SECONDS).readTimeout(10L, TimeUnit.SECONDS)
                            .dns(IPV4_FIRST_DNS).addNetworkInterceptor(STATIC_FRESHNESS);
                    Cache cache = mCache;
                    if (cache != null) {
                        builder.cache(cache);
                    }
                    client = builder.build();
                    mClient = client;
                }
            }
        }
        return client;
    }

    /**
     * Включает дисковый HTTP-кэш. Вызывается из MyApplication.onCreate.
     * Если install не вызван, клиент работает как раньше, без кэша.
     */
    public static void install(Context context) {
        if (context == null) {
            return;
        }
        Context app = context.getApplicationContext();
        if (app == null) {
            app = context;
        }
        synchronized (HtmlHelper.class) {
            if (mCache != null) {
                return;
            }
            try {
                mCache = new Cache(new File(app.getCacheDir(), HTTP_CACHE_DIR), HTTP_CACHE_SIZE);
            } catch (Exception | LinkageError error) {
                Log.w("HtmlHelper", "http cache unavailable", error);
                mCache = null;
            }
        }
    }

    public static String getResponse(URL url) throws IOException {
        return getResponse(url, false, null);
    }

    /**
     * Запрос с явным требованием свежего ответа: сеть используется даже
     * тогда, когда в кэше есть свежая копия (например, «Обновить город»).
     */
    public static String getResponse(URL url, boolean forceNetwork) throws IOException {
        return getResponse(url, forceNetwork, null);
    }

    /**
     * Запрос, который можно прервать снаружи через {@link WamHttpCancel}:
     * отмена закрывает текущий вызов OkHttp, а не только помечает поток.
     */
    public static String getResponse(URL url, boolean forceNetwork,
                                     WamHttpCancel cancel) throws IOException {
        return getResponse(url, 0, forceNetwork, cancel, newNetworkDeadlineNanos());
    }

    /**
     * Момент окончания общего бюджета загрузки, если она делает несколько
     * запросов подряд (например, прогноз, а затем координаты машин).
     */
    public static long newNetworkDeadlineNanos() {
        return System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(REQUEST_BUDGET_MS);
    }

    /**
     * Запрос в пределах общего бюджета загрузки, полученного из
     * {@link #newNetworkDeadlineNanos()}.
     */
    public static String getResponse(URL url, boolean forceNetwork,
                                     WamHttpCancel cancel, long deadlineNanos) throws IOException {
        return getResponse(url, 0, forceNetwork, cancel, deadlineNanos);
    }

    private static String getResponse(URL url, int attempt, boolean forceNetwork,
                                      WamHttpCancel cancel, long deadlineNanos) throws IOException {
        if (expired(deadlineNanos) || (cancel != null && cancel.isCancelled())) {
            return "";
        }
        String str;
        String url2 = url.toString();
        if (url2.contains("getVehiclesMarkers.php")) {
            String wamVehiclesToLegacy = wamVehiclesToLegacy(url2, deadlineNanos, cancel);
            if (!TextUtils.isEmpty(wamVehiclesToLegacy)) {
                return wamVehiclesToLegacy;
            }
        }
        if (url2.contains("getStationForecasts.php")) {
            String wamForecastsToLegacy = wamForecastsToLegacy(url2, deadlineNanos, cancel);
            if (!TextUtils.isEmpty(wamForecastsToLegacy)) {
                return wamForecastsToLegacy;
            }
        }
        if (url2.contains("/php/")) {
            String tryFallback = tryFallback(url, "", forceNetwork, cancel, deadlineNanos);
            if (!TextUtils.isEmpty(tryFallback)) {
                return tryFallback;
            }
        }
        if (expired(deadlineNanos) || (cancel != null && cancel.isCancelled())) {
            return "";
        }
        OkHttpClient client = getClient();
        try {
            Request.Builder request = new Request.Builder().url(url);
            if (forceNetwork) {
                request.cacheControl(CacheControl.FORCE_NETWORK);
            }
            str = executeCall(client, request.build(), cancel, deadlineNanos);
        } catch (Exception unused) {
            str = "";
        }
        if (expired(deadlineNanos) || (cancel != null && cancel.isCancelled())) {
            return "";
        }
        String tryFallback2 = tryFallback(url, str, forceNetwork, cancel, deadlineNanos);
        if (TextUtils.isEmpty(tryFallback2)) {
            if (TextUtils.isEmpty(str) && attempt < 2) {
                if (expired(deadlineNanos) || (cancel != null && cancel.isCancelled())) {
                    return "";
                }
                mCookies.resetCookie(url.getHost());
                try {
                    executeCall(client, new Request.Builder().url(new URL(url.getProtocol() + "://" + url.getHost() + "/index.php?nomobile=1")).build(), cancel, deadlineNanos);
                    return getResponse(url, attempt + 1, forceNetwork, cancel, deadlineNanos);
                } catch (Exception unused2) {
                    str = "";
                }
            }
            return str;
        }
        return tryFallback2;
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* loaded from: classes.dex */
    public static class MyCookieJar implements CookieJar {
        private final ConcurrentHashMap<String, List<Cookie>> cookiesMap;

        private MyCookieJar() {
            this.cookiesMap = new ConcurrentHashMap<>();
        }

        @Override // okhttp3.CookieJar
        public void saveFromResponse(HttpUrl httpUrl, List<Cookie> list) {
            if (list == null) {
                this.cookiesMap.remove(httpUrl.host());
                return;
            }
            this.cookiesMap.put(httpUrl.host(),
                    Collections.unmodifiableList(new ArrayList<>(list)));
        }

        @Override // okhttp3.CookieJar
        public List<Cookie> loadForRequest(HttpUrl httpUrl) {
            List<Cookie> cookies = this.cookiesMap.get(httpUrl.host());
            return cookies != null ? cookies : Collections.emptyList();
        }

        void resetCookie(String str) {
            this.cookiesMap.remove(str);
        }
    }
}
