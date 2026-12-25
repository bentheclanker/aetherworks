package com.aetherworks.network;

import com.aetherworks.network.PipeBlockEntity.Target;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * There is one block for each conduit item. It starts with that conduit, and others can join it: what the block really
 * holds is up to its {@link PipeBlockEntity}.
 */
public class PipeBlock extends BaseEntityBlock {
    public final PipeKind kind;
    public final ConduitTier tier;

    public PipeBlock(PipeKind kind, ConduitTier tier, Properties properties) {
        super(properties);
        this.kind = kind;
        this.tier = tier;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(p -> new PipeBlock(kind, tier, p));
    }

    @Nullable
    static PipeBlockEntity bundle(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PipeBlockEntity bundle ? bundle : null;
    }

    // ---- Shape and signals ----

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        PipeBlockEntity bundle = bundle(level, pos);
        return bundle == null ? Block.box(5, 5, 5, 11, 11, 11) : bundle.shape();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    /** The direction is seen from the block that asks. */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        PipeBlockEntity bundle = bundle(level, pos);
        return bundle == null ? 0 : bundle.emitted(direction.getOpposite());
    }

    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return getSignal(state, level, pos, direction);
    }

    /** Redstone dust only turns towards redstone conduits. */
    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, @Nullable Direction direction) {
        PipeBlockEntity bundle = bundle(level, pos);
        Conduit redstone = bundle == null || direction == null ? null : bundle.conduit(PipeKind.REDSTONE);
        return redstone != null && redstone.joins(direction.getOpposite());
    }

    // ---- Changes around it ----

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        super.neighborChanged(state, level, pos, block, from, moved);
        PipeBlockEntity bundle = level.isClientSide ? null : bundle(level, pos);
        if (bundle == null) return;
        bundle.refresh();
        if (bundle.conduit(PipeKind.REDSTONE) != null) bundle.scheduleUpdate();
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        PipeBlockEntity bundle = bundle(level, pos);
        if (bundle != null) bundle.update();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        PipeBlockEntity bundle = bundle(level, pos);
        if (bundle != null) bundle.refresh();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        PipeNetworks.invalidate(level, pos);
        PipeNetworks.wakeLinked(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        PipeBlockEntity bundle = bundle(level, pos);
        if (bundle != null && bundle.swapping) return;
        Conduit redstone = bundle == null ? null : bundle.conduit(PipeKind.REDSTONE);
        super.onRemove(state, level, pos, newState, moved);
        PipeNetworks.invalidate(level, pos);
        PipeNetworks.wakeLinked(level, pos);
        if (redstone != null && !state.is(newState.getBlock())) bundle.releaseSignals(redstone);
    }

    // ---- Taking it apart ----

    @Nullable
    private static Target looksAt(PipeBlockEntity bundle, @Nullable HitResult hit) {
        return hit instanceof BlockHitResult at && at.getBlockPos().equals(bundle.getBlockPos()) ? bundle.target(at.getLocation(), at.getDirection()) : null;
    }

    /** Breaks the facade first, then only the conduit that the player looks at, until one is left. */
    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player, boolean willHarvest, FluidState fluid) {
        PipeBlockEntity bundle = bundle(level, pos);
        if (bundle == null || bundle.facade() == null && bundle.conduits().size() < 2) return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
        if (level.isClientSide) return false;
        ItemStack drop;
        if (bundle.facade() != null) {
            bundle.setFacade(null);
            drop = new ItemStack(ModItems.FACADE.get());
        } else {
            Target target = looksAt(bundle, player.pick(player.blockInteractionRange() + 1, 1, false));
            Conduit conduit = target == null ? bundle.first() : target.conduit();
            drop = conduit.asItem();
            bundle.remove(conduit.kind);
        }
        if (willHarvest) popResource(level, pos, drop);
        return false;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof PipeBlockEntity bundle ? bundle.drops() : super.getDrops(state, params);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult hit, LevelReader level, BlockPos pos, Player player) {
        PipeBlockEntity bundle = bundle(level, pos);
        Target target = bundle == null || bundle.facade() != null ? null : looksAt(bundle, hit);
        return target == null ? super.getCloneItemStack(state, hit, level, pos, player) : target.conduit().asItem();
    }

    // ---- Tools ----

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        boolean wrench = stack.is(ModItems.WRENCH.get()), filter = stack.is(ModItems.PIPE_FILTER.get()), facade = stack.is(ModItems.FACADE.get());
        PipeBlockEntity bundle = bundle(level, pos);
        if (!wrench && !filter && !facade || bundle == null || !player.mayBuild()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        Target target = bundle.target(hit.getLocation(), hit.getDirection());
        if (facade) useFacade(stack, bundle, player);
        else if (filter) useFilter(target, player);
        else if (player.isSecondaryUseActive()) {
            var mode = target.conduit().cycleMode(target.side());
            player.displayClientMessage(Component.translatable("message.aetherworks.side", where(target), mode.text(target.conduit().kind)), true);
        } else ConduitMenu.open(player, target);
        return ItemInteractionResult.CONSUME;
    }

    private static Component where(Target target) {
        return Component.translatable("message.aetherworks.conduit_side", target.conduit().asItem().getHoverName(),
                Component.translatable("message.aetherworks.direction." + target.side().getName()));
    }

    private static void useFilter(Target target, Player player) {
        ItemStack sample = player.getOffhandItem();
        PipeKind kind = target.conduit().kind;
        Component message;
        if (!kind.hasFilter()) message = Component.translatable("message.aetherworks.filter_none", target.conduit().asItem().getHoverName());
        else if (kind == PipeKind.FLUID && !sample.isEmpty() && FluidUtil.getFluidContained(sample).isEmpty())
            message = Component.translatable("message.aetherworks.filter_no_fluid", sample.getHoverName());
        else {
            target.conduit().setFilter(target.side(), sample.copyWithCount(sample.isEmpty() ? 0 : 1));
            message = sample.isEmpty() ? Component.translatable("message.aetherworks.filter_cleared", where(target))
                    : Component.translatable("message.aetherworks.filter_set", where(target), sample.getHoverName());
        }
        player.displayClientMessage(message, true);
    }

    private static void useFacade(ItemStack stack, PipeBlockEntity bundle, Player player) {
        BlockState look = player.getOffhandItem().getItem() instanceof BlockItem item ? item.getBlock().defaultBlockState() : null;
        if (look == null || !canImitate(look)) {
            player.displayClientMessage(Component.translatable("message.aetherworks.facade_sample"), true);
            return;
        }
        if (bundle.facade() == null) stack.consume(1, player);
        bundle.setFacade(look);
        bundle.getLevel().playSound(null, bundle.getBlockPos(), look.getSoundType().getPlaceSound(), net.minecraft.sounds.SoundSource.BLOCKS, 1, 1);
    }

    /** Only plain full blocks, because nothing else can hide a conduit. */
    public static boolean canImitate(BlockState look) {
        return look.getRenderShape() == RenderShape.MODEL && !look.hasBlockEntity() && !(look.getBlock() instanceof PipeBlock)
                && Block.isShapeFullBlock(look.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PipeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModContent.PIPE_BE.get(), PipeBlockEntity::serverTick);
    }
}
