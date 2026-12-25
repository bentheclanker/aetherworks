package com.aetherworks.oil;

import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.machine.EssenceBonus.Effect;
import com.aetherworks.structure.FixedPattern;
import com.aetherworks.structure.Plant;
import com.aetherworks.structure.PortMode;
import com.aetherworks.structure.StructureContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.List;

/** Drills down to the oil field under its chunk, then pumps for as long as anything comes. The controller is the wellhead at the front. */
public class PumpjackBlockEntity extends OilPlantBlockEntity {
    public static final int ENERGY = 100_000, TANK = 16_000, LUBRICANT_TANK = 4_000;
    public static final int METRES_PER_PIPE = 10, DRILL_TICKS = 10, DRILL_ENERGY = 2000, PUMP_ENERGY = 60;
    /** Corruption for a bucket of oil brought up, and of gas burnt off. */
    public static final float CORRUPTION = 0.5f, FLARE_CORRUPTION = 0.3f;
    /** Pressure factor of an empty field, and the least and most of any other. */
    public static final double TRICKLE = 0.1, WEAKEST = 0.25;
    /** Share of brine in the liquid of a field that has nearly run dry. */
    public static final double LATE_BRINE = 0.6;
    /** Speed with lubricant, of which this many ticks use 1 mB. */
    public static final double LUBRICATED = 1.25;
    private static final int LUBRICANT_TICKS = 20;
    public static final int MAX_PORTS = 2;

    static final int DEPTH = 0, TARGET = 1, PRESSURE = 2, LEFT_LOW = 3, LEFT_HIGH = 4, RESERVE_LOW = 5, RESERVE_HIGH = 6, RATE = 7, WELLS = 8;

    public static final PortMode INPUT = new PortMode("oil_input", true, true, true), OIL = new PortMode("oil_crude", false, true, false),
            GAS = new PortMode("oil_gas", false, true, false), BRINE = new PortMode("oil_brine", false, true, false);

    /** From the side: the wellhead, two casings with a post on the first, and a port. The beam moves in the space above. */
    public static final FixedPattern PATTERN = FixedPattern.builder('W')
            .layer("P", "C", "C", "W")
            .layer(".", ".", "S", ".")
            .layer(".", ".", ".", ".")
            .key('P', StructureContent.PLANT_PORT)
            .key('C', s -> s.is(StructureContent.PLANT_CASING.get()) || s.is(StructureContent.PLANT_PORT.get()), StructureContent.PLANT_CASING)
            .key('S', StructureContent.PLANT_CASING)
            .limit(s -> s.is(StructureContent.PLANT_PORT.get()), n -> MAX_PORTS)
            .build();

    public final OilTank lubricant = new OilTank(LUBRICANT_TANK, OilFluids.LUBRICANT, this::setChanged);
    public final OilTank crude = new OilTank(TANK, OilFluids.CRUDE_OIL, this::setChanged);
    public final OilTank blight = new OilTank(TANK, OilFluids.BLIGHT_OIL, this::setChanged);
    public final OilTank gas = new OilTank(TANK, OilFluids.PETROLEUM_GAS, this::setChanged);
    public final OilTank brine = new OilTank(TANK, OilFluids.BRINE, this::setChanged);
    private final List<FluidTank> tanks = List.of(lubricant, crude, blight, gas, brine);

    /** Metres drilled, and thousandths of a tick's work on the next one. */
    private int depth, drilled;
    /** Well pipes in the ground. They come back when the pumpjack is broken. */
    private int pipes;
    /** What is left over of each fluid, in thousandths of a mB, and of the oil that the field is charged for, in quarters. */
    private int oilRest, brineRest, gasRest, fieldRest;
    /** Ticks that the last mB of lubricant still lasts. */
    private int lubricated;
    private double rate;

    /** Turns of the crank, kept by the renderer on clients so that the beam stops where it is. */
    public float turn, turnedAt;

    public PumpjackBlockEntity(BlockPos pos, BlockState state) {
        super(OilContent.PUMPJACK_BE.get(), pos, state, Plant.PUMPJACK, ENERGY, 1);
    }

    @Override
    protected FixedPattern pattern() {
        return PATTERN;
    }

    @Override
    public List<FluidTank> tanks() {
        return tanks;
    }

    @Override
    protected boolean acceptsOwn(int slot, ItemStack stack) {
        return stack.is(OilContent.WELL_PIPE);
    }

    @Override
    protected boolean isOutput(int slot) {
        return false;
    }

    // ---- Work ----

