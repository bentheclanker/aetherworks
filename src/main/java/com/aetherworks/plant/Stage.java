package com.aetherworks.plant;

import com.mojang.serialization.Codec;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

/** How far a lane works up its ore. Each stage needs one part more in the lane than the one before. */
public enum Stage implements StringRepresentable {
    CRUSH("crush"), WASH("wash"), LEACH("leach");

    public static final Codec<Stage> CODEC = StringRepresentable.fromEnum(Stage::values);

    public final String id;

    Stage(String id) {
        this.id = id;
    }

    /** Parts that a lane needs for it, from the front to the back. */
    public int parts() {
        return ordinal() + 1;
    }

    public Component text() {
        return Component.translatable("gui.aetherworks.ore_plant.stage." + id);
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
