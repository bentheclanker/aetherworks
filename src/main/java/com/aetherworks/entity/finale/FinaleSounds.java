package com.aetherworks.entity.finale;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.tarnish.TarnishSounds;
import com.aetherworks.entity.tarnish.TarnishSounds.Part;
import com.aetherworks.entity.tarnish.TarnishSounds.Voice;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

/** Voices of the Unfinished. They join the list of {@link TarnishSounds}, from which the sound file and the subtitles are written. */
public final class FinaleSounds {
    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Aetherworks.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent>
            AMBIENT = voice("unfinished.ambient", "The Unfinished ticks", part(SoundEvents.BEACON_AMBIENT, 1, 0.5f), part(SoundEvents.CONDUIT_AMBIENT, 1, 0.6f)),
            HURT = voice("unfinished.hurt", "The Unfinished chips", part(SoundEvents.CALCITE_BREAK, 1, 0.6f), part(SoundEvents.COPPER_BREAK, 1, 0.5f)),
            DEATH = voice("unfinished.death", "The Unfinished comes apart", part(SoundEvents.WITHER_DEATH, 0.7f, 0.7f)),
            ASSEMBLE = voice("unfinished.assemble", "Something puts itself together", part(SoundEvents.END_PORTAL_SPAWN, 0.8f, 0.6f)),
            CHARGE = voice("unfinished.charge", "The Unfinished gathers light", part(SoundEvents.BEACON_POWER_SELECT, 1, 0.6f)),
            BEAM = voice("unfinished.beam", "A beam sweeps the floor", part(SoundEvents.WARDEN_SONIC_BOOM, 0.6f, 1.4f)),
            CALL = voice("unfinished.call", "Plates tear loose above", part(SoundEvents.ANVIL_LAND, 0.4f, 0.5f), part(SoundEvents.CHAIN_BREAK, 1, 0.5f)),
            PLATE = voice("unfinished.plate", "A plate hits the floor", part(SoundEvents.MACE_SMASH_GROUND, 1, 0.8f)),
            PULSE = voice("unfinished.pulse", "The floor rings", part(SoundEvents.BELL_RESONATE, 1, 0.5f), part(SoundEvents.TRIDENT_THUNDER.value(), 0.4f, 1.4f)),
            REACH = voice("unfinished.reach", "A hand reaches out", part(SoundEvents.PISTON_EXTEND, 1, 0.5f)),
            SLAM = voice("unfinished.slam", "A hand strikes the floor", part(SoundEvents.MACE_SMASH_GROUND_HEAVY, 1, 0.7f)),
            LIMP = voice("unfinished.limp", "A hand goes limp", part(SoundEvents.RAVAGER_STUNNED, 0.8f, 0.7f)),
            OPEN = voice("unfinished.open", "The Unfinished stands open", part(SoundEvents.BEACON_DEACTIVATE, 1, 0.7f)),
            CLOSED = voice("unfinished.closed", "The Unfinished shuts itself", part(SoundEvents.COPPER_DOOR_CLOSE, 1, 0.5f)),
            BLOCKED = voice("unfinished.blocked", "Plates turn a blow aside", part(SoundEvents.SHIELD_BLOCK, 0.8f, 0.8f)),
            TURN = voice("unfinished.essence", "The Unfinished takes up an essence", part(SoundEvents.ILLUSIONER_CAST_SPELL, 1, 0.7f)),
            FEED = voice("unfinished.feed", "The Unfinished feeds", part(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1, 1.3f)),
            ALARM = voice("unfinished.alarm", "The Unfinished overheats", part(SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 1, 0.6f), part(SoundEvents.BELL_BLOCK, 1, 0.5f)),
            VALVE = voice("unfinished.valve", "A valve turns", part(SoundEvents.GRINDSTONE_USE, 0.5f, 0.7f)),
            VENT = voice("unfinished.vent", "Coolant rushes in", part(SoundEvents.FIRE_EXTINGUISH, 1, 0.6f)),
            BLAST = voice("unfinished.blast", "The Unfinished boils over", part(SoundEvents.GENERIC_EXPLODE.value(), 1, 0.6f)),
            CRACK = voice("unfinished.crack", "The floor cracks", part(SoundEvents.DEEPSLATE_BREAK, 1, 0.5f), part(SoundEvents.CALCITE_BREAK, 1, 0.5f)),
            SPOILS = voice("unfinished.spoils", "Spoils are handed over", part(SoundEvents.VAULT_EJECT_ITEM, 1, 0.8f));

    private static Part part(SoundEvent sound, float volume, float pitch) {
        return new Part(() -> sound, volume, pitch);
    }

    private static DeferredHolder<SoundEvent, SoundEvent> voice(String name, String subtitle, Part... parts) {
        var event = SOUNDS.register("entity." + name, () -> SoundEvent.createVariableRangeEvent(Aetherworks.id("entity." + name)));
        TarnishSounds.VOICES.add(new Voice(event, subtitle, List.of(parts)));
        return event;
    }

    private FinaleSounds() {}
}
