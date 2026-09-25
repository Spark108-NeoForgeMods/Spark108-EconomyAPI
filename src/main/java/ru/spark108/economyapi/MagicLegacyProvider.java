package ru.spark108.economyapi;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.sirgrantd.magic_coins.api.MagicCoinsApi;

import java.util.Collection;
import java.util.UUID;

import static ru.spark108.economyapi.EconomyResult.Status;

/** Magic Coins 1.0.9 has an integer coin balance attached to online entities. */
final class MagicLegacyProvider implements EconomyProvider {
    @Override public String id() { return "magic-coins-legacy"; }
    @Override public String currency(String requested) {
        return requested.equalsIgnoreCase("auto") || requested.equalsIgnoreCase("coins") ? "coins" : null;
    }
    @Override public boolean supportsOffline() { return false; }
    @Override public boolean validAmount(double amount) {
        return Double.isFinite(amount) && amount >= 0
                && amount <= Integer.MAX_VALUE && Math.rint(amount) == amount;
    }
    @Override public Collection<UUID> accounts(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream().map(ServerPlayer::getUUID).toList();
    }
    @Override public EconomyResult balance(MinecraftServer server, UUID id, String currency) {
        if (currency(currency) == null) return EconomyResult.fail(Status.CURRENCY_NOT_FOUND);
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player == null) return EconomyResult.fail(Status.OFFLINE);
        if (!MagicCoinsApi.hasCapability(player)) return EconomyResult.fail(Status.UNAVAILABLE);
        return EconomyResult.ok(MagicCoinsApi.getTotalCoins(player));
    }
    @Override public EconomyResult set(MinecraftServer server, UUID id, double amount, String currency) {
        if (!validAmount(amount)) return EconomyResult.fail(Status.INVALID_AMOUNT);
        EconomyResult current = balance(server, id, currency);
        if (!current.success()) return current;
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        MagicCoinsApi.setTotalCoins(player, (int) amount);
        return EconomyResult.ok(amount);
    }
    @Override public EconomyResult add(MinecraftServer server, UUID id, double amount, String currency) {
        if (!validAmount(Math.abs(amount))) return EconomyResult.fail(Status.INVALID_AMOUNT);
        EconomyResult current = balance(server, id, currency);
        if (!current.success()) return current;
        double next = current.balance() + amount;
        if (next < 0) return EconomyResult.fail(Status.INSUFFICIENT_FUNDS);
        if (!validAmount(next)) return EconomyResult.fail(Status.INVALID_AMOUNT);
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        MagicCoinsApi.setTotalCoins(player, (int) next);
        return EconomyResult.ok(next);
    }
}
