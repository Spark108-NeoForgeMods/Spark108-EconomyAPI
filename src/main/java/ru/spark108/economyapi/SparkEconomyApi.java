package ru.spark108.economyapi;

import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Stable API for all Spark108 mods. Call from the server thread. */
public final class SparkEconomyApi {
    private static final Logger LOGGER = LoggerFactory.getLogger("Spark108-EconomyApi");
    private static volatile EconomyProvider provider = new UnavailableProvider("uninitialized");
    private static volatile List<EconomyProvider> providers = List.of();

    private SparkEconomyApi() {}

    public static boolean reload() {
        try {
            EconomyConfig config = EconomyConfig.load();
            // Share the same ledger between the configured API and explicit currency deposits.
            List<EconomyProvider> loaded = new ArrayList<>();
            try {
                loaded.add(new BuiltinProvider(config.currency()));
            } catch (IOException exception) {
                if (config.provider().equals("builtin")) throw exception;
                LOGGER.error("Built-in currency unavailable", exception);
            }
            if (hasMagicLegacy()) loaded.add(new MagicLegacyProvider());
            if (ModList.get().isLoaded("sg_economy")) loaded.add(new SgProvider());
            if (ModList.get().isLoaded("sdmeconomy")) loaded.add(new SdmProvider(config.sdmCurrency()));
            configure(config.provider(), loaded);
            LOGGER.info("Economy provider: {}", provider.id());
            if (!available())
                LOGGER.error("Selected economy mod is unavailable: {}", config.provider());
            return available();
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Could not load economy config", exception);
            return false;
        }
    }

    static void configure(String primary, List<EconomyProvider> loaded) {
        providers = List.copyOf(loaded);
        provider = providers.stream().filter(p -> p.id().equals(primary))
                .findFirst().orElseGet(() -> new UnavailableProvider(primary));
    }

    private static boolean hasMagicLegacy() {
        return ModList.get().getModContainerById("magic_coins")
                .map(mod -> mod.getModInfo().getVersion().toString().startsWith("1.0.9"))
                .orElse(false);
    }

    public static String provider() { return provider.id(); }
    public static boolean available() { return !(provider instanceof UnavailableProvider); }
    public static boolean supportsOffline() { return provider.supportsOffline(); }
    public static boolean validAmount(double amount) { return provider.validAmount(amount); }
    public static String currency() { return provider.currency("auto"); }
    public static String currency(String requested) { return provider.currency(requested); }
    public static Collection<UUID> accounts(MinecraftServer server) { return provider.accounts(server); }

    /** Enumerate live server currencies, with the configured default first when available. */
    public static List<CurrencyId> currencies() {
        List<CurrencyId> result = new ArrayList<>();
        for (EconomyProvider source : providers) {
            try {
                String preferred = source == provider ? source.currency("auto") : null;
                for (String name : source.currencies()) {
                    if (name == null || name.isBlank()) continue;
                    CurrencyId id = new CurrencyId(source.id(), name);
                    if (name.equals(preferred)) result.addFirst(id);
                    else result.add(id);
                }
            } catch (RuntimeException | LinkageError exception) {
                LOGGER.error("Could not list currencies for {}", source.id(), exception);
            }
        }
        return List.copyOf(result);
    }

    /** Deposit into the specified ledger without changing the configured provider. */
    public static EconomyResult deposit(MinecraftServer server, UUID player, CurrencyId currency, double amount) {
        for (EconomyProvider source : providers) {
            if (!source.id().equals(currency.provider())) continue;
            return safe(source, () -> {
                if (!currency.name().equals(source.currency(currency.name())))
                    return EconomyResult.fail(EconomyResult.Status.CURRENCY_NOT_FOUND);
                return deposit(server, player, source, amount, currency.name());
            });
        }
        return EconomyResult.fail(EconomyResult.Status.UNAVAILABLE);
    }

    public static EconomyResult balance(MinecraftServer server, UUID player) {
        return balance(server, player, "auto");
    }
    public static EconomyResult balance(MinecraftServer server, UUID player, String currency) {
        return safe(() -> provider.balance(server, player, currency));
    }
    public static EconomyResult set(MinecraftServer server, UUID player, double amount) {
        return set(server, player, amount, "auto");
    }
    public static EconomyResult set(MinecraftServer server, UUID player, double amount, String currency) {
        return safe(() -> provider.set(server, player, amount, currency));
    }
    public static EconomyResult deposit(MinecraftServer server, UUID player, double amount) {
        return deposit(server, player, amount, "auto");
    }
    public static EconomyResult deposit(MinecraftServer server, UUID player, double amount, String currency) {
        EconomyProvider source = provider;
        return safe(source, () -> deposit(server, player, source, amount, currency));
    }
    private static EconomyResult deposit(MinecraftServer server, UUID player, EconomyProvider source,
                                         double amount, String currency) {
        if (!Double.isFinite(amount) || amount <= 0 || !source.validAmount(amount))
            return EconomyResult.fail(EconomyResult.Status.INVALID_AMOUNT);
        return source.add(server, player, amount, currency);
    }
    public static EconomyResult withdraw(MinecraftServer server, UUID player, double amount) {
        return withdraw(server, player, amount, "auto");
    }
    public static EconomyResult withdraw(MinecraftServer server, UUID player, double amount, String currency) {
        if (!provider.validAmount(amount) || amount <= 0)
            return EconomyResult.fail(EconomyResult.Status.INVALID_AMOUNT);
        return safe(() -> provider.add(server, player, -amount, currency));
    }
    public static EconomyResult transfer(MinecraftServer server, UUID sender, UUID receiver, double amount) {
        return transfer(server, sender, receiver, amount, "auto");
    }
    public static EconomyResult transfer(MinecraftServer server, UUID sender, UUID receiver,
                                         double amount, String currency) {
        return safe(() -> provider.transfer(server, sender, receiver, amount, currency));
    }

    private static EconomyResult safe(Supplier<EconomyResult> action) {
        return safe(provider, action);
    }

    private static EconomyResult safe(EconomyProvider source, Supplier<EconomyResult> action) {
        try {
            return action.get();
        } catch (RuntimeException | LinkageError exception) {
            LOGGER.error("Economy API operation failed for provider {}", source.id(), exception);
            return EconomyResult.fail(EconomyResult.Status.FAILED);
        }
    }
}
