package com.aetherworks.node;

import com.aetherworks.config.AetherConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.stream.Stream;

/** Creative only: places a random node that is either all good or all bad. The place decides its essences, as in world generation. */
public final class CreativeNodeItem extends Item {
    private final boolean troubled;

    public CreativeNodeItem(Properties properties, boolean troubled) {
        super(properties);
        this.troubled = troubled;
    }

    /** Every type is equally likely. Ravenous nodes are left out where the settings turn them off. */
    public NodeType pickType(RandomSource random) {
        List<NodeType> types = Stream.of(NodeType.values())
                .filter(t -> t.troubled == troubled && (t != NodeType.RAVENOUS || AetherConfig.RAVENOUS_NODES.get())).toList();
        return types.get(random.nextInt(types.size()));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !player.isCreative()) return InteractionResult.FAIL;
        Level level = context.getLevel();
        return NodeJarItem.placeNode(context, player, (server, pos) -> NodeGenerator.create(server, pos, level.random, pickType(level.random)));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.aetherworks.creative_only").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
