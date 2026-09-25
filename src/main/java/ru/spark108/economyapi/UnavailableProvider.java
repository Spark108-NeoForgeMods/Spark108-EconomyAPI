package ru.spark108.economyapi;

import net.minecraft.server.MinecraftServer;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static ru.spark108.economyapi.EconomyResult.Status;

final class UnavailableProvider implements EconomyProvider {
    private final String id;

    UnavailableProvider(String id) { this.id = id; }
    @Override public String id() { return id; }
    @Override public String currency(String requested) { return null; }
    @Override public boolean supportsOffline() { return false; }
    @Override public boolean validAmount(double amount) { return false; }
    @Override public Collection<UUID> accounts(MinecraftServer server) { return List.of(); }
    @Override public EconomyResult balance(MinecraftServer server, UUID player, String currency) {
        return EconomyResult.fail(Status.UNAVAILABLE);
    }
    @Override public EconomyResult set(MinecraftServer server, UUID player, double amount, String currency) {
        return EconomyResult.fail(Status.UNAVAILABLE);
    }
    @Override public EconomyResult add(MinecraftServer server, UUID player, double amount, String currency) {
        return EconomyResult.fail(Status.UNAVAILABLE);
    }
}
