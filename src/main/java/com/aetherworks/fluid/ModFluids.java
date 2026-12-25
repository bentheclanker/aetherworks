package com.aetherworks.fluid;

import com.aetherworks.Aetherworks;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.MaterialKind;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class ModFluids {
    public static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, Aetherworks.MODID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, Aetherworks.MODID);

    public enum Look { SLURRY, MOLTEN, AETHER, LIQUID, GAS, OIL }

    public record Entry(String id, String name, int color, Look look, DeferredHolder<FluidType, FluidType> type,
                        DeferredHolder<Fluid, BaseFlowingFluid.Source> source, DeferredHolder<Fluid, BaseFlowingFluid.Flowing> flowing,
                        DeferredItem<Item> bucket) {
        public FluidStack stack(int amount) {
            return new FluidStack(source.get(), amount);
        }

        public ResourceLocation texture() {
            return Aetherworks.id("block/fluid/" + look.name().toLowerCase(java.util.Locale.ROOT));
        }

        public boolean isGas() {
            return look == Look.GAS;
        }
    }

    private static final List<Entry> ALL = new ArrayList<>();
    public static final Map<AetherMaterial, Entry> DIRTY = new EnumMap<>(AetherMaterial.class);
    public static final Map<AetherMaterial, Entry> CLEAN = new EnumMap<>(AetherMaterial.class);
    public static final Map<AetherMaterial, Entry> MOLTEN = new EnumMap<>(AetherMaterial.class);
    /** The materials that are themselves a liquid or a gas. */
    public static final Map<AetherMaterial, Entry> PLAIN = new EnumMap<>(AetherMaterial.class);
    public static final Entry SLUDGE = register("aether_sludge", "Aether Sludge", 0x4B2A5E, Look.SLURRY, 300, 0);
    public static final Entry LIQUID_AETHER = register("liquid_aether", "Liquid Aether", 0x6FF5E4, Look.AETHER, 300, 12);

    static {
        AetherMaterial.ores().forEach(m -> {
            DIRTY.put(m, register("dirty_" + m.id + "_slurry", "Dirty " + m.displayName + " Slurry", mix(m.color, 0x5A4632, 0.5f), Look.SLURRY, 300, 0));
            CLEAN.put(m, register("clean_" + m.id + "_slurry", "Clean " + m.displayName + " Slurry", mix(m.color, 0xFFFFFF, 0.15f), Look.SLURRY, 300, 0));
        });
        for (AetherMaterial m : AetherMaterial.values())
            if (m.hasOwnMoltenFluid())
                MOLTEN.put(m, register("molten_" + m.id, "Molten " + m.displayName, mix(m.color, 0xFF7A1A, 0.35f), Look.MOLTEN, m.meltingPoint + 273, 13));
        for (AetherMaterial m : AetherMaterial.values())
            if (m.kind.isFluid())
                PLAIN.put(m, register(m.id, m.displayName, m.color, m.kind == MaterialKind.GAS ? Look.GAS : Look.LIQUID, 300, 0));
    }

    /** The fluid of a material that is a liquid or a gas. */
    public static Entry of(AetherMaterial m) {
        Entry entry = PLAIN.get(m);
        if (entry == null) throw new IllegalArgumentException(m + " is not a fluid");
        return entry;
    }

    public static boolean isCleanSlurry(Fluid fluid) {
        return slurry(CLEAN, fluid);
    }

    /** Dirty or clean. */
    public static boolean isSlurry(Fluid fluid) {
        return slurry(CLEAN, fluid) || slurry(DIRTY, fluid);
    }

    private static boolean slurry(Map<AetherMaterial, Entry> kind, Fluid fluid) {
        for (Entry entry : kind.values()) if (entry.source().get() == fluid) return true;
        return false;
    }

    public static List<Entry> all() {
        return List.copyOf(ALL);
    }

    /** Adds a fluid with its bucket. Must run before {@link com.aetherworks.registry.ModContent#register}. */
    static Entry register(String id, String name, int color, Look look, int temperature, int light) {
        var type = TYPES.register(id, () -> new FluidType(FluidType.Properties.create()
                .descriptionId("fluid_type.aetherworks." + id).temperature(temperature).lightLevel(light)
                .density(look == Look.MOLTEN ? 3000 : look == Look.GAS ? -100 : 1200).viscosity(look == Look.MOLTEN ? 6000 : look == Look.GAS ? 200 : 1500)
                .sound(SoundActions.BUCKET_FILL, look == Look.MOLTEN ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL)
                .sound(SoundActions.BUCKET_EMPTY, look == Look.MOLTEN ? SoundEvents.BUCKET_EMPTY_LAVA : SoundEvents.BUCKET_EMPTY)));
        // Suppliers below run after registration, so the holder array is filled by then.
        BaseFlowingFluid.Properties[] props = new BaseFlowingFluid.Properties[1];
        DeferredHolder<Fluid, BaseFlowingFluid.Source> source = FLUIDS.register(id, () -> new BaseFlowingFluid.Source(props[0]));
        DeferredHolder<Fluid, BaseFlowingFluid.Flowing> flowing = FLUIDS.register("flowing_" + id, () -> new BaseFlowingFluid.Flowing(props[0]));
        DeferredItem<Item> bucket = ModItems.ITEMS.registerItem(id + "_bucket", p -> new AetherBucketItem(source.get(), p),
                new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1));
        props[0] = new BaseFlowingFluid.Properties(type, source, flowing).bucket(bucket);
        Entry entry = new Entry(id, name, color, look, type, source, flowing, bucket);
        ALL.add(entry);
        return entry;
    }

    public static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        FLUIDS.register(bus);
    }

    private ModFluids() {}
}
