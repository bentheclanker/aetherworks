package com.aetherworks.corruption;

import com.aetherworks.Aetherworks;
import com.aetherworks.registry.ModItems;
import com.mojang.serialization.Codec;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/** Registers this feature's content. Called from the mod constructor, before the shared registers are attached. */
public final class CorruptionContent {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Aetherworks.MODID);

    /** Present only on corrupted chunks. Use {@link Corruption} rather than reading it directly. */
    static final Supplier<AttachmentType<Float>> ATTACHMENT = ATTACHMENTS.register("corruption",
            () -> AttachmentType.builder(() -> 0f).serialize(Codec.floatRange(0, Corruption.MAX)).build());

    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Aetherworks.id("corruption"));

    public static final DeferredItem<Item> CLEANSING_SALT = ModItems.ITEMS.registerItem("cleansing_salt", CleansingSaltItem::new);
    public static final DeferredItem<Item> CORRUPTION_GAUGE = ModItems.ITEMS.registerItem("corruption_gauge", CorruptionGaugeItem::new, new Item.Properties().stacksTo(1));

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        modBus.addListener(CorruptionContent::payloads);
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(CorruptionPayload.TYPE, CorruptionPayload.CODEC, CorruptionPayload::handle);
    }

    private CorruptionContent() {}
}
