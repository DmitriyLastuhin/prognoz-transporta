package com.noillicedert.bus_unofficial_client.utils;

import android.util.Log;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.Call;

/**
 * Отмена фоновой HTTP-загрузки.
 *
 * Обычный {@code Future.cancel(true)} только прерывает поток: блокирующий
 * вызов OkHttp при этом продолжает ждать сеть до таймаута. Загрузка
 * создаёт эту ручку, передаёт её в {@link HtmlHelper}; отмена из главного
 * потока закрывает текущий вызов и запрещает следующие в той же загрузке.
 */
public final class WamHttpCancel {
    private final AtomicReference<Call> activeCall = new AtomicReference<>();
    private volatile boolean cancelled;

    public boolean isCancelled() {
        return cancelled;
    }

    /** Отменяет текущий запрос и все последующие запросы этой загрузки. */
    public void cancel() {
        cancelled = true;
        Call call = activeCall.get();
        if (call != null) {
            try {
                Log.i("WamHttpCancel", "abort in-flight request");
            } catch (Exception | LinkageError ignored) {
            }
            call.cancel();
        }
    }

    /**
     * Регистрирует вызов перед выполнением.
     *
     * @return false, если загрузка уже отменена и вызов запускать нельзя.
     */
    boolean attach(Call call) {
        if (cancelled) {
            return false;
        }
        activeCall.set(call);
        if (cancelled) {
            // Отмена пришла между проверкой и записью.
            call.cancel();
            return false;
        }
        return true;
    }

    void detach(Call call) {
        activeCall.compareAndSet(call, null);
    }
}
