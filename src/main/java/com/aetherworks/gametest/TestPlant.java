package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.structure.FixedPattern;
import com.aetherworks.structure.Plant;
import com.aetherworks.structure.PlantBlockEntity;
import com.aetherworks.structure.PlantControllerBlock;
import com.aetherworks.structure.PortMode;
import com.aetherworks.structure.StructureContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHooks;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

/**
 * A structure that does nothing, to test what all of them share: three by three, with a middle layer that is there one to
 * four times. Its block only exists while game tests run, so no world can ever hold one.
 */
final class TestPlant extends PlantBlockEntity {
    static final int MAX_PORTS = 3;
    static final PortMode FLUIDS = new PortMode("test_fluids", false, true, false);
    static final FixedPattern PATTERN = FixedPattern.builder('T')
            .layer("CCC", "CCC", "CTC")
            .repeat(1, 4, 'm', "GCG", "C.C", "GmG")
            .layer("CCC", "CCC", "CCC")
            .key('C', s -> s.is(StructureContent.PLANT_CASING.get()) || s.is(StructureContent.PLANT_PORT.get()), StructureContent.PLANT_CASING)
            .key('m', StructureContent.AETHERGLASS)
            .key('G', s -> s.is(StructureContent.PLANT_CASING.get()) || s.is(StructureContent.AETHERGLASS.get()), StructureContent.AETHERGLASS)
            .limit(s -> s.is(StructureContent.PLANT_PORT.get()), n -> MAX_PORTS)
            .build();

    static Block block;
    private static BlockEntityType<TestPlant> type;

    final List<FluidTank> tanks = Stream.generate(() -> new FluidTank(16_000)).limit(3).toList();
    int worked;
    /** Done instead of nothing. Whether it works is what it answers. */
    BooleanSupplier job = () -> false;

    TestPlant(BlockPos pos, BlockState state) {
        super(type, pos, state, Plant.REFINERY, 100_000, 1);
    }

    /** Three different fluids, 4,000 mB each. */
    void fill() {
        var fluids = List.of(ModFluids.of(AetherMaterial.CHLORINE), ModFluids.LIQUID_AETHER, ModFluids.of(AetherMaterial.HYDROGEN));
        for (int i = 0; i < 3; i++) tanks.get(i).fill(fluids.get(i).stack(4000), IFluidHandler.FluidAction.EXECUTE);
    }

    int fluid() {
        return tanks.stream().mapToInt(FluidTank::getFluidAmount).sum();
    }

    @Override protected FixedPattern pattern() { return PATTERN; }
    @Override protected List<FluidTank> tanks() { return tanks; }
    @Override protected boolean acceptsOwn(int slot, ItemStack stack) { return true; }
    @Override public List<PortMode> portModes() { return List.of(PortMode.ALL, FLUIDS); }
    @Override public IItemHandler items(PortMode mode, Direction side) { return items; }
    @Override public IEnergyStorage energy(PortMode mode, Direction side) { return energy.view(true, false); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return null; }

    @Override
    protected boolean work(ServerLevel level) {
        worked++;
        return job.getAsBoolean();
    }

    @Override
    public IFluidHandler fluids(PortMode mode, Direction side) {
        return new IFluidHandler() {
            @Override public int getTanks() { return tanks.size(); }
            @Override public FluidStack getFluidInTank(int tank) { return tanks.get(tank).getFluid(); }
            @Override public int getTankCapacity(int tank) { return tanks.get(tank).getCapacity(); }
            @Override public boolean isFluidValid(int tank, FluidStack stack) { return true; }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                for (FluidTank tank : tanks) if (FluidStack.isSameFluidSameComponents(tank.getFluid(), resource)) return tank.fill(resource, action);
                return 0;
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                for (FluidTank tank : tanks) if (FluidStack.isSameFluidSameComponents(tank.getFluid(), resource)) return tank.drain(resource, action);
                return FluidStack.EMPTY;
            }

            @Override
            public FluidStack drain(int max, FluidAction action) {
                for (FluidTank tank : tanks) if (!tank.isEmpty()) return tank.drain(max, action);
                return FluidStack.EMPTY;
            }
        };
    }

    @EventBusSubscriber(modid = Aetherworks.MODID)
    static final class Registration {
        @SubscribeEvent
        static void register(RegisterEvent event) {
            if (!GameTestHooks.isGametestServer()) return;
            event.register(Registries.BLOCK, Aetherworks.id("test_plant"),
                    () -> block = new PlantControllerBlock(() -> type, StructureContent.litPlating().noLootTable()));
            event.register(Registries.BLOCK_ENTITY_TYPE, Aetherworks.id("test_plant"),
                    () -> type = BlockEntityType.Builder.of(TestPlant::new, block).build(null));
        }

        private Registration() {}
    }
}
