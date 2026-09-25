package ru.spark108.economyapi;

import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

record EconomyConfig(String provider, String currency, String sdmCurrency) {
    static final Path FILE = FMLPaths.CONFIGDIR.get()
            .resolve("spark108").resolve("economyapi").resolve("config.yml");

    static EconomyConfig load() throws IOException {
        Files.createDirectories(FILE.getParent());
        if (!Files.exists(FILE)) Files.writeString(FILE, """
                # RU: Источник истины для балансов. Переключение не переносит деньги автоматически.
                # EN: Source of truth for balances. Switching does not migrate money automatically.
                # builtin | magic-coins-legacy | sg-economy | sdm-economy
                provider: builtin
                # RU: Имя валюты для встроенного хранилища.
                # EN: Currency name for built-in storage.
                currency: coins
                # RU: Валюта SDM Economy; auto выбирает первую доступную.
                # EN: SDM Economy currency; auto selects the first available.
                sdm_currency: auto
                """, StandardCharsets.UTF_8);
        Map<String, String> values = new HashMap<>();
        for (String line : Files.readAllLines(FILE, StandardCharsets.UTF_8)) {
            String clean = line.split("#", 2)[0].strip();
            int colon = clean.indexOf(':');
            if (colon > 0) values.put(clean.substring(0, colon).strip().toLowerCase(Locale.ROOT),
                    clean.substring(colon + 1).strip());
        }
        String provider = values.getOrDefault("provider", "builtin").toLowerCase(Locale.ROOT);
        if (provider.equals("eg-economy-api")) provider = "sg-economy";
        if (provider.equals("sdm-economy-api")) provider = "sdm-economy";
        if (!java.util.Set.of("builtin", "magic-coins-legacy", "sg-economy", "sdm-economy").contains(provider))
            throw new IOException("Unknown economy provider: " + provider);
        return new EconomyConfig(provider, values.getOrDefault("currency", "coins"),
                values.getOrDefault("sdm_currency", "auto"));
    }
}
