package ru.spark108.economyapi.ftbquests;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import ru.spark108.economyapi.CurrencyId;
import ru.spark108.economyapi.EconomyMod;
import ru.spark108.economyapi.SparkEconomyApi;

import java.util.List;
import java.util.stream.Stream;

/** Only the server knows which ledgers and SDM currencies the quest editor can offer. */
public record RewardCurrencies(List<CurrencyId> entries) implements CustomPacketPayload {
    private static final Type<RewardCurrencies> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(EconomyMod.ID, "reward_currencies"));
    static final StreamCodec<FriendlyByteBuf, RewardCurrencies> CODEC = CustomPacketPayload.codec(
            (packet, buf) -> buf.writeCollection(packet.entries, RewardCurrencies::writeCurrency),
            buf -> new RewardCurrencies(buf.readList(RewardCurrencies::readCurrency)));

    private static List<CurrencyId> clientEntries = List.of();

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC,
                (packet, context) -> clientEntries = List.copyOf(packet.entries));
    }

    public static void sync(Stream<ServerPlayer> players) {
        RewardCurrencies packet = new RewardCurrencies(SparkEconomyApi.currencies());
        players.filter(player -> player.connection.hasChannel(TYPE))
                .forEach(player -> PacketDistributor.sendToPlayer(player, packet));
    }

    static List<CurrencyId> clientEntries() {
        return clientEntries;
    }

    static void writeCurrency(FriendlyByteBuf buf, CurrencyId currency) {
        buf.writeUtf(currency.provider());
        buf.writeUtf(currency.name());
    }

    static CurrencyId readCurrency(FriendlyByteBuf buf) {
        return new CurrencyId(buf.readUtf(), buf.readUtf());
    }

    @Override public Type<RewardCurrencies> type() { return TYPE; }
}
