package com.aetherworks.archive;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.block.ShelfBlockEntity;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** /aetherworks cells list (page), and /aetherworks cells restore (id) to get back a lost memory crystal with its contents. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class ArchiveCommand {
    private static final int PER_PAGE = 8;

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(Aetherworks.MODID).then(Commands.literal("cells")
                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("list").executes(c -> list(c.getSource(), 1))
                        .then(Commands.argument("page", IntegerArgumentType.integer(1)).executes(c -> list(c.getSource(), IntegerArgumentType.getInteger(c, "page")))))
                .then(Commands.literal("restore").then(Commands.argument("id", UuidArgument.uuid())
                        .executes(c -> restore(c.getSource(), UuidArgument.getUuid(c, "id")))))));
    }

    /** Only the files of one page are read. */
    private static int list(CommandSourceStack source, int page) {
        CellStore store = CellStore.of(source.getServer());
        List<UUID> all = store.all();
        int pages = Math.max(1, Math.ceilDiv(all.size(), PER_PAGE)), shown = Math.min(page, pages);
        source.sendSuccess(() -> text("list", all.size(), shown, pages), false);
        for (UUID id : all.subList((shown - 1) * PER_PAGE, Math.min(all.size(), shown * PER_PAGE))) {
            CellData data = store.look(id);
            ShelfBlockEntity shelf = store.user(id);
            Component place = shelf == null ? text("unused") : text("in_shelf", shelf.getBlockPos().toShortString(), shelf.getLevel().dimension().location().toString());
            Component name = Component.literal(id.toString()).withStyle(s -> s.withColor(ChatFormatting.AQUA)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/" + Aetherworks.MODID + " cells restore " + id)));
            source.sendSuccess(() -> data == null ? text("unreadable", name)
                    : text("entry", name, BuiltInRegistries.ITEM.get(data.item).getDescription(), data.kinds(), data.used(), place), false);
        }
        return all.size();
    }

    private static int restore(CommandSourceStack source, UUID id) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        ItemStack stack = restored(CellStore.of(source.getServer()), id);
        if (stack == null) {
            source.sendFailure(text("none", id.toString()));
            return 0;
        }
        Component name = stack.getHoverName();
        ItemHandlerHelper.giveItemToPlayer(player, stack);
        source.sendSuccess(() -> text("restored", name, id.toString()), true);
        return 1;
    }

    /** A new crystal with the contents of that id, or null if there are none. While the old one is in use, the new one does nothing. */
    @Nullable
    public static ItemStack restored(CellStore store, UUID id) {
        CellData data = store.look(id);
        if (data == null || !(BuiltInRegistries.ITEM.get(data.item) instanceof CellItem item)) return null;
        ItemStack stack = new ItemStack(item);
        stack.set(ArchiveContent.CELL_LINK.get(), data.summary());
        return stack;
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("message.aetherworks.cells." + key, args);
    }

    private ArchiveCommand() {}
}
