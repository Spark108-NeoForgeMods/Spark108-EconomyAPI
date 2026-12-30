package ru.spark108.economyapi.ftbquests;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import ru.spark108.economyapi.CurrencyId;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RewardCurrenciesTest {
    @Test
    void syncPreservesProviderNameAndOrder() {
        RewardCurrencies options = new RewardCurrencies(List.of(
                new CurrencyId("sg-economy", "coins"),
                new CurrencyId("builtin", "coins"),
                new CurrencyId("sdm-economy", "shop:Серебряные монеты")));
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            RewardCurrencies.CODEC.encode(buffer, options);
            assertEquals(options, RewardCurrencies.CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }
}
