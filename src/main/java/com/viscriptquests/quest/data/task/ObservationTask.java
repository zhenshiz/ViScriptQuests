package com.viscriptquests.quest.data.task;

import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.viscriptquests.quest.data.DisplayIcon;
import com.viscriptquests.quest.data.ObservationTargetType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** 要求玩家用准星持续观察同一个方块或实体的任务目标。 */
@LDLRegister(name = "observation_task", registry = ITask.ID)
public class ObservationTask extends ITask {
    public static final int DEFAULT_DURATION_SECONDS = 3;
    public static final String DEFAULT_ENTITY_TYPE = "minecraft:pig";

    @Persisted
    public ObservationTargetType targetType = ObservationTargetType.BLOCK;
    @Persisted
    public Block block = Blocks.STONE;
    @Persisted
    public String entityType = DEFAULT_ENTITY_TYPE;
    @Persisted
    public int durationSeconds = DEFAULT_DURATION_SECONDS;

    /**
     * 检查准星命中对象是否符合观察目标。
     *
     * @param level 命中结果所属的世界
     * @param hit 准星的命中结果
     * @return 命中结果是否匹配配置的方块或实体类型
     */
    public boolean matches(Level level, HitResult hit) {
        if (targetType == ObservationTargetType.ENTITY) {
            return hit instanceof EntityHitResult entityHit && entityHit.getEntity().isAlive()
                    && BuiltInRegistries.ENTITY_TYPE.getKey(entityHit.getEntity().getType()).equals(entityTypeId());
        }
        return hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK
                && level.getBlockState(blockHit.getBlockPos()).is(block);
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
        return Component.translatable("viscript_quests.task_hint.observation_task",
                targetType == ObservationTargetType.ENTITY ? entityDisplayName() : block.getName(),
                Math.max(1, durationSeconds));
    }

    @Override
    public DisplayIcon getDisplayIcon() {
        return DisplayIcon.item(Items.SPYGLASS.getDefaultInstance());
    }

    private Component entityDisplayName() {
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