    @Override
    public boolean work(ServerLevel level) {
        rate = 0;
        OilField field = OilFields.at(level, new ChunkPos(worldPosition));
        if (field == null) return status(Status.NO_OIL);
        return status(depth < field.depth() ? drill(level, field) : pump(level, field));
    }

    private Status drill(ServerLevel level, OilField field) {
        int cost = cost(DRILL_ENERGY / DRILL_TICKS);
        if (energy.stored() < cost) return Status.NO_AETHER;
        if (pipes * METRES_PER_PIPE <= depth) {
            if (items.extractItem(0, 1, false).isEmpty()) return Status.NO_PIPE;
            pipes++;
        }
        OilFieldData.of(level).keep(field);
        energy.take(cost, false);
        // Less than a metre in a tick even with every upgrade, but a pack may turn the speed up further.
        drilled += (int) Math.round(1000 * speedFactor());
        while (drilled >= 1000 * DRILL_TICKS && depth < field.depth() && depth < pipes * METRES_PER_PIPE) {
            drilled -= 1000 * DRILL_TICKS;
            depth++;
        }
        if (depth >= field.depth()) {
            drilled = 0;
            level.playSound(null, worldPosition, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.4f, 0.6f);
            level.sendParticles(ParticleTypes.SQUID_INK, worldPosition.getX() + 0.5, worldPosition.getY() + 1.2, worldPosition.getZ() + 0.5, 40, 0.1, 0.3, 0.1, 0.15);
        }
        useEssence(effect -> effect == Effect.FAST);
        if (level.getGameTime() % 10 == 0) {
            BlockState ground = level.getBlockState(worldPosition.below());
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground.isAir() ? Blocks.STONE.defaultBlockState() : ground),
                    worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5, 6, 0.2, 0, 0.2, 0.05);
            level.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.25f, 0.6f);
        }
        setChanged();
        return Status.DRILLING;
    }

    private Status pump(ServerLevel level, OilField field) {
        OilFieldData.Stock stock = OilFieldData.of(level).keep(field);
        boolean blighted = Corruption.get(level, worldPosition) >= Corruption.MUTATION, slick = lubricated > 0 || !lubricant.isEmpty();
        OilTank oilTank = blighted ? blight : crude;
        if (oilTank.getSpace() <= 0 || brine.getSpace() <= 0) return Status.FULL;
        int cost = cost(PUMP_ENERGY);
        if (energy.stored() < cost) return Status.NO_AETHER;

        double pressure = stock.pressure(), salty = Math.max(field.kind().brine, LATE_BRINE * (1 - pressure));
        double liquid = field.flow() * Knob.OIL_FLOW.get() * (pressure > 0 ? WEAKEST + (1 - WEAKEST) * pressure : TRICKLE)
                * stock.share(worldPosition, level.getGameTime()) * speedFactor() * (slick ? LUBRICATED : 1);
        int oilMade = oilRest + (int) Math.round(1000 * liquid * (1 - salty)), brineMade = brineRest + (int) Math.round(1000 * liquid * salty);
        int oil = oilMade / 1000, salt = brineMade / 1000;
        if (oilTank.getSpace() < oil || brine.getSpace() < salt) return Status.FULL;
        oilRest = oilMade % 1000;
        brineRest = brineMade % 1000;
        energy.take(cost, false);
        rate = liquid;
        // Only now, so that a well that stands still leaves the flow to the others.
        stock.pumped(worldPosition, level.getGameTime());

        // An empty field still gives a trickle, which is taken from nothing.
        if (pressure > 0 && oil > 0) {
            int charge = fieldRest + oil * (essence.has(Effect.SPARING_FIELD) ? 3 : 4), wanted = charge / 4, got = stock.take(wanted);
            fieldRest = charge % 4;
            if (got < wanted) oil = Math.min(oil, got);
        }
        oilTank.fill((blighted ? OilFluids.BLIGHT_OIL : OilFluids.CRUDE_OIL).stack(oil), FluidAction.EXECUTE);
        brine.fill(OilFluids.BRINE.stack(salt), FluidAction.EXECUTE);
        int gasMade = gasRest + Math.round(1000 * oil * field.kind().gas), vapour = gasMade / 1000;
        gasRest = gasMade % 1000;
        int burnt = vapour - gas.fill(OilFluids.PETROLEUM_GAS.stack(vapour), FluidAction.EXECUTE);
        pollute(level, CORRUPTION * oil / 1000 + FLARE_CORRUPTION * burnt / 1000);

        if (slick) {
            if (lubricated == 0) {
                lubricant.drain(1, FluidAction.EXECUTE);
                lubricated = LUBRICANT_TICKS;
            }
            lubricated--;
        }
        boolean depleting = pressure > 0 && AetherConfig.OIL_DEPLETES.get();
        useEssence(effect -> effect == Effect.FAST || effect == Effect.SPARING_FIELD && depleting);
        effects(level, gas.getSpace() == 0);
        setChanged();
        return Status.PUMPING;
    }

    private int cost(int base) {
        return (int) Math.ceil(base * energyFactor());
    }

    private void effects(ServerLevel level, boolean burning) {
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 1.1, z = worldPosition.getZ() + 0.5;
        if (burning && level.getGameTime() % 4 == 0) level.sendParticles(ParticleTypes.SMALL_FLAME, x, y, z, 1, 0.05, 0.05, 0.05, 0.01);
        if (level.getGameTime() % 80 == 0) level.playSound(null, worldPosition, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.2f, 0.5f);
        else if (level.getGameTime() % 80 == 40) level.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.2f, 0.5f);
    }

    public int depth() {
        return depth;
    }

    public int pipes() {
        return pipes;
    }

    /** The well must be drilled again, so its pipes come back up. */
    @Override
    protected void dropMore() {
        if (pipes > 0) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), new ItemStack(OilContent.WELL_PIPE.get(), pipes));
        clearMore();
    }

    @Override
    protected void clearMore() {
        pipes = depth = 0;
    }

    /** How much pressure the field still has, once there is a well. */
    @Override
    public int comparatorLevel() {
        if (!(level instanceof ServerLevel server) || pipes == 0) return 0;
        OilFieldData.Stock stock = OilFieldData.of(server).at(new ChunkPos(worldPosition));
        return stock == null || depth < stock.field.depth() ? 0 : 1 + (int) (14 * Math.min(1, stock.pressure()));
    }

    // ---- Ports ----

    @Override
    public List<PortMode> portModes() {
        return List.of(PortMode.ALL, INPUT, OIL, GAS, BRINE);
    }

    @Override
    public IFluidHandler fluids(PortMode mode, Direction side) {
        List<OilTank> in = mode == PortMode.ALL || mode == INPUT ? List.of(lubricant) : List.of();
        List<OilTank> out = mode == PortMode.ALL ? List.of(crude, blight, gas, brine) : mode == OIL ? List.of(crude, blight) : mode == GAS ? List.of(gas) : mode == BRINE ? List.of(brine) : List.of();
        return new PortFluids(in, out);
    }

    // ---- Screen and saving ----

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new PumpjackMenu(id, inventory, this);
    }

    @Override
    public int menuDataCount() {
        return 9;
    }

    @Override
    public int menuData(int index) {
        if (index == DEPTH) return depth;
        if (index == RATE) return (int) Math.min(65535, Math.round(rate * 100));
        ServerLevel server = (ServerLevel) level;
        OilField field = OilFields.at(server, new ChunkPos(worldPosition));
        if (field == null) return 0;
        // Before drilling starts the field is not written down, and then the screen only shows how deep it is.
        OilFieldData.Stock stock = OilFieldData.of(server).at(new ChunkPos(worldPosition));
        return switch (index) {
            case TARGET -> field.depth();
            case PRESSURE -> stock == null ? 1000 : (int) Math.round(1000 * Math.min(1, stock.pressure()));
            case LEFT_LOW -> stock == null ? 0 : (int) (stock.left() / 1000) & 0xFFFF;
            case LEFT_HIGH -> stock == null ? 0 : (int) (stock.left() / 1000) >>> 16;
            case RESERVE_LOW -> stock == null ? 0 : (int) (stock.reserve() / 1000) & 0xFFFF;
            case RESERVE_HIGH -> stock == null ? 0 : (int) (stock.reserve() / 1000) >>> 16;
            case WELLS -> stock == null ? 0 : stock.wells(server.getGameTime());
            default -> 0;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Depth", depth);
        tag.putInt("Drilled", drilled);
        tag.putInt("Pipes", pipes);
        tag.putIntArray("Rest", new int[]{oilRest, brineRest, gasRest, fieldRest});
        tag.putInt("Lubricated", lubricated);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        depth = tag.getInt("Depth");
        drilled = tag.getInt("Drilled");
        pipes = tag.getInt("Pipes");
        int[] rest = tag.getIntArray("Rest");
        if (rest.length == 4) {
            oilRest = rest[0];
            brineRest = rest[1];
            gasRest = rest[2];
            fieldRest = rest[3];
        }
        lubricated = tag.getInt("Lubricated");
    }
}
