package ir.ac.aut.onlineshop.controller;

import ir.ac.aut.onlineshop.model.Money;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

/**
 * Reads console input and checks its FORM only: presence, whole numbers, amounts and lists.
 * Whether a value is allowed by the store's rules is decided by the services.
 */
final class Terminal {
    private final BufferedReader reader = new BufferedReader(
            new InputStreamReader(System.in, StandardCharsets.UTF_8));

    String ask(String prompt) throws IOException {
        System.out.print(prompt + ": ");
        String value = reader.readLine();
        if (value == null) {
            throw new IOException("End of terminal input");
        }
        return value.trim();
    }

    String optional(String prompt) throws IOException {
        String value = ask(prompt);
        return value.isBlank() ? null : value;
    }

    String defaulted(String prompt, String previous) throws IOException {
        String value = ask(prompt + " [" + previous + "]");
        return value.isBlank() ? previous : value;
    }

    int number(String prompt) throws IOException {
        return parseWholeNumber(prompt, ask(prompt));
    }

    Integer optionalInt(String prompt) throws IOException {
        String value = optional(prompt);
        return value == null ? null : parseWholeNumber(prompt, value);
    }

    Money money(String prompt) throws IOException {
        return parseMoney(prompt, ask(prompt));
    }

    Money optionalMoney(String prompt) throws IOException {
        String value = optional(prompt);
        return value == null ? null : parseMoney(prompt, value);
    }

    Money defaultedMoney(String prompt, Money previous) throws IOException {
        return parseMoney(prompt, defaulted(prompt, previous.toString()));
    }

    boolean yesNo(String prompt) throws IOException {
        return ask(prompt + " (y/n)").equalsIgnoreCase("y");
    }

    List<String> images(String prompt) throws IOException {
        String raw = optional(prompt);
        return raw == null ? List.of() : Arrays.stream(raw.split(","))
                .map(String::trim).filter(s -> !s.isBlank()).toList();
    }

    private static int parseWholeNumber(String prompt, String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException notANumber) {
            throw new IllegalArgumentException(prompt + " must be a whole number", notANumber);
        }
    }

    private static Money parseMoney(String prompt, String value) {
        BigDecimal amount;
        try {
            amount = new BigDecimal(value);
        } catch (NumberFormatException notAnAmount) {
            throw new IllegalArgumentException(prompt + " must be a decimal amount", notAnAmount);
        }
        return new Money(amount);
    }
}
