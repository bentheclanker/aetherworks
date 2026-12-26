package com.aetherworks.archive.craft;

import com.aetherworks.archive.Amount;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What a blueprint describes. It never holds a real item. Whatever comes from a save or a packet is checked by
 * {@link #problem}, so a wrong one cannot exist.
 */
public sealed interface BlueprintData {
    int GRID = 9, MAX_INPUTS = 9, MAX_OUTPUTS = 6;
    long MAX_AMOUNT = 1_000_000;

    Codec<BlueprintData> CODEC = Codec.STRING.validate(kind -> kind.equals(Crafting.KIND) || kind.equals(Processing.KIND) ? DataResult.success(kind) : DataResult.error(() -> "an unknown kind of blueprint: " + kind))
            .<BlueprintData>dispatch("kind", BlueprintData::kind, kind -> kind.equals(Crafting.KIND) ? Crafting.CODEC : Processing.CODEC)
            .validate(data -> data.problem() == null ? DataResult.success(data) : DataResult.error(data::problem));

    StreamCodec<RegistryFriendlyByteBuf, BlueprintData> STREAM_CODEC = StreamCodec.of((buffer, data) -> {
        buffer.writeBoolean(data instanceof Crafting);
        if (data instanceof Crafting crafting) Crafting.STREAM_CODEC.encode(buffer, crafting);
        else Processing.STREAM_CODEC.encode(buffer, (Processing) data);
    }, buffer -> {
        BlueprintData data = buffer.readBoolean() ? Crafting.STREAM_CODEC.decode(buffer) : Processing.STREAM_CODEC.decode(buffer);
        if (data.problem() != null) throw new DecoderException(data.problem());
        return data;
    });

    String kind();

    /** What one run uses up. Equal kinds are added together. */
    List<Amount> inputs();

    /** What one run gives, the main thing first. What a crafting recipe leaves in the grid is not listed. */
    List<Amount> outputs();

    /** What is wrong with it, or null. Whether its recipe still exists is not looked at. */
    String problem();

    /**
     * A recipe of the crafting table.
     *
     * @param recipe      which one it was
     * @param grid        nine places row by row, some of them empty
     * @param substitutes whether anything else that the recipe accepts may be used
     */
    record Crafting(ResourceLocation recipe, List<Optional<ItemKey>> grid, Amount result, boolean substitutes) implements BlueprintData {
        static final String KIND = "crafting";
        static final MapCodec<Crafting> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                ResourceLocation.CODEC.fieldOf("recipe").forGetter(Crafting::recipe),
                ExtraCodecs.optionalEmptyMap(ItemKey.CODEC).listOf().fieldOf("grid").forGetter(Crafting::grid),
                Amount.CODEC.fieldOf("result").forGetter(Crafting::result),
                Codec.BOOL.optionalFieldOf("substitutes", false).forGetter(Crafting::substitutes)
        ).apply(i, Crafting::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Crafting> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Crafting::recipe,
                ByteBufCodecs.optional(ItemKey.STREAM_CODEC).apply(ByteBufCodecs.list(GRID)), Crafting::grid,
                Amount.STREAM_CODEC, Crafting::result,
                ByteBufCodecs.BOOL, Crafting::substitutes, Crafting::new);

        public Crafting {
            grid = List.copyOf(grid);
        }

        @Override
        public String kind() {
            return KIND;
        }

        @Override
        public List<Amount> inputs() {
            Map<ArchiveKey, Long> sum = new LinkedHashMap<>();
            for (var key : grid) key.ifPresent(k -> sum.merge(k, 1L, Long::sum));
            return sum.entrySet().stream().map(e -> new Amount(e.getKey(), e.getValue())).toList();
        }

        @Override
        public List<Amount> outputs() {
            return List.of(result);
        }

        @Override
        public String problem() {
            return grid.size() != GRID ? "a grid of " + grid.size() : grid.stream().allMatch(Optional::isEmpty) ? "an empty grid"
                    : result.key().isFluid() || result.amount() > MAX_AMOUNT ? "a wrong result" : null;
        }
    }

    /**
     * Work of a machine.
     *
     * @param machine  id of the block that has to do it, or empty for any that takes the things
     * @param catalyst what must already lie in the machine, such as a die
     */
    record Processing(List<Amount> inputs, List<Amount> outputs, Optional<ResourceLocation> machine, Optional<ItemKey> catalyst) implements BlueprintData {
        static final String KIND = "processing";
        static final MapCodec<Processing> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Amount.CODEC.listOf().fieldOf("inputs").forGetter(Processing::inputs),
                Amount.CODEC.listOf().fieldOf("outputs").forGetter(Processing::outputs),
                ResourceLocation.CODEC.optionalFieldOf("machine").forGetter(Processing::machine),
                ItemKey.CODEC.optionalFieldOf("catalyst").forGetter(Processing::catalyst)
        ).apply(i, Processing::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Processing> STREAM_CODEC = StreamCodec.composite(
                Amount.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_INPUTS)), Processing::inputs,
                Amount.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_OUTPUTS)), Processing::outputs,
                ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), Processing::machine,
                ByteBufCodecs.optional(ItemKey.STREAM_CODEC), Processing::catalyst, Processing::new);

        public Processing {
            inputs = List.copyOf(inputs);
            outputs = List.copyOf(outputs);
        }

        @Override
        public String kind() {
            return KIND;
        }

        @Override
        public String problem() {
            if (inputs.isEmpty() || inputs.size() > MAX_INPUTS) return inputs.size() + " inputs";
            if (outputs.isEmpty() || outputs.size() > MAX_OUTPUTS) return outputs.size() + " outputs";
            for (List<Amount> side : List.of(inputs, outputs)) {
                if (side.stream().anyMatch(a -> a.amount() > MAX_AMOUNT)) return "too large an amount";
                if (side.stream().map(Amount::key).distinct().count() != side.size()) return "the same thing twice";
            }
            return null;
        }
    }
}
