package com.schoolmanagement.app.domain.auth.model;

public final class RegistrationException extends Exception {
    private final boolean accountCreated;

    public RegistrationException(String message, boolean accountCreated, Throwable cause) {
        super(message, cause);
        this.accountCreated = accountCreated;
    }

    public boolean isAccountCreated() {
        return accountCreated;
    }
}
