package org.friendship_referral_service.config;

import java.util.function.Supplier;

import org.jdbi.v3.core.Jdbi;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class JdbiTransactionRunner implements TransactionRunner {

    private final Jdbi jdbi;

    @Override
    public <T> T run(Supplier<T> action) {
        return jdbi.inTransaction(handle -> action.get());
    }
}
