package com.aetherworks.everwell;

import com.aetherworks.Aetherworks;
import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.node.NodeType;
import com.aetherworks.reactor.ReactorAccess;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.aetherworks.ritual.RitualEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** The Everwell, and the kind of ingredient that its ritual asks for. */
public final class EverwellContent {
    /** The altar must stand this close to a reactor that runs at 100%. */
    public static final int REACTOR_RANGE = 48;
    /** The node that the ritual uses up. */
    public static final NodeType NODE_TYPE = NodeType.BRIGHT;
    public static final int NODE_CAPACITY = 12_000;
    /** Name of the ritual, and of the advancement for having an Everwell. */
    public static final String RITUAL = "everwell", ADVANCEMENT = "nothing_left_to_prove";

    private static final DeferredRegister<IngredientType<?>> INGREDIENTS = DeferredRegister.create(NeoForgeRegistries.Keys.INGREDIENT_TYPES, Aetherworks.MODID);

    /** Needs no special tool, because a player who digs it up by hand must not lose it. */
    public static final DeferredBlock<EverwellBlock> EVERWELL = ModBlocks.BLOCKS.registerBlock("everwell", EverwellBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(5f, 3_600_000f).sound(SoundType.AMETHYST).lightLevel(s -> 15).noOcclusion()
                    .isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    public static final DeferredItem<EverwellItem> ITEM = ModItems.ITEMS.registerItem("everwell", p -> new EverwellItem(EVERWELL.get(), p),
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final Supplier<BlockEntityType<EverwellBlockEntity>> EVERWELL_BE = ModContent.BLOCK_ENTITIES.register("everwell",
            () -> BlockEntityType.Builder.of(EverwellBlockEntity::new, EVERWELL.get()).build(null));
    public static final Supplier<MenuType<EverwellMenu>> MENU = ModContent.MENUS.register("everwell", () -> IMenuTypeExtension.create(EverwellMenu::fromNetwork));
    /** What the slider was set to, in percent. An item without it is set to 100. */
    public static final Supplier<DataComponentType<Integer>> OUTPUT = ModContent.COMPONENTS.registerComponentType("everwell_output",
            b -> b.persistent(ExtraCodecs.intRange(0, 100)).networkSynchronized(ByteBufCodecs.VAR_INT));
    public static final Supplier<IngredientType<NodeIngredient>> NODE_INGREDIENT = INGREDIENTS.register("everwell_node", () -> new IngredientType<>(NodeIngredient.CODEC));

    /** Called from the mod constructor, before the shared registers are attached. */
    public static void register(IEventBus modBus) {
        INGREDIENTS.register(modBus);
        modBus.addListener(EverwellContent::capabilities);
        RitualEffects.register(RitualRecipe.Effect.EVERWELL, new Making());
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CoreEnergy.BLOCK, EVERWELL_BE.get(), EverwellBlockEntity::energy);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, EVERWELL_BE.get(), (well, side) -> well.fluid);
    }

    /**
     * Leaves the result on the altar, as an ordinary ritual does, but needs a reactor. That is asked only at the start: a
     * reactor that stops halfway, or has not loaded yet after a restart, would cost the player the coronium.
     */
    private static final class Making implements RitualEffects.RitualEffect {
        @Nullable
        @Override
        public Component obstacle(ServerLevel level, BlockPos altar, RitualRecipe recipe) {
            return ReactorAccess.runningNear(level, altar, REACTOR_RANGE) == null ? RitualEffects.message("everwell_needs_reactor", REACTOR_RANGE) : null;
        }

        @Nullable
        @Override
        public Component perform(ServerLevel level, BlockPos altar, RitualRecipe recipe) {
            return null;
        }

        @Override
        public ItemStack remains(RitualRecipe recipe) {
            return recipe.result().copy();
        }
    }

    private EverwellContent() {}
}
