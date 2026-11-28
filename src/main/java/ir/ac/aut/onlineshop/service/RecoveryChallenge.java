package ir.ac.aut.onlineshop.service;

import java.time.Instant;

/** One-time recovery authorization, retained only in RAM. */
record RecoveryChallenge(String token, String userId, Instant expiresAt) {
}
