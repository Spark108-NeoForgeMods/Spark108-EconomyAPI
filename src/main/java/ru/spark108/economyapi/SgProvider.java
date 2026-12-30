package ru.spark108.economyapi;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.sirgrantd.sg_economy.api.SGEconomyApi;

import java.util.Collection;
import java.util.UUID;

import static ru.spark108.economyapi.EconomyResult.Status;

/** SG Economy is a ledger on online ServerPlayer attachments. Magic Coins 1.2 is optional. */
final class SgProvider implements EconomyProvider {
    @Override public String id() { return "sg-economy"; }
    @Override public String currency(String requested) {
        return requested.equalsIgnoreCase("auto") || requested.equalsIgnoreCase("coins") ? "coins" : null;
    }
    @Override public boolean supportsOffline() { return false; }
    @Override public boolean validAmount(double amount) {
        if (!Double.isFinite(amount) || amount < 0) return false;
        double factor = SGEconomyApi.isDecimalSystem() ? 100 : 1;
        return (amount == 0 || amount >= 1 / factor) && amount <= Long.MAX_VALUE / factor
                && Math.abs(amount * factor - Math.rint(amount * factor)) < 0.000001;
    }
    @Override public Collection<UUID> accounts(MinecraftServer server) {
        return server.getPlayerList().getPlayers().stream().map(ServerPlayer::getUUID).toList();
    }
    @Override public EconomyResult balance(MinecraftServer server, UUID id, String currency) {
        if (currency(currency) == null) return EconomyResult.fail(Status.CURRENCY_NOT_FOUND);
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        return player == null ? EconomyResult.fail(Status.OFFLINE)
                : EconomyResult.ok(SGEconomyApi.getBalance(player));
    }
    @Override public EconomyResult set(MinecraftServer server, UUID id, double amount, String currency) {
        if (currency(currency) == null) return EconomyResult.fail(Status.CURRENCY_NOT_FOUND);
        if (!validAmount(amount)) return EconomyResult.fail(Status.INVALID_AMOUNT);
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player == null) return EconomyResult.fail(Status.OFFLINE);
        return SGEconomyApi.setBalance(player, amount)
                ? EconomyResult.ok(SGEconomyApi.getBalance(player)) : EconomyResult.fail(Status.FAILED);
    }
    @Override public EconomyResult add(MinecraftServer server, UUID id, double amount, String currency) {
        if (currency(currency) == null) return EconomyResult.fail(Status.CURRENCY_NOT_FOUND);
        if (!validAmount(Math.abs(amount))) return EconomyResult.fail(Status.INVALID_AMOUNT);
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player == null) return EconomyResult.fail(Status.OFFLINE);
        double current = SGEconomyApi.getBalance(player);
        if (amount < 0 && current < -amount) return EconomyResult.fail(Status.INSUFFICIENT_FUNDS);
        if (!validAmount(current + amount)) return EconomyResult.fail(Status.INVALID_AMOUNT);
        boolean success = amount >= 0 ? SGEconomyApi.depositBalance(player, amount)
                : SGEconomyApi.withdrawBalance(player, -amount);
        return success ? EconomyResult.ok(SGEconomyApi.getBalance(player)) : EconomyResult.fail(Status.FAILED);
    }
}
