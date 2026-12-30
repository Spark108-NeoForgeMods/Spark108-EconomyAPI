package ru.spark108.economyapi;

/** A concrete server currency. Several providers can have a balance named "coins". */
public record CurrencyId(String provider, String name) {}
