package ru.spark108.economyapi;

import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static ru.spark108.economyapi.EconomyResult.Status;

/** Durable integer-cent ledger. Each accepted mutation is saved before success is returned. */
final class BuiltinProvider implements EconomyProvider {
    private static final Path FILE = FMLPaths.CONFIGDIR.get()
            .resolve("spark108").resolve("economyapi").resolve("balances.yml");
    private final Map<UUID, Long> balances = new HashMap<>();
    private final String name;

    BuiltinProvider(String name) throws IOException {
        this.name = name.isBlank() ? "coins" : name;
        Files.createDirectories(FILE.getParent());
        if (!Files.exists(FILE)) return;
        for (String line : Files.readAllLines(FILE, StandardCharsets.UTF_8)) {
            String[] parts = line.split(":", 2);
            if (parts.length != 2 || parts[0].strip().startsWith("#")) continue;
            try {
                balances.put(UUID.fromString(parts[0].strip()), new BigDecimal(parts[1].strip())
                        .movePointRight(2).longValueExact());
            } catch (IllegalArgumentException | ArithmeticException exception) {
                throw new IOException("Invalid built-in balance: " + line, exception);
            }
        }
    }

    @Override public String id() { return "builtin"; }
    @Override public String currency(String requested) {
        return requested.equalsIgnoreCase("auto") || requested.equalsIgnoreCase(name) ? name : null;
    }
    @Override public boolean supportsOffline() { return true; }
    @Override public boolean validAmount(double amount) { return units(amount) != null; }
    @Override public synchronized Collection<UUID> accounts(MinecraftServer server) {
        return new ArrayList<>(balances.keySet());
    }
    @Override public synchronized EconomyResult balance(MinecraftServer server, UUID player, String currency) {
        if (currency(currency) == null) return EconomyResult.fail(Status.CURRENCY_NOT_FOUND);
        return EconomyResult.ok(balances.getOrDefault(player, 0L) / 100d);
    }

    @Override public synchronized EconomyResult set(MinecraftServer server, UUID player,
                                                     double amount, String currency) {
        if (currency(currency) == null) return EconomyResult.fail(Status.CURRENCY_NOT_FOUND);
        Long units = units(amount);
        if (units == null) return EconomyResult.fail(Status.INVALID_AMOUNT);
        Long old = balances.put(player, units);
        if (!save()) {
            restore(player, old);
            return EconomyResult.fail(Status.STORAGE_ERROR);
        }
        return EconomyResult.ok(units / 100d);
    }

    @Override public synchronized EconomyResult add(MinecraftServer server, UUID player,
                                                     double amount, String currency) {
        if (currency(currency) == null) return EconomyResult.fail(Status.CURRENCY_NOT_FOUND);
        Long delta = units(Math.abs(amount));
        if (delta == null) return EconomyResult.fail(Status.INVALID_AMOUNT);
        if (amount < 0) delta = -delta;
        long old = balances.getOrDefault(player, 0L);
        long next;
        try { next = Math.addExact(old, delta); }
        catch (ArithmeticException exception) { return EconomyResult.fail(Status.INVALID_AMOUNT); }
        if (next < 0) return EconomyResult.fail(Status.INSUFFICIENT_FUNDS);
        Long previous = balances.put(player, next);
        if (!save()) {
            restore(player, previous);
            return EconomyResult.fail(Status.STORAGE_ERROR);
        }
        return EconomyResult.ok(next / 100d);
    }

    @Override public synchronized EconomyResult transfer(MinecraftServer server, UUID sender,
                                                           UUID receiver, double amount, String currency) {
        if (currency(currency) == null) return EconomyResult.fail(Status.CURRENCY_NOT_FOUND);
        Long units = units(amount);
        if (sender.equals(receiver) || units == null || units <= 0)
            return EconomyResult.fail(Status.INVALID_AMOUNT);
        long from = balances.getOrDefault(sender, 0L);
        long to = balances.getOrDefault(receiver, 0L);
        if (from < units) return EconomyResult.fail(Status.INSUFFICIENT_FUNDS);
        long credited;
        try { credited = Math.addExact(to, units); }
        catch (ArithmeticException exception) { return EconomyResult.fail(Status.INVALID_AMOUNT); }
        Long oldSender = balances.put(sender, from - units);
        Long oldReceiver = balances.put(receiver, credited);
        if (!save()) {
            restore(sender, oldSender);
            restore(receiver, oldReceiver);
            return EconomyResult.fail(Status.STORAGE_ERROR);
        }
        return EconomyResult.ok((from - units) / 100d);
    }

    private void restore(UUID id, Long old) {
        if (old == null) balances.remove(id);
        else balances.put(id, old);
    }

    private boolean save() {
        Path temp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
        StringBuilder yaml = new StringBuilder("# Spark108-EconomyApi built-in balances\n");
        balances.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> yaml
                .append(entry.getKey()).append(": ")
                .append(BigDecimal.valueOf(entry.getValue(), 2).toPlainString()).append('\n'));
        try {
            Files.writeString(temp, yaml.toString(), StandardCharsets.UTF_8);
            try {
                Files.move(temp, FILE, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException exception) {
            return false;
        }
    }

    private static Long units(double amount) {
        if (!Double.isFinite(amount) || amount < 0) return null;
        try { return BigDecimal.valueOf(amount).movePointRight(2).longValueExact(); }
        catch (ArithmeticException exception) { return null; }
    }
}
