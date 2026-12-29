package com.noillicedert.bus_unofficial_client.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.EventListener;
import okhttp3.Request;
import okhttp3.Response;
import okio.Timeout;
import org.junit.Test;

public class WamHttpCancelTest {

    private static final class FakeCall implements Call {
        boolean canceled;

        @Override
        public Request request() {
            return null;
        }

        @Override
        public Response execute() throws IOException {
            return null;
        }

        @Override
        public void enqueue(Callback responseCallback) {
        }

        @Override
        public void cancel() {
            canceled = true;
        }

        @Override
        public boolean isCanceled() {
            return canceled;
        }

        @Override
        public boolean isExecuted() {
            return false;
        }

        @Override
        public Timeout timeout() {
            return new Timeout();
        }

        @Override
        public void addEventListener(EventListener eventListener) {
        }

        @Override
        public <T> T tag(kotlin.reflect.KClass<T> type) {
            return null;
        }

        @Override
        public <T> T tag(Class<? extends T> type) {
            return null;
        }

        @Override
        public <T> T tag(kotlin.reflect.KClass<T> type,
                         kotlin.jvm.functions.Function0<? extends T> compute) {
            return compute.invoke();
        }

        @Override
        public <T> T tag(Class<T> type,
                         kotlin.jvm.functions.Function0<? extends T> compute) {
            return compute.invoke();
        }

        @Override
        public Call clone() {
            return new FakeCall();
        }
    }

    @Test
    public void cancelAbortsAttachedCallAndBlocksNewOnes() {
        WamHttpCancel cancel = new WamHttpCancel();
        FakeCall first = new FakeCall();
        assertTrue(cancel.attach(first));
        assertFalse(first.canceled);

        cancel.cancel();
        assertTrue(cancel.isCancelled());
        assertTrue(first.canceled);

        FakeCall second = new FakeCall();
        assertFalse(cancel.attach(second));
        assertFalse(second.canceled);
    }

    @Test
    public void detachDoesNotForgetAnotherCall() {
        WamHttpCancel cancel = new WamHttpCancel();
        FakeCall first = new FakeCall();
        FakeCall second = new FakeCall();
        assertTrue(cancel.attach(first));
        cancel.detach(first);
        assertTrue(cancel.attach(second));
        cancel.cancel();
        assertTrue(second.canceled);
        assertFalse(first.canceled);
    }
}
