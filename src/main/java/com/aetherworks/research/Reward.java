package com.aetherworks.research;

import net.minecraft.world.item.ItemStack;

/** What an entry gives, once for each player. The item may be empty, and so may the experience be 0. Copy the item before giving it. */
public record Reward(ItemStack item, int experience) {}
