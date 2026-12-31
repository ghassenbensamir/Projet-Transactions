package tn.markethub.shared;

import java.util.Objects;

/**
 * Monetary amount stored as integer cents to avoid floating point errors.
 */
public record Money(long cents, String currency) {

    public Money {
        Objects.requireNonNull(currency, "currency");
    }

    public static Money eur(long cents) {
        return new Money(cents, "EUR");
    }

    public Money plus(Money other) {
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException("Cannot add different currencies");
        }
        return new Money(cents + other.cents, currency);
    }

    public Money times(int quantity) {
        return new Money(cents * quantity, currency);
    }
}

