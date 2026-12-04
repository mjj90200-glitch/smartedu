package com.smartedu.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtUtilTest {

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", "unit-test-secret-key-0123456789-abcdefghij");
        ReflectionTestUtils.setField(jwtUtil, "expiration", 3_600_000L);
    }

    @Test
    void generatedTokenCarriesUserClaims() {
        String token = jwtUtil.generateToken(7L, "alice", "TEACHER");

        assertEquals("alice", jwtUtil.getUsernameFromToken(token));
        assertEquals(7L, jwtUtil.getUserIdFromToken(token));
        assertEquals("TEACHER", jwtUtil.getRoleFromToken(token));
        assertTrue(jwtUtil.validateToken(token));
    }

    @Test
    void invalidTokenIsRejected() {
        assertFalse(jwtUtil.validateToken("not-a-jwt"));
    }
}
