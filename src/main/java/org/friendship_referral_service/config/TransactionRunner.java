package org.friendship_referral_service.config;

import java.util.function.Supplier;

public interface TransactionRunner {

    <T> T run(Supplier<T> action);
}
