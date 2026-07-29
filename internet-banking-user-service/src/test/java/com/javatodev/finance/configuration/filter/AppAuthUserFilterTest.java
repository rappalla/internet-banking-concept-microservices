package com.javatodev.finance.configuration.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AppAuthUserFilterTest {

    private static final String AUTH_ID = "SYNTHETIC-AUTH-ID-001";

    private HttpServletRequest request;
    private ServletResponse response;
    private FilterChain chain;
    private AppAuthUserFilter filter;
    private AtomicReference<String> authIdDuringChain;

    @BeforeEach
    void setUp() {
        request = mock(HttpServletRequest.class);
        response = mock(ServletResponse.class);
        chain = mock(FilterChain.class);
        filter = new AppAuthUserFilter();
        authIdDuringChain = new AtomicReference<>();
        try {
            doAnswer(invocation -> {
                authIdDuringChain.set(ApiRequestContextHolder.getContext().getAuthId());
                return null;
            }).when(chain).doFilter(request, response);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @AfterEach
    void tearDown() {
        ApiRequestContextHolder.clearContext();
    }

    @Test
    void populatesContextWithAuthIdHeaderAndClearsItAfterwards() throws Exception {
        when(request.getHeader("X-Auth-Id")).thenReturn(AUTH_ID);

        filter.doFilter(request, response, chain);

        assertEquals(AUTH_ID, authIdDuringChain.get());
        verify(chain).doFilter(request, response);
        assertNull(ApiRequestContextHolder.getContext().getAuthId());
    }

    @Test
    void leavesAuthIdNullWhenHeaderMissing() throws Exception {
        when(request.getHeader("X-Auth-Id")).thenReturn(null);

        filter.doFilter(request, response, chain);

        assertNull(authIdDuringChain.get());
        verify(chain).doFilter(request, response);
    }

    @Test
    void leavesAuthIdNullWhenHeaderIsEmpty() throws Exception {
        when(request.getHeader("X-Auth-Id")).thenReturn("");

        filter.doFilter(request, response, chain);

        assertNull(authIdDuringChain.get());
        verify(chain).doFilter(request, response);
    }

    @Test
    void clearsContextEvenWhenChainThrows() throws Exception {
        when(request.getHeader("X-Auth-Id")).thenReturn(AUTH_ID);
        doAnswer(invocation -> {
            throw new IllegalStateException("downstream failure");
        }).when(chain).doFilter(request, response);

        try {
            filter.doFilter(request, response, chain);
        } catch (IllegalStateException expected) {
            assertEquals("downstream failure", expected.getMessage());
        }

        assertNull(ApiRequestContextHolder.getContext().getAuthId());
    }
}
