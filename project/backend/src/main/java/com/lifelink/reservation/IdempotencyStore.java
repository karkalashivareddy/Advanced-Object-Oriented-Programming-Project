package com.lifelink.reservation;

import java.util.function.Supplier;

public interface IdempotencyStore {
    <T> T execute(String scope, String key, String hash, Class<T> responseType, Supplier<T> work);
}
