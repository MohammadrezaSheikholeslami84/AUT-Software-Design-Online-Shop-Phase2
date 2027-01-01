package ir.ac.aut.onlineshop.controller;

import ir.ac.aut.onlineshop.model.Address;
import ir.ac.aut.onlineshop.model.AddressDetails;
import ir.ac.aut.onlineshop.model.Role;
import ir.ac.aut.onlineshop.service.AccountService;
import java.io.IOException;
import java.util.List;

/** US01-US07: registration, login, recovery, profile and addresses. */
final class AccountController {
    private final AccountService accounts;
    private final Terminal terminal;
    private String sessionToken;

    AccountController(AccountService accounts, Terminal terminal) {
        this.accounts = accounts;
        this.terminal = terminal;
    }

    void register() throws IOException {
        String name = terminal.ask("Full name");
        String email = terminal.optional("Email (optional)");
        String phone = terminal.optional("Mobile phone (optional)");
        String password = terminal.ask("Password (>=8 chars)");
        String id = accounts.register(name, email, phone, password);
        String enrollmentSession = accounts.login(email == null ? phone : email, password);
        try {
            System.out.println("Registered user: " + id);
            System.out.println("SAVE this single-use recovery code in a private location: "
                    + accounts.issueRecoveryCode(enrollmentSession));
        } finally {
            accounts.logout(enrollmentSession);
        }
    }

    void login() throws IOException {
        sessionToken = accounts.login(terminal.ask("Email or mobile"), terminal.ask("Password"));
        System.out.println("Logged in successfully");
    }

    void logout() {
        accounts.logout(sessionToken);
        sessionToken = null;
        System.out.println("Logged out");
    }

    void recoverPassword() throws IOException {
        String contact = terminal.ask("Registered email or mobile");
        String backupCode = terminal.ask("Previously saved recovery code");
        String authorization = accounts.startRecovery(contact, backupCode);
        accounts.completeRecovery(authorization, terminal.ask("New password"));
        System.out.println("Password changed; sessions revoked and recovery code consumed");
        System.out.println("Log in to generate a new recovery code (customer menu: 18)");
    }

    void updateProfile() throws IOException {
        AccountService.Profile old = accounts.viewProfile(sessionToken);
        String name = terminal.defaulted("Name", old.fullName());
        String email = terminal.defaulted("Email", old.email());
        String phone = terminal.defaulted("Phone", old.phone());
        accounts.updateProfile(sessionToken, name, email, phone);
        System.out.println("Profile saved");
    }

    void addressMenu() throws IOException {
        System.out.println("Addresses: 1 List | 2 Add | 3 Edit | 4 Remove | 5 Set default");
        switch (terminal.ask("Choice")) {
            case "1" -> accounts.addresses(sessionToken).forEach(address ->
                    System.out.println(address.id() + " | " + address.details()
                            + (address.isDefaultAddress() ? " [default]" : "")));
            case "2" -> System.out.println("Address ID: " + accounts.addAddress(
                    sessionToken, readAddress(), terminal.yesNo("Make default?")));
            case "3" -> accounts.updateAddress(
                    sessionToken, terminal.ask("Address ID"), readAddress());
            case "4" -> accounts.removeAddress(sessionToken, terminal.ask("Address ID"));
            case "5" -> accounts.setDefaultAddress(sessionToken, terminal.ask("Address ID"));
            default -> System.out.println("Unknown choice");
        }
    }

    private AddressDetails readAddress() throws IOException {
        return new AddressDetails(terminal.ask("Recipient"), terminal.ask("Phone"), terminal.ask("Country"),
                terminal.ask("City"), terminal.ask("Street"), terminal.ask("Postal code"), terminal.ask("Label"));
    }

    String sessionToken() {
        return sessionToken;
    }

    Role role() {
        return accounts.viewProfile(sessionToken).role();
    }

    void showProfile() {
        System.out.println(accounts.viewProfile(sessionToken));
    }

    void issueRecoveryCode() {
        System.out.println("Save this NEW single-use recovery code privately: "
                + accounts.issueRecoveryCode(sessionToken));
    }
}
