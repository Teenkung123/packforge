package com.teenkung.packforge.paging.internal.mc26_3.atlas;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;

public final class LogicalPreparationsIndex<K, V> {

    private final Map<K, V> byIdentity = new IdentityHashMap<>();

    public synchronized void put(K preparations, V plan) {
        if (byIdentity.put(preparations, plan) != null) {
            throw new IllegalStateException("Preparation identity was indexed twice");
        }
    }

    public synchronized Optional<V> get(K preparations) {
        return Optional.ofNullable(byIdentity.get(preparations));
    }

    public synchronized int size() {
        return byIdentity.size();
    }

    public synchronized void clear() {
        byIdentity.clear();
    }
}
