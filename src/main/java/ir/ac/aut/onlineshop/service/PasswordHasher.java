package ir.ac.aut.onlineshop.service;

interface PasswordHasher {
    String hash(String password);
    boolean verify(String password, String encoded);
}
