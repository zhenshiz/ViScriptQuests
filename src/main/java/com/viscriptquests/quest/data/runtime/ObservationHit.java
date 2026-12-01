package com.viscriptquests.quest.data.runtime;

import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

/** 标识当前世界里的一个实际命中对象。 */
public record ObservationHit(boolean entity, long id) {
    /**
     * 获取命中对象的标识。
     *
     * @param hit 准星的命中结果
     * @return 方块位置或实体 ID 对应的标识，未命中时返回 <code>null</code>
     */
    public static @Nullable ObservationHit from(@Nullable HitResult hit) {
        if (hit instanceof EntityHitResult entityHit && entityHit.getEntity().isAlive()) {
            return new ObservationHit(true, entityHit.getEntity().getId());
        }
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            return new ObservationHit(false, blockHit.getBlockPos().asLong());
        }
        return null;
    }
}
