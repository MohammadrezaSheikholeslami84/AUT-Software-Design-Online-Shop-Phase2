package ir.ac.aut.onlineshop.controller;

import ir.ac.aut.onlineshop.model.Money;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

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
        return Integer.parseInt(ask(prompt));
    }

    Integer optionalInt(String prompt) throws IOException {
        String value = optional(prompt);
        return value == null ? null : Integer.valueOf(value);
    }

    Money money(String prompt) throws IOException {
        return Money.of(ask(prompt));
    }

    Money optionalMoney(String prompt) throws IOException {
        String value = optional(prompt);
        return value == null ? null : Money.of(value);
    }

    boolean yesNo(String prompt) throws IOException {
        return ask(prompt + " (y/n)").equalsIgnoreCase("y");
    }

    List<String> images(String prompt) throws IOException {
        String raw = optional(prompt);
        return raw == null ? List.of() : Arrays.stream(raw.split(","))
                .map(String::trim).filter(s -> !s.isBlank()).toList();
    }
}
