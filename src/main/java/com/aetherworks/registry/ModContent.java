package com.aetherworks.registry;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.DrainHandler;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.fluid.PumpBlockEntity;
import com.aetherworks.fluid.TankBlockEntity;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineMenu;
import com.aetherworks.material.PartItems;
import com.aetherworks.network.ConduitMenu;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.recipe.RitualRecipe;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Shared registers for everything that is not a block, item or fluid. Features add their own entries to these. */
public final class ModContent {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Aetherworks.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Aetherworks.MODID);
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, Aetherworks.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, Aetherworks.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Aetherworks.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Aetherworks.MODID);

    public static final Supplier<BlockEntityType<MachineBlockEntity>> MACHINE_BE = BLOCK_ENTITIES.register("machine", () -> BlockEntityType.Builder
            .of(MachineBlockEntity::new, ModBlocks.MACHINES.values().stream().map(Supplier::get).toArray(Block[]::new)).build(null));
    public static final Supplier<BlockEntityType<PipeBlockEntity>> PIPE_BE = BLOCK_ENTITIES.register("pipe", () -> BlockEntityType.Builder
            .of(PipeBlockEntity::new, ModBlocks.allConduits().toArray(Block[]::new)).build(null));
    public static final Supplier<BlockEntityType<TankBlockEntity>> TANK_BE = BLOCK_ENTITIES.register("tank",
            () -> BlockEntityType.Builder.of(TankBlockEntity::new, ModBlocks.TANK.get()).build(null));
    public static final Supplier<BlockEntityType<PumpBlockEntity>> PUMP_BE = BLOCK_ENTITIES.register("pump",
            () -> BlockEntityType.Builder.of(PumpBlockEntity::new, ModBlocks.PUMP.get()).build(null));

    public static final Supplier<MenuType<MachineMenu>> MACHINE_MENU = MENUS.register("machine", () -> IMenuTypeExtension.create(MachineMenu::fromNetwork));
    public static final Supplier<MenuType<ConduitMenu>> CONDUIT_MENU = MENUS.register("conduit", () -> IMenuTypeExtension.create(ConduitMenu::fromNetwork));

    public static final DeferredHolder<RecipeType<?>, RecipeType<MachineRecipe>> MACHINE_RECIPE = RECIPE_TYPES.register("machine", () -> RecipeType.simple(Aetherworks.id("machine")));
    public static final DeferredHolder<RecipeType<?>, RecipeType<RitualRecipe>> RITUAL_RECIPE = RECIPE_TYPES.register("ritual", () -> RecipeType.simple(Aetherworks.id("ritual")));
    public static final Supplier<RecipeSerializer<MachineRecipe>> MACHINE_SERIALIZER = RECIPE_SERIALIZERS.register("machine", MachineRecipe.Serializer::new);
    public static final Supplier<RecipeSerializer<RitualRecipe>> RITUAL_SERIALIZER = RECIPE_SERIALIZERS.register("ritual", RitualRecipe.Serializer::new);

    /** Contents of a portable tank item. */
    public static final Supplier<DataComponentType<SimpleFluidContent>> FLUID = COMPONENTS.registerComponentType("fluid",
            b -> b.persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC));

    /** Holds every item this mod registers, in registration order. */
    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.aetherworks"))
            .icon(() -> new ItemStack(ModItems.AETHER_CORE.get()))
            .displayItems((params, output) -> ModItems.ITEMS.getEntries().forEach(e -> output.accept(e.get())))
            .build());

    public static void register(IEventBus bus) {
        ModFluids.register(bus);
        ModBlocks.BLOCKS.register(bus);
        ModItems.ITEMS.register(bus);
        for (var register : new DeferredRegister<?>[]{BLOCK_ENTITIES, MENUS, RECIPE_TYPES, RECIPE_SERIALIZERS, COMPONENTS, TABS}) register.register(bus);
        bus.addListener(ModContent::capabilities);
    }

    /** Loads the shared content classes in creative tab order, before the registers are attached. */
    public static void init() {
        ModItems.init();
        ModBlocks.init();
        MaterialItems.init();
        PartItems.init();
        OilFluids.init();
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, MACHINE_BE.get(), MachineBlockEntity::energyView);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MACHINE_BE.get(), MachineBlockEntity::itemView);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, MACHINE_BE.get(), MachineBlockEntity::fluidView);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, PIPE_BE.get(), PipeBlockEntity::energyView);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PIPE_BE.get(), PipeBlockEntity::itemView);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PIPE_BE.get(), PipeBlockEntity::fluidView);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, TANK_BE.get(), (be, side) -> be.tank);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PUMP_BE.get(), (be, side) -> be.tank);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, PUMP_BE.get(), (be, side) -> be.energy.view(true, false));
        event.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, be, side) -> new DrainHandler(level, pos), ModBlocks.DRAIN.get());
        for (var fluid : ModFluids.all())
            event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> new FluidBucketWrapper(stack), fluid.bucket().get());
    }

    private ModContent() {}
}
