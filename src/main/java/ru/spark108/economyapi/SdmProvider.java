package ru.spark108.economyapi;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.sixik.sdmeconomy.api.EconomyAPI;
import net.sixik.sdmeconomy.economy.Currency;
import net.sixik.sdmeconomy.economyData.CurrencyData;
import net.sixik.sdmeconomy.utils.ErrorCodeStruct;
import net.sixik.sdmeconomy.utils.ErrorCodes;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import static ru.spark108.economyapi.EconomyResult.Status;

final class SdmProvider implements EconomyProvider {
    private final String configuredCurrency;
    SdmProvider(String configuredCurrency) { this.configuredCurrency = configuredCurrency; }

    @Override public String id() { return "sdm-economy"; }
    @Override public String currency(String requested) {
        CurrencyData data = CurrencyData.SERVER;
        if (data == null || data.currencies == null || data.currencies.isEmpty()) return null;
        String name = requested.equalsIgnoreCase("auto") ? configuredCurrency : requested;
        if (name.equalsIgnoreCase("auto")) return data.currencies.getFirst().getName();
        return data.currencies.stream().map(Currency::getName)
                .filter(value -> value.equalsIgnoreCase(name)).findFirst().orElse(null);
    }
    @Override public boolean supportsOffline() { return true; }
    @Override public boolean validAmount(double amount) { return Double.isFinite(amount) && amount >= 0; }
    @Override public Collection<UUID> accounts(MinecraftServer server) {
        var data = EconomyAPI.getPlayerCurrencyServerData();
        return data == null ? List.of() : List.copyOf(data.playersCurrencyMap.keySet());
    }
    @Override public EconomyResult balance(MinecraftServer server, UUID id, String requested) {
        String name = currency(requested);
        if (name == null) return EconomyResult.fail(Status.CURRENCY_NOT_FOUND);
        ErrorCodeStruct<Double> result = EconomyAPI.getPlayerCurrencyServerData().getBalance(id, name);
        return result != null && result.codes == ErrorCodes.SUCCESS && result.value != null
                ? EconomyResult.ok(result.value) : EconomyResult.fail(Status.FAILED);
    }
    @Override public EconomyResult set(MinecraftServer server, UUID id, double amount, String requested) {
        if (!validAmount(amount)) return EconomyResult.fail(Status.INVALID_AMOUNT);
        String name = currency(requested);
        if (name == null) return EconomyResult.fail(Status.CURRENCY_NOT_FOUND);
        if (EconomyAPI.getPlayerCurrencyServerData().setCurrencyValue(id, name, amount) != ErrorCodes.SUCCESS)
            return EconomyResult.fail(Status.FAILED);
        sync(server, id);
        return EconomyResult.ok(amount);
    }
    @Override public EconomyResult add(MinecraftServer server, UUID id, double amount, String requested) {
        if (!validAmount(Math.abs(amount))) return EconomyResult.fail(Status.INVALID_AMOUNT);
        String name = currency(requested);
        if (name == null) return EconomyResult.fail(Status.CURRENCY_NOT_FOUND);
        if (amount < 0) {
            EconomyResult current = balance(server, id, name);
            if (!current.success()) return current;
            if (current.balance() < -amount) return EconomyResult.fail(Status.INSUFFICIENT_FUNDS);
        }
        if (EconomyAPI.getPlayerCurrencyServerData().addCurrencyValue(id, name, amount) != ErrorCodes.SUCCESS)
            return EconomyResult.fail(Status.FAILED);
        sync(server, id);
        return balance(server, id, name);
    }

    private static void sync(MinecraftServer server, UUID id) {
        ServerPlayer player = server.getPlayerList().getPlayer(id);
        if (player != null) EconomyAPI.syncPlayer(player);
    }
}
