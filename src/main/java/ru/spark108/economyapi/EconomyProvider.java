package ru.spark108.economyapi;

import net.minecraft.server.MinecraftServer;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static ru.spark108.economyapi.EconomyResult.Status;

interface EconomyProvider {
    String id();
    String currency(String requested);
    default List<String> currencies() {
        String name = currency("auto");
        return name == null ? List.of() : List.of(name);
    }
    boolean supportsOffline();
    boolean validAmount(double amount);
    Collection<UUID> accounts(MinecraftServer server);
    EconomyResult balance(MinecraftServer server, UUID player, String currency);
    EconomyResult set(MinecraftServer server, UUID player, double amount, String currency);
    EconomyResult add(MinecraftServer server, UUID player, double amount, String currency);

    default EconomyResult transfer(MinecraftServer server, UUID sender, UUID receiver,
                                   double amount, String currency) {
        if (sender.equals(receiver) || !validAmount(amount) || amount <= 0)
            return EconomyResult.fail(Status.INVALID_AMOUNT);
        EconomyResult current = balance(server, sender, currency);
        if (!current.success()) return current;
        if (current.balance() < amount) return EconomyResult.fail(Status.INSUFFICIENT_FUNDS);
        if (!supportsOffline()) {
            EconomyResult target = balance(server, receiver, currency);
            if (!target.success()) return target;
        }
        EconomyResult debit = add(server, sender, -amount, currency);
        if (!debit.success()) return debit;
        EconomyResult credit = add(server, receiver, amount, currency);
        if (credit.success()) return debit;
        EconomyResult rollback = add(server, sender, amount, currency);
        return rollback.success() ? credit : EconomyResult.fail(Status.STORAGE_ERROR);
    }
}
