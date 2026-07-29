package com.javatodev.finance.configuration.filter;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ApiRequestContextHolderTest {

    @AfterEach
    void tearDown() {
        ApiRequestContextHolder.clearContext();
    }

    @Test
    void getContextLazilyCreatesAndReusesSameInstance() {
        ApiRequestContext first = ApiRequestContextHolder.getContext();
        ApiRequestContext second = ApiRequestContextHolder.getContext();

        assertNotNull(first);
        assertSame(first, second);
        assertNull(first.getAuthId());
    }

    @Test
    void mutationsPersistAcrossGetContextCalls() {
        ApiRequestContextHolder.getContext().setAuthId("SYNTHETIC-AUTH-ID-001");

        assertEquals("SYNTHETIC-AUTH-ID-001", ApiRequestContextHolder.getContext().getAuthId());
    }

    @Test
    void clearContextResetsStoredContext() {
        ApiRequestContext original = ApiRequestContextHolder.getContext();
        original.setAuthId("SYNTHETIC-AUTH-ID-001");

        ApiRequestContextHolder.clearContext();

        ApiRequestContext fresh = ApiRequestContextHolder.getContext();
        assertNotSame(original, fresh);
        assertNull(fresh.getAuthId());
    }
}
