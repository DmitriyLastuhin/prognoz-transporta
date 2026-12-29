package com.noillicedert.bus_unofficial_client;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.location.Location;
import android.location.LocationManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;

/**
 * Один одноразовый запрос текущего местоположения для карт.
 *
 * Возвращает один из явных результатов: успех, нет разрешения, служба
 * геолокации выключена, координат нет, таймаут или ошибка. Запрос привязан
 * к Activity: отменяется на экране и не обращается к UI после onDestroy.
 */
public final class WamLocationOnce {
    public static final int RESULT_SUCCESS = 0;
    public static final int RESULT_PERMISSION = 1;
    public static final int RESULT_DISABLED = 2;
    public static final int RESULT_NO_LOCATION = 3;
    public static final int RESULT_TIMEOUT = 4;
    public static final int RESULT_ERROR = 5;

    private static final String TAG = "WamLocationOnce";
    private static final long TIMEOUT_MS = 12000L;

    public interface Listener {
        void onLocationResult(int result, Location location);
    }

    private final Activity activity;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeoutRunnable = new Runnable() {
        @Override
        public void run() {
            finish(RESULT_TIMEOUT, null);
        }
    };
    private FusedLocationProviderClient client;
    private LocationCallback locationCallback;
    private Listener listener;
    private boolean waiting;
    private int generation;

    public WamLocationOnce(Activity activity) {
        this.activity = activity;
    }

    @SuppressLint("MissingPermission")
    public void start(final Listener callback) {
        cancel();
        listener = callback;
        waiting = true;
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) {
            waiting = false;
            listener = null;
            return;
        }
        if (!WamPermissions.hasLocation(activity)) {
            finish(RESULT_PERMISSION, null);
            return;
        }
        LocationManager manager = (LocationManager) activity.getSystemService(Context.LOCATION_SERVICE);
        if (manager == null || !manager.isLocationEnabled()) {
            finish(RESULT_DISABLED, null);
            return;
        }
        final int requestGeneration = ++generation;
        final FusedLocationProviderClient fusedClient =
                LocationServices.getFusedLocationProviderClient(activity);
        LocationRequest request = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000L)
                .setMaxUpdates(1)
                .setWaitForAccurateLocation(false)
                .setDurationMillis(TIMEOUT_MS)
                .build();
        final LocationCallback locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(LocationResult result) {
                if (requestGeneration != generation) {
                    return;
                }
                Location location = result == null ? null : result.getLastLocation();
                finish(location == null ? RESULT_NO_LOCATION : RESULT_SUCCESS, location);
            }
        };
        client = fusedClient;
        this.locationCallback = locationCallback;
        handler.postDelayed(timeoutRunnable, TIMEOUT_MS);
        try {
            fusedClient.requestLocationUpdates(request, locationCallback, Looper.getMainLooper());
        } catch (Exception error) {
            Log.w(TAG, "location request failed", error);
            finish(error instanceof SecurityException ? RESULT_PERMISSION : RESULT_ERROR, null);
        }
    }

    public void cancel() {
        generation++;
        waiting = false;
        listener = null;
        handler.removeCallbacks(timeoutRunnable);
        removeUpdates();
    }

    private void finish(int result, Location location) {
        if (!waiting) {
            return;
        }
        waiting = false;
        generation++;
        handler.removeCallbacks(timeoutRunnable);
        removeUpdates();
        Listener callback = listener;
        listener = null;
        if (callback != null) {
            Log.i(TAG, "location result " + result);
            callback.onLocationResult(result, location);
        }
    }

    private void removeUpdates() {
        FusedLocationProviderClient runningClient = client;
        LocationCallback runningCallback = locationCallback;
        client = null;
        locationCallback = null;
        if (runningClient != null && runningCallback != null) {
            runningClient.removeLocationUpdates(runningCallback);
        }
    }

    public static String message(int result) {
        switch (result) {
            case RESULT_PERMISSION:
                return "Нет доступа к местоположению";
            case RESULT_DISABLED:
                return "Служба геолокации выключена. Включите её и попробуйте снова.";
            case RESULT_NO_LOCATION:
                return "Не удалось определить местоположение. Попробуйте ещё раз.";
            case RESULT_TIMEOUT:
                return "Не удалось определить местоположение: время ожидания истекло.";
            default:
                return "Не удалось определить местоположение";
        }
    }
}
