package com.xsoftwareforge.xforgesql.provider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

class ObjectPromiseTest {

    @Test
    void deliversProvidedValue() throws InterruptedException {
        ObjectPromise<String> p = new ObjectPromise<>();
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<String> got = new AtomicReference<>("UNSET");
        p.subscribe(v -> { got.set(v); done.countDown(); });
        p.provide("hi");
        assertTrue(done.await(2, TimeUnit.SECONDS));
        assertEquals("hi", got.get());
    }

    @Test
    void deliversNullResult() throws InterruptedException {
        // Regression: a legitimately null result must still fire the callback;
        // the old polling loop waited on object == null and hung forever.
        ObjectPromise<String> p = new ObjectPromise<>();
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<String> got = new AtomicReference<>("UNSET");
        p.subscribe(v -> { got.set(v); done.countDown(); });
        p.provide(null);
        assertTrue(done.await(2, TimeUnit.SECONDS), "callback must fire even for a null result");
        assertNull(got.get());
    }

    @Test
    void deliversValueProvidedBeforeSubscribe() throws InterruptedException {
        ObjectPromise<String> p = new ObjectPromise<>();
        p.provide("early");
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<String> got = new AtomicReference<>();
        p.subscribe(v -> { got.set(v); done.countDown(); });
        assertTrue(done.await(2, TimeUnit.SECONDS));
        assertEquals("early", got.get());
    }

    @Test
    void cancelSuppressesCallback() throws InterruptedException {
        ObjectPromise<String> p = new ObjectPromise<>();
        CountDownLatch done = new CountDownLatch(1);
        p.subscribe(v -> done.countDown());
        p.cancel();
        assertFalse(done.await(300, TimeUnit.MILLISECONDS));
    }
}
