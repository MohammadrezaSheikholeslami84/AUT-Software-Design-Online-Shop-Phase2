package ir.ac.aut.onlineshop.service;

interface PasswordHasher {
    /** Returns a non-plaintext digest; null or fewer than eight characters is invalid. */
    String hash(String password);
    /** True only for a matching valid digest; null and malformed inputs return false. */
    boolean verify(String password, String encoded);
}
