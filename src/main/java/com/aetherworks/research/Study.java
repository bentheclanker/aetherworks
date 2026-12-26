package com.aetherworks.research;

import com.aetherworks.Aetherworks;
import com.aetherworks.everwell.EverwellContent;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.node.AetherLensItem;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.NodeJarItem;
import com.aetherworks.registry.MaterialItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Studying things with the lens, as the server sees it. {@link #facts} is the same on both sides. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class Study {
    /** How far away things can be studied, in blocks. */
    public static final double NODE_RANGE = 24, RANGE = 16;
    /** How long studying takes. {@link Perk#QUICK_STUDY} holds the shorter time. */
    public static final int TICKS = 20;
    /** The player has moved on a little by the time the packet arrives. */
    private static final double SLACK = 1;
    /** Ticks between two studies. A little less than the shortest time, because packets do not come evenly. */
    public static final int PAUSE = 8;

    /** When each player last studied, in ticks of the server. */
    private static final Map<UUID, Integer> LAST = new HashMap<>();

    /** The client says that the player has looked long enough. Anything that does not fit is ignored. */
    public static void study(ServerPlayer player, Target target) {
        if (!player.isAlive() || player.isSpectator() || player instanceof FakePlayer || !AetherLensItem.isActive(player)) return;
        int now = player.server.getTickCount();
        Integer last = LAST.get(player.getUUID());
        if (last != null && now - last < PAUSE) return;
        LAST.put(player.getUUID(), now);
        if (!canSee(player, target)) return;
        Set<String> facts = facts(player, target);
        if (Research.book(player).facts().containsAll(facts)) return;
        Research.note(player, facts);
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.6f);
    }

    // ---- What there is to learn ----

    /** Everything that an entry may want to know about this target. Empty if there is nothing, or if the target is not there. */
    public static Set<String> facts(Player player, Target target) {
        Set<String> facts = new HashSet<>();
        Level level = player.level();
        switch (target) {
            case Target.Node node -> {
                if (level.isLoaded(node.pos()) && level.getBlockEntity(node.pos()) instanceof NodeBlockEntity found) addNode(found.contents(), facts);
            }
            case Target.Creature creature -> {
                Entity found = level.getEntity(creature.id());
                if (found == null || !found.isAlive()) break;
                ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(found.getType());
                if (id.getNamespace().equals(Aetherworks.MODID)) facts.add(Facts.entity(id.getPath()));
            }
            case Target.Block block -> {
                if (level.isLoaded(block.pos())) addBlock(level.getBlockState(block.pos()), facts);
            }
            case Target.Hand hand -> addItem(otherHand(player), facts);
        }
        facts.removeIf(fact -> !Journal.wants(fact));
        return facts;
    }

    private static void addNode(NodeContents node, Set<String> facts) {
        facts.add(Facts.NODE);
        facts.add(Facts.nodeType(node.type().id));
        facts.add(Facts.essence(node.strongestEssence().id));
        if (node.type() == EverwellContent.NODE_TYPE && node.capacity() >= EverwellContent.NODE_CAPACITY) facts.add(Facts.GREAT_NODE);
    }

    /** An ore of another mod counts as well, if it is in the common tag. */
    private static void addBlock(BlockState state, Set<String> facts) {
        String folder = "ores/";
        state.getTags().map(tag -> tag.location()).filter(tag -> tag.getNamespace().equals("c") && tag.getPath().startsWith(folder))
                .forEach(tag -> facts.add(Facts.ore(tag.getPath().substring(folder.length()))));
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (id.getNamespace().equals(Aetherworks.MODID)) facts.add(Facts.block(id.getPath()));
    }

    private static void addItem(ItemStack stack, Set<String> facts) {
        if (stack.isEmpty()) return;
        Item item = stack.getItem();
        facts.add(Facts.study(BuiltInRegistries.ITEM.getKey(item).toString()));
        NodeContents node = NodeJarItem.contents(stack);
        if (node != null) addNode(node, facts);
        if (item instanceof BlockItem block) {
            Set<String> found = new HashSet<>();
            addBlock(block.getBlock().defaultBlockState(), found);
            // Other blocks have to be found in the world.
            found.stream().filter(fact -> fact.startsWith(Facts.ore(""))).forEach(facts::add);
        }
        for (AetherMaterial material : AetherMaterial.values())
            if (material.hasOreBlock() && MaterialItems.item(material, material.oreDrop()) == item) facts.add(Facts.ore(material.id));
    }

    /** What is held beside the lens. Whoever wears it can study either hand, the main hand first. */
    private static ItemStack otherHand(Player player) {
        Item lens = NodeFeatureContent.LENS.get();
        ItemStack main = player.getMainHandItem(), off = player.getOffhandItem();
        return main.isEmpty() || main.is(lens) ? off.is(lens) ? ItemStack.EMPTY : off : main;
    }

    // ---- Whether the player can see it ----

    private static boolean canSee(ServerPlayer player, Target target) {
        Level level = player.level();
        return switch (target) {
            case Target.Node node -> level.isLoaded(node.pos()) && canSee(player, Vec3.atCenterOf(node.pos()), NODE_RANGE, ClipContext.Block.VISUAL, node.pos());
            case Target.Creature creature -> {
                Entity found = level.getEntity(creature.id());
                yield found != null && found != player && canSee(player, aim(player, found.getBoundingBox()), RANGE, ClipContext.Block.VISUAL, null);
            }
            case Target.Block block -> level.isLoaded(block.pos()) && canSee(player, aim(player, new AABB(block.pos())), RANGE, ClipContext.Block.OUTLINE, block.pos());
            case Target.Hand hand -> true;
        };
    }

    /** Where the player's eyes meet the box, or its middle if they have moved on. */
    private static Vec3 aim(ServerPlayer player, AABB box) {
        Vec3 eye = player.getEyePosition();
        if (box.contains(eye)) return eye;
        return box.clip(eye, eye.add(player.getViewVector(1f).scale(RANGE + SLACK))).orElse(box.getCenter());
    }

    /** @param itself a block that may be in the way, because it is the one that is studied */
    private static boolean canSee(ServerPlayer player, Vec3 at, double range, ClipContext.Block shape, @Nullable BlockPos itself) {
        Vec3 eye = player.getEyePosition();
        double reach = range + SLACK;
        if (eye.distanceToSqr(at) > reach * reach) return false;
        BlockHitResult hit = player.level().clip(new ClipContext(eye, at, shape, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(itself);
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        LAST.clear();
    }

    private Study() {}
}
