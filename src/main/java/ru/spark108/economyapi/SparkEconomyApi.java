package ru.spark108.economyapi;

import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Collection;
import java.util.UUID;
import java.util.function.Supplier;

/** Stable API for all Spark108 mods. Call from the server thread. */
public final class SparkEconomyApi {
    private static final Logger LOGGER = LoggerFactory.getLogger("Spark108-EconomyApi");
    private static volatile EconomyProvider provider = new UnavailableProvider("uninitialized");

    private SparkEconomyApi() {}

    public static boolean reload() {
        try {
            EconomyConfig config = EconomyConfig.load();
            EconomyProvider next = switch (config.provider()) {
                case "builtin" -> new BuiltinProvider(config.currency());
                case "magic-coins-legacy" -> magicLegacy();
                case "sg-economy" -> ModList.get().isLoaded("sg_economy")
                        ? new SgProvider() : new UnavailableProvider("sg-economy");
                case "sdm-economy" -> ModList.get().isLoaded("sdmeconomy")
                        ? new SdmProvider(config.sdmCurrency()) : new UnavailableProvider("sdm-economy");
                default -> throw new IllegalStateException("Unknown provider");
            };
            provider = next;
            LOGGER.info("Economy provider: {}", next.id());
            if (next instanceof UnavailableProvider)
                LOGGER.error("Selected economy mod is unavailable: {}", config.provider());
            return !(next instanceof UnavailableProvider);
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Could not load economy config", exception);
            return false;
        }
    }

    private static EconomyProvider magicLegacy() {
        boolean legacy = ModList.get().getModContainerById("magic_coins")
                .map(mod -> mod.getModInfo().getVersion().toString().startsWith("1.0.9"))
                .orElse(false);
        return legacy ? new MagicLegacyProvider() : new UnavailableProvider("magic-coins-legacy");
    }

    public static String provider() { return provider.id(); }
    public static boolean available() { return !(provider instanceof UnavailableProvider); }
    public static boolean supportsOffline() { return provider.supportsOffline(); }
    public static boolean validAmount(double amount) { return provider.validAmount(amount); }
    public static String currency() { return provider.currency("auto"); }
    public static String currency(String requested) { return provider.currency(requested); }
    public static Collection<UUID> accounts(MinecraftServer server) { return provider.accounts(server); }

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
        if (!provider.validAmount(amount) || amount <= 0)
            return EconomyResult.fail(EconomyResult.Status.INVALID_AMOUNT);
        return safe(() -> provider.add(server, player, amount, currency));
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
        try {
            return action.get();
        } catch (RuntimeException | LinkageError exception) {
            LOGGER.error("Economy API operation failed for provider {}", provider.id(), exception);
            return EconomyResult.fail(EconomyResult.Status.FAILED);
        }
    }
}
