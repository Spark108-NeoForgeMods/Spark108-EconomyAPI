package ru.spark108.economyapi;

/** Result of a balance read or mutation. balance is the current balance on success. */
public record EconomyResult(Status status, double balance) {
    public enum Status {
        OK, UNAVAILABLE, OFFLINE, INVALID_AMOUNT, INSUFFICIENT_FUNDS,
        CURRENCY_NOT_FOUND, STORAGE_ERROR, FAILED
    }

    public boolean success() { return status == Status.OK; }

    public static EconomyResult ok(double balance) { return new EconomyResult(Status.OK, balance); }
    public static EconomyResult fail(Status status) { return new EconomyResult(status, Double.NaN); }
}
