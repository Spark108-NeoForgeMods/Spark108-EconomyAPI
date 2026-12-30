package ru.spark108.economyapi;

import net.neoforged.fml.loading.FMLPaths;
import net.sixik.sdmeconomy.economy.Currency;
import net.sixik.sdmeconomy.economyData.CurrencyData;
import net.sixik.sdmeconomy.economyData.CurrencyPlayerData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static ru.spark108.economyapi.EconomyResult.Status.CURRENCY_NOT_FOUND;
import static ru.spark108.economyapi.EconomyResult.Status.INVALID_AMOUNT;
import static ru.spark108.economyapi.EconomyResult.Status.UNAVAILABLE;

class CurrencyDepositTest {
    private static final CurrencyId COINS = new CurrencyId("builtin", "coins");
    private final UUID player = UUID.randomUUID();

    @BeforeAll
    static void setup(@TempDir Path game) {
        FMLPaths.loadAbsolutePaths(game);
    }

    @AfterEach
    void reset() {
        SparkEconomyApi.configure("uninitialized", List.of());
        CurrencyData.SERVER = null;
        CurrencyPlayerData.SERVER = null;
    }

    @Test
    void sameNameOnDifferentLedgersDoesNotRedirectPayment() throws IOException {
        CurrencyId magic = new CurrencyId("magic-coins-legacy", "coins");
        SparkEconomyApi.configure(magic.provider(), List.of(new BuiltinProvider("coins"), new MagicLegacyProvider()));
        assertEquals(List.of(magic, COINS), SparkEconomyApi.currencies());
        assertEquals(INVALID_AMOUNT, SparkEconomyApi.deposit(null, player, magic, 2.75).status());
        assertEquals(2.75, SparkEconomyApi.deposit(null, player, COINS, 2.75).balance());
        assertEquals(magic.provider(), SparkEconomyApi.provider());

        SparkEconomyApi.configure("builtin", List.of(new BuiltinProvider("coins")));
        assertEquals(UNAVAILABLE, SparkEconomyApi.deposit(null, player, magic, 1).status());
        assertEquals(2.75, SparkEconomyApi.balance(null, player).balance());
        assertEquals(3.75, SparkEconomyApi.deposit(null, player, 1).balance());
        assertEquals(4.0, SparkEconomyApi.deposit(null, player, COINS, 0.25).balance());
    }

    @Test
    void invalidRewardsDoNotChangeBalance() throws IOException {
        SparkEconomyApi.configure("builtin", List.of(new BuiltinProvider("coins")));
        for (double amount : new double[]{0, -1, 0.001, Double.NaN, Double.POSITIVE_INFINITY, Double.MAX_VALUE}) {
            assertEquals(INVALID_AMOUNT, SparkEconomyApi.deposit(null, player, COINS, amount).status());
        }
        for (String name : List.of("auto", "", "previous")) {
            CurrencyId missing = new CurrencyId("builtin", name);
            assertEquals(CURRENCY_NOT_FOUND, SparkEconomyApi.deposit(null, player, missing, 5).status());
        }
        assertEquals(0, SparkEconomyApi.balance(null, player).balance());
    }

    @Test
    void sdmCurrenciesFollowServerChangesAndKeepTheirNames() {
        SparkEconomyApi.configure("sdm-economy", List.of(new SdmProvider("Gold")));
        CurrencyData.SERVER = new CurrencyData(new LinkedList<>(List.of(
                new Currency("Silver coins"), new Currency("Gold"), new Currency("gold"), new Currency("auto"))));
        CurrencyId silver = new CurrencyId("sdm-economy", "Silver coins");
        CurrencyId gold = new CurrencyId("sdm-economy", "Gold");
        assertEquals(List.of(gold, silver), SparkEconomyApi.currencies());
        CurrencyData.SERVER.currencies.removeFirst();
        assertEquals(List.of(gold), SparkEconomyApi.currencies());
        assertEquals(CURRENCY_NOT_FOUND, SparkEconomyApi.deposit(null, player, silver, 1).status());
    }

    @Test
    void sdmRejectsOverflowAndAmountsTooSmallToChangeBalance() {
        SparkEconomyApi.configure("sdm-economy", List.of(new SdmProvider("auto")));
        Currency gold = new Currency("Gold");
        CurrencyData.SERVER = new CurrencyData(new LinkedList<>(List.of(gold)));
        CurrencyPlayerData.SERVER = new CurrencyPlayerData.Server();
        var account = new CurrencyPlayerData.PlayerCurrency(gold, Double.MAX_VALUE);
        CurrencyPlayerData.SERVER.playersCurrencyMap.put(player, new LinkedList<>(List.of(account)));
        CurrencyId id = new CurrencyId("sdm-economy", "Gold");
        assertEquals(INVALID_AMOUNT, SparkEconomyApi.deposit(null, player, id, Double.MAX_VALUE).status());
        assertEquals(INVALID_AMOUNT, SparkEconomyApi.deposit(null, player, id, 1).status());
        assertEquals(Double.MAX_VALUE, account.balance);
    }
}
