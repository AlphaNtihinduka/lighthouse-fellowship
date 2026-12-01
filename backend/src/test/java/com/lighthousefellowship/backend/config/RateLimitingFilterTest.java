package com.lighthousefellowship.backend.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

// Which IP a request is counted against when forwarded headers are trusted.
class RateLimitingFilterTest {

    private final RateLimitingFilter filter = new RateLimitingFilter(JsonMapper.builder().build(), true);

    private int signUp(String peer, String realIp) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", RateLimitingFilter.TESTER_SIGNUP_PATH);
        request.setRemoteAddr(peer);
        request.addHeader("X-Real-IP", realIp);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response.getStatus();
    }

    @Test
    void behindTheLocalProxyEachClientGetsItsOwnBucket() throws Exception {
        // Through Nginx every request comes from the Docker bridge; X-Real-IP tells them apart.
        for (int i = 0; i < RateLimitingFilter.TESTER_SIGNUP_IP_CAPACITY + 5; i++) {
            assertThat(signUp("172.18.0.1", "198.51.100." + i)).isEqualTo(200);
        }
    }

    @Test
    void aDirectCallerCannotForgeTheHeaderToGetFreshBuckets() throws Exception {
        for (int i = 0; i < RateLimitingFilter.TESTER_SIGNUP_IP_CAPACITY; i++) {
            assertThat(signUp("203.0.113.7", "198.51.100." + i)).isEqualTo(200);
        }
        assertThat(signUp("203.0.113.7", "198.51.100.200")).isEqualTo(429);
    }
}
