package ru.spark108.economyapi.ftbquests;

import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftblibrary.config.NameMap;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftblibrary.util.NetworkHelper;
import dev.ftb.mods.ftbquests.net.NotifyRewardMessage;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.reward.Reward;
import dev.ftb.mods.ftbquests.quest.reward.RewardType;
import dev.ftb.mods.ftbquests.quest.reward.RewardTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.spark108.economyapi.CurrencyId;
import ru.spark108.economyapi.EconomyMod;
import ru.spark108.economyapi.EconomyResult;
import ru.spark108.economyapi.SparkEconomyApi;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class CurrencyReward extends Reward {
    private static final Logger LOGGER = LoggerFactory.getLogger(CurrencyReward.class);
    private static final String KEY = "ftbquests.reward." + EconomyMod.ID + ".currency";
    private static final CurrencyId UNSET = new CurrencyId("", "");
    private static RewardType type;
    private CurrencyId currency = UNSET;
    private double amount = 1;

    private CurrencyReward(long id, Quest quest) {
        super(id, quest);
    }

    public static void register() {
        type = RewardTypes.register(ResourceLocation.fromNamespaceAndPath(EconomyMod.ID, "currency"),
                CurrencyReward::new, () -> ItemIcon.getItemIcon(Items.GOLD_NUGGET));
    }

    @Override public RewardType getType() { return type; }

    @Override
    public void fillConfigGroup(ConfigGroup group) {
        super.fillConfigGroup(group);
        List<CurrencyId> available = RewardCurrencies.clientEntries();
        if (currency.equals(UNSET) && !available.isEmpty()) currency = available.getFirst();
        List<CurrencyId> choices = new ArrayList<>(available);
        // Keep a missing currency visible when editing. Never silently redirect a payment.
        if (!choices.contains(currency)) choices.add(currency);
        NameMap<CurrencyId> names = NameMap.of(choices.getFirst(), choices)
                .id(value -> value.provider() + ":" + value.name())
                .name(value -> available.contains(value) ? label(value)
                        : Component.translatable(KEY + ".unavailable", label(value)))
                .create();
        group.addEnum("currency", currency, value -> currency = value, names).setNameKey(KEY + ".currency");
        group.addDouble("amount", amount, value -> amount = value, 1, 0.01, Double.MAX_VALUE)
                .setNameKey(KEY + ".amount");
    }

    @Override
    public void writeData(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeData(tag, registries);
        tag.putString("provider", currency.provider());
        tag.putString("currency", currency.name());
        tag.putDouble("amount", amount);
    }

    @Override
    public void readData(CompoundTag tag, HolderLookup.Provider registries) {
        super.readData(tag, registries);
        currency = new CurrencyId(tag.getString("provider"), tag.getString("currency"));
        amount = tag.getDouble("amount");
    }

    @Override
    public void writeNetData(RegistryFriendlyByteBuf buf) {
        super.writeNetData(buf);
        RewardCurrencies.writeCurrency(buf, currency);
        buf.writeDouble(amount);
    }

    @Override
    public void readNetData(RegistryFriendlyByteBuf buf) {
        super.readNetData(buf);
        currency = RewardCurrencies.readCurrency(buf);
        amount = buf.readDouble();
    }

    private static Component label(CurrencyId value) {
        if (value.equals(UNSET)) return Component.translatable(KEY + ".currency");
        Component source = Component.translatableWithFallback(KEY + ".provider." + value.provider(), value.provider());
        return Component.translatable(KEY + ".label", value.name(), source);
    }

    @Override
    public Component getAltTitle() {
        String text = !Double.isFinite(amount) || amount <= 0 ? "?"
                : amount < 0.000001 || amount >= 1e16 ? Double.toString(amount)
                : BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString();
        return Component.translatable(KEY + ".title", text, label(currency));
    }

    @Override
    public void claim(ServerPlayer player, boolean notify) {
        EconomyResult result = SparkEconomyApi.deposit(player.getServer(), player.getUUID(), currency, amount);
        if (result.success()) {
            if (notify) NetworkHelper.sendTo(player,
                    new NotifyRewardMessage(id, getAltTitle(), Color4I.empty(), disableRewardScreenBlur));
            return;
        }

        // FTB marks a reward claimed before calling this method. A provider exception may
        // happen after the balance changed, so only reopen a definitively rejected claim.
        boolean retry = result.status() != EconomyResult.Status.FAILED && getQuestFile().getTeamData(player)
                .map(data -> data.resetReward(player.getUUID(), this)).orElse(false);
        LOGGER.warn("Currency reward {} for {}: {} {} failed with {}, reset={}",
                Long.toHexString(id), player.getUUID(), amount, currency, result.status(), retry);
        String key = !retry ? ".unconfirmed" : result.status() == EconomyResult.Status.INVALID_AMOUNT
                ? ".invalid_amount" : ".failed";
        player.sendSystemMessage(Component.translatable(KEY + key, getAltTitle()));
    }
}
