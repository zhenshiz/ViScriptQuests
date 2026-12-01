package com.viscriptquests.quest.data.task;

import com.viscript_lib.util.item.ItemStackCompareMode;
import com.viscript_lib.util.item.ItemUtil;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

final class TaskTagHelper {
    private TaskTagHelper() {
    }

    static boolean hasItems(String tagId) {
        var members = itemMembers(tagId);
        return members != null && members.size() > 0;
    }

    static boolean matchesItem(ItemStack stack, String tagId) {
        var id = parseId(tagId);
        return id != null && stack != null && !stack.isEmpty() && stack.is(TagKey.create(Registries.ITEM, id));
    }

    static boolean matchesBlock(BlockState state, String tagId) {
        var id = parseId(tagId);
        return id != null && state != null && state.is(TagKey.create(Registries.BLOCK, id));
    }

    static boolean matchesEntityType(EntityType<?> type, String tagId) {
        var id = parseId(tagId);
        return id != null && type.is(TagKey.create(Registries.ENTITY_TYPE, id));
    }

    static int countItems(ServerPlayer player, String tagId) {
        var members = itemMembers(tagId);
        if (player == null || members == null) return 0;
        int count = 0;
        for (var member : members) {
            long available = ItemUtil.getItemForPlayerCount(player, member.value().getDefaultInstance(),
                    ItemStackCompareMode.INCLUDE_COMPONENTS, List.of());
            if (available >= Integer.MAX_VALUE - count) return Integer.MAX_VALUE;
            count += (int) Math.max(0L, available);
        }
        return count;
    }

    static boolean removeItems(ServerPlayer player, String tagId, int count) {
        var members = itemMembers(tagId);
        if (player == null || members == null || members.size() == 0) return false;
        if (count <= 0) return true;
        if (countItems(player, tagId) < count) return false;
        long remaining = count;
        for (var member : members) {
            remaining = ItemUtil.removeItemForPlayer(player, member.value().getDefaultInstance(), remaining,
                    ItemStackCompareMode.INCLUDE_COMPONENTS, List.of());
            if (remaining <= 0) return true;
        }
        return false;
    }

    static ItemStack itemIcon(String tagId) {
        var members = itemMembers(tagId);
        return members == null ? ItemStack.EMPTY : members.stream()
                .map(member -> member.value().getDefaultInstance())
                .filter(stack -> !stack.isEmpty())
                .findFirst().orElse(ItemStack.EMPTY);
    }

    static ItemStack blockIcon(String tagId) {
        var id = parseId(tagId);
        if (id == null) return ItemStack.EMPTY;
        return BuiltInRegistries.BLOCK.getTag(TagKey.create(Registries.BLOCK, id)).stream()
                .flatMap(HolderSet::stream)
                .map(member -> member.value().asItem().getDefaultInstance())
                .filter(stack -> !stack.isEmpty())
                .findFirst().orElse(ItemStack.EMPTY);
    }

    static Component displayName(String tagId) {
        var id = parseId(tagId);
        return Component.literal("#" + (id == null ? normalize(tagId) : id.toString()));
    }

    private static HolderSet.Named<Item> itemMembers(String tagId) {
        var id = parseId(tagId);
        return id == null ? null : BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, id)).orElse(null);
    }

    private static ResourceLocation parseId(String tagId) {
        return ResourceLocation.tryParse(normalize(tagId));
    }

    private static String normalize(String tagId) {
        String value = tagId == null ? "" : tagId.trim();
        return value.startsWith("#") ? value.substring(1).trim() : value;
    }
}
