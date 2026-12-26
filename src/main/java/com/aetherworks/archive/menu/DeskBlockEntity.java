package com.aetherworks.archive.menu;

import com.aetherworks.archive.Archive;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.Listener;
import com.aetherworks.archive.block.ArchiveBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/** An Archive Desk: a window into the archive. It stores nothing and does nothing by itself. */
public class DeskBlockEntity extends ArchiveBlockEntity implements TerminalHost {
    public static final int UPKEEP = 2;

    /** Only hears when the archive starts or stops, for the light of the screen. */
    private final Listener light = new Listener() {
        @Override public void changed(ArchiveKey key, long total) {}
        @Override public void reset() { lookSoon(); }
        @Override public Set<ArchiveKey> keys() { return Set.of(); }
    };

    public DeskBlockEntity(BlockPos pos, BlockState state) {
        this(DeskContent.DESK_BE.get(), pos, state);
    }

    protected DeskBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    private void lookSoon() {
        if (level instanceof ServerLevel server && !isRemoved()) server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
    }

    @Override
    protected void connected(@Nullable Archive before, @Nullable Archive now) {
        if (before != null) before.forget(light);
        if (now != null) now.listen(light);
        lookSoon();
    }

    /** The archive may have stopped while this was not loaded. */
    @Override
    public void onLoad() {
        super.onLoad();
        lookSoon();
    }

    @Override
    public int upkeep() {
        return UPKEEP;
    }

    @Override
    public boolean stillValid(Player player) {
        return !isRemoved() && player.canInteractWithBlock(worldPosition, 4);
    }

    TerminalMenu menu(int id, Inventory inventory) {
        return new TerminalMenu(DeskContent.DESK_MENU.get(), id, inventory, this);
    }

    void open(Player player) {
        TerminalMenu.open(player, getBlockState().getBlock().getName(), this::menu);
    }
}
