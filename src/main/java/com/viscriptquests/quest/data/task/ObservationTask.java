package com.viscriptquests.quest.data.task;

import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.viscriptquests.quest.data.BlockTargetType;
import com.viscriptquests.quest.data.DisplayIcon;
import com.viscriptquests.quest.data.ObservationEntityTargetType;
import com.viscriptquests.quest.data.ObservationTargetType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** 要求玩家用准星持续观察同一个方块或实体的任务目标。 */
@LDLRegister(name = "observation_task", registry = ITask.ID)
public class ObservationTask extends ITask {
    public static final int DEFAULT_DURATION_SECONDS = 3;
    public static final String DEFAULT_BLOCK_TAG = "minecraft:logs";
    public static final String DEFAULT_ENTITY_TYPE = "minecraft:pig";
    public static final String DEFAULT_ENTITY_TYPE_TAG = "minecraft:undead";

    @Persisted
    public ObservationTargetType targetType = ObservationTargetType.BLOCK;
    @Persisted
    public BlockTargetType blockTargetType = BlockTargetType.BLOCK;
    @Persisted
    public Block block = Blocks.STONE;
    @Persisted
    public String blockTag = DEFAULT_BLOCK_TAG;
    @Persisted
    public ObservationEntityTargetType entityTargetType = ObservationEntityTargetType.ENTITY;
    @Persisted
    public String entityType = DEFAULT_ENTITY_TYPE;
    @Persisted
    public String entityTypeTag = DEFAULT_ENTITY_TYPE_TAG;
    @Persisted
    public String entityCommandTag = "";
    @Persisted
    public int durationSeconds = DEFAULT_DURATION_SECONDS;
    @Persisted
    public double observationDistance = 0.0;
    @Persisted
    public String observationText = "";

    /**
     * 检查准星命中对象是否符合观察目标。
     *
     * @param level 命中结果所属的世界
     * @param hit 准星的命中结果
     * @return 命中结果是否匹配配置的方块或实体类型
     */
    public boolean matches(Level level, HitResult hit) {
        if (targetType == ObservationTargetType.ENTITY) {
            return hit instanceof EntityHitResult entityHit && matchesEntity(entityHit.getEntity());
        }
        return hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK
                && matchesBlock(level.getBlockState(blockHit.getBlockPos()));
    }

    /**
     * 获取配置的观察距离。
     *
     * @return 以格为单位的最大距离，未配置有效距离时返回 0
     */
    public double configuredDistance() {
        return Double.isFinite(observationDistance) && observationDistance > 0.0 ? observationDistance : 0.0;
    }

    /**
     * 获取连续观察所需的游戏刻数。
     *
     * @return 配置时长对应的游戏刻数，每秒 20 刻，至少 20 刻
     */
    public long durationTicks() {
        return Math.max(1, durationSeconds) * 20L;
    }

    @Override
    public boolean checkCompletion(ServerPlayer player) {
        return false;
    }

    @Override
    public boolean onComplete(ServerPlayer player) {
        return true;
    }

    @Override
    protected Component getDefaultTaskHint() {
        Component name = targetType == ObservationTargetType.ENTITY ? entityDisplayName() : blockDisplayName();
        int seconds = Math.max(1, durationSeconds);
        String requiredTag = entityCommandTag.trim();
        if (targetType == ObservationTargetType.ENTITY && !requiredTag.isEmpty()) {
            return Component.translatable("viscript_quests.task_hint.observation_task.with_tag",
                    name, seconds, requiredTag);
        }
        return Component.translatable("viscript_quests.task_hint.observation_task", name, seconds);
    }

    @Override
    public DisplayIcon getDisplayIcon() {
        return DisplayIcon.item(Items.SPYGLASS.getDefaultInstance());
    }

    private boolean matchesBlock(BlockState state) {
        return blockTargetType == BlockTargetType.TAG ? TaskTagHelper.matchesBlock(state, blockTag) : state.is(block);
    }

    private boolean matchesEntity(Entity entity) {
        String requiredTag = entityCommandTag.trim();
        if (!entity.isAlive() || (!requiredTag.isEmpty() && !entity.getTags().contains(requiredTag))) {
            return false;
        }
        return switch (entityTargetType) {
            case ANY -> true;
            case ENTITY -> BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).equals(entityTypeId());
            case TAG -> TaskTagHelper.matchesEntityType(entity.getType(), entityTypeTag);
        };
    }

    private Component blockDisplayName() {
        return blockTargetType == BlockTargetType.TAG ? TaskTagHelper.displayName(blockTag) : block.getName();
    }

    private Component entityDisplayName() {
        if (entityTargetType == ObservationEntityTargetType.ANY) {
            return Component.translatable("viscript_quests.observation_entity_target_type.any");
        }
        if (entityTargetType == ObservationEntityTargetType.TAG) {
            return TaskTagHelper.displayName(entityTypeTag);
        }
        ResourceLocation id = entityTypeId();
        if (id == null) {
            return Component.literal(entityType);
        }
        return BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(EntityType::getDescription)
                .orElseGet(() -> Component.literal(entityType));
    }

    private ResourceLocation entityTypeId() {
        return ResourceLocation.tryParse(entityType.trim());
    }
}
