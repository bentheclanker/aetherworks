package com.aetherworks.entity.tarnish;

import com.aetherworks.Aetherworks;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Voices of the creatures. Each is made of sounds that the game has already, at another pitch and with a subtitle of its
 * own; the sound file is written from this list.
 */
public final class TarnishSounds {
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Aetherworks.MODID);

    /** One of the sounds that a voice picks from. */
    public record Part(Supplier<SoundEvent> sound, float volume, float pitch) {}

    public record Voice(DeferredHolder<SoundEvent, SoundEvent> event, String subtitle, List<Part> parts) {}

    public static final List<Voice> VOICES = new ArrayList<>();

    public static final DeferredHolder<SoundEvent, SoundEvent>
            WELLMAW_AMBIENT = voice("wellmaw.ambient", "The Wellmaw breathes", part(SoundEvents.WARDEN_HEARTBEAT, 1, 0.6f), part(SoundEvents.ENDER_DRAGON_AMBIENT, 0.5f, 0.6f)),
            WELLMAW_HURT = voice("wellmaw.hurt", "The Wellmaw cracks", part(SoundEvents.BONE_BLOCK_BREAK, 1, 0.6f), part(SoundEvents.RAVAGER_HURT, 0.8f, 0.6f)),
            WELLMAW_DEATH = voice("wellmaw.death", "The Wellmaw falls silent", part(SoundEvents.ENDER_DRAGON_DEATH, 0.8f, 0.7f)),
            WELLMAW_ROAR = voice("wellmaw.roar", "The Wellmaw roars", part(SoundEvents.RAVAGER_ROAR, 1, 0.6f), part(SoundEvents.ENDER_DRAGON_GROWL, 0.8f, 0.8f)),
            WELLMAW_EMERGE = voice("wellmaw.emerge", "Something climbs out of the well", part(SoundEvents.WARDEN_EMERGE, 1, 0.9f)),
            WELLMAW_ROOTS = voice("wellmaw.roots", "Roots move below", part(SoundEvents.WARDEN_DIG, 0.8f, 1.2f), part(SoundEvents.ROOTED_DIRT_BREAK, 1, 0.5f)),
            WELLMAW_SLAM = voice("wellmaw.slam", "Roots break the floor", part(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1, 0.8f)),
            WELLMAW_CALL = voice("wellmaw.call", "The Wellmaw calls", part(SoundEvents.EVOKER_PREPARE_SUMMON, 1, 0.6f)),
            WELLMAW_BOLTS = voice("wellmaw.bolts", "Light spills from the Wellmaw", part(SoundEvents.SHULKER_SHOOT, 1, 0.6f), part(SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 0.6f)),
            WELLMAW_PULL = voice("wellmaw.pull", "The Wellmaw draws breath", part(SoundEvents.WARDEN_SONIC_CHARGE, 1, 0.6f)),
            WELLMAW_BITE = voice("wellmaw.bite", "The Wellmaw bites", part(SoundEvents.EVOKER_FANGS_ATTACK, 1, 0.6f)),
            WELLMAW_SHIELD = voice("wellmaw.shield", "Anchors hum", part(SoundEvents.BEACON_ACTIVATE, 1, 0.6f)),
            WELLMAW_BLOCKED = voice("wellmaw.blocked", "The shield holds", part(SoundEvents.SHIELD_BLOCK, 0.8f, 1)),
            WELLMAW_STUNNED = voice("wellmaw.stunned", "The Wellmaw sags", part(SoundEvents.RAVAGER_STUNNED, 1, 0.6f)),
            ANCHOR_HURT = voice("well_anchor.hurt", "Anchor rings", part(SoundEvents.AMETHYST_CLUSTER_HIT, 1, 0.7f)),
            ANCHOR_BREAK = voice("well_anchor.break", "Anchor bursts", part(SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 1, 1.3f), part(SoundEvents.AMETHYST_CLUSTER_BREAK, 1, 0.5f)),
            SEAL_CLAIM = voice("well_seal.claim", "Seal gives up a share", part(SoundEvents.VAULT_EJECT_ITEM, 1, 0.8f)),
            RUSTLING_AMBIENT = voice("rustling.ambient", "Rustling clicks", part(SoundEvents.COPPER_GRATE_STEP, 0.7f, 1.7f), part(SoundEvents.SILVERFISH_AMBIENT, 0.6f, 0.7f)),
            RUSTLING_HURT = voice("rustling.hurt", "Rustling dents", part(SoundEvents.COPPER_HIT, 1, 1.5f)),
            RUSTLING_DEATH = voice("rustling.death", "Rustling falls apart", part(SoundEvents.COPPER_BREAK, 1, 1.3f)),
            RUSTLING_EAT = voice("rustling.eat", "Rustling gnaws", part(SoundEvents.GRINDSTONE_USE, 0.4f, 1.7f)),
            SLAGWALKER_AMBIENT = voice("slagwalker.ambient", "Slagwalker smoulders", part(SoundEvents.LAVA_AMBIENT, 0.8f, 0.7f), part(SoundEvents.FURNACE_FIRE_CRACKLE, 1, 0.6f)),
            SLAGWALKER_HURT = voice("slagwalker.hurt", "Slagwalker is hurt", part(SoundEvents.NETHERITE_BLOCK_HIT, 1, 0.7f)),
            SLAGWALKER_DEATH = voice("slagwalker.death", "Slagwalker goes out", part(SoundEvents.LAVA_EXTINGUISH, 1, 0.6f)),
            SLAGWALKER_BLOCK = voice("slagwalker.block", "Slag deflects", part(SoundEvents.ANVIL_LAND, 0.35f, 1.4f)),
            WEEPER_AMBIENT = voice("weeper.ambient", "Weeper sobs", part(SoundEvents.GHAST_AMBIENT, 0.3f, 1.4f), part(SoundEvents.AMETHYST_BLOCK_CHIME, 1, 0.5f)),
            WEEPER_HURT = voice("weeper.hurt", "Weeper cries out", part(SoundEvents.GHAST_HURT, 0.3f, 1.5f)),
            WEEPER_DEATH = voice("weeper.death", "Weeper shatters", part(SoundEvents.AMETHYST_CLUSTER_BREAK, 1, 0.7f)),
            WEEPER_CHARGE = voice("weeper.charge", "Weeper gathers light", part(SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 0.8f)),
            WEEPER_SHOOT = voice("weeper.shoot", "Weeper shoots", part(SoundEvents.SHULKER_SHOOT, 0.7f, 1.5f)),
            HUSHLING_WAKE = voice("hushling.wake", "Hushling unfolds", part(SoundEvents.FENCE_GATE_OPEN, 1, 0.4f), part(SoundEvents.WOOD_BREAK, 0.7f, 0.4f)),
            HUSHLING_AMBIENT = voice("hushling.ambient", "Hushling listens", part(SoundEvents.WARDEN_LISTENING, 0.5f, 1.3f)),
            HUSHLING_HURT = voice("hushling.hurt", "Hushling splinters", part(SoundEvents.WOOD_BREAK, 1, 0.6f)),
            HUSHLING_DEATH = voice("hushling.death", "Hushling falls", part(SoundEvents.WARDEN_DEATH, 0.5f, 1.4f)),
            LAMPBACK_AMBIENT = voice("lampback.ambient", "Lampback hums", part(SoundEvents.CAMEL_AMBIENT, 0.7f, 0.7f), part(SoundEvents.BEACON_AMBIENT, 0.6f, 1.6f)),
            LAMPBACK_HURT = voice("lampback.hurt", "Lampback is hurt", part(SoundEvents.CAMEL_HURT, 0.8f, 0.7f)),
            LAMPBACK_DEATH = voice("lampback.death", "Lampback dies", part(SoundEvents.CAMEL_DEATH, 0.8f, 0.7f));

    private static Part part(SoundEvent sound, float volume, float pitch) {
        return new Part(() -> sound, volume, pitch);
    }

    private static DeferredHolder<SoundEvent, SoundEvent> voice(String name, String subtitle, Part... parts) {
        var event = SOUNDS.register("entity." + name, () -> SoundEvent.createVariableRangeEvent(Aetherworks.id("entity." + name)));
        VOICES.add(new Voice(event, subtitle, List.of(parts)));
        return event;
    }

    private TarnishSounds() {}
}
