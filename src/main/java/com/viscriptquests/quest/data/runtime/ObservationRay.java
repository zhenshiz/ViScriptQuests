package com.viscriptquests.quest.data.runtime;

import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** 在客户端和服务端使用相同的观察射线。 */
public final class ObservationRay {
    private static final double WORLD_DIAGONAL_LIMIT = 4.0 * Level.MAX_LEVEL_SIZE;

    private ObservationRay() {
    }

    /**
     * 获取给定目标使用的距离。
     *
     * @param player 观察者
     * @param entity 是否观察实体
     * @param configuredDistance 正数表示自定义最大距离，0 表示使用玩家的交互属性
     * @return 目标的最大观察距离
     */
    public static double targetDistance(Player player, boolean entity, double configuredDistance) {
        if (configuredDistance > 0.0) {
            return configuredDistance;
        }
        return entity ? player.entityInteractionRange() : player.blockInteractionRange();
    }

    /**
     * 取准星在指定距离内首先命中的方块或实体。射线止于未加载的区块。
     *
     * @param player 观察者
     * @param partialTick 眼睛位置和视角的插值时间
     * @param distance 最大检测距离
     * @return 位于视线最前方的目标，未命中时返回 {@code null}
     */
    public static @Nullable HitResult pick(Player player, float partialTick, double distance) {
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 requestedEnd = eye.add(player.getViewVector(partialTick).scale(Math.min(distance, WORLD_DIAGONAL_LIMIT)));
        Vec3 end = loadedEnd(player.level(), eye, requestedEnd);
        if (end.equals(eye)) {
            return null;
        }

        BlockHitResult blockHit = pickBlock(player, eye, end);
        if (blockHit != null) {
            end = blockHit.getLocation();
        }
        double distanceSquared = eye.distanceToSqr(end);
        var entityHit = ProjectileUtil.getEntityHitResult(player, eye, end,
                player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0),
                entity -> !entity.isSpectator() && entity.isPickable(), distanceSquared);
        return entityHit != null && eye.distanceToSqr(entityHit.getLocation()) < distanceSquared ? entityHit : blockHit;
    }

    private static Vec3 loadedEnd(Level level, Vec3 start, Vec3 end) {
        Vec3 from = new Vec3(start.x / SectionPos.SECTION_SIZE, 0.5, start.z / SectionPos.SECTION_SIZE);
        Vec3 to = new Vec3(end.x / SectionPos.SECTION_SIZE, 0.5, end.z / SectionPos.SECTION_SIZE);
        int chunkX = Mth.floor(from.x);
        int chunkZ = Mth.floor(from.z);
        if (chunkX == Mth.floor(to.x) && chunkZ == Mth.floor(to.z)) {
            return level.getChunkForCollisions(chunkX, chunkZ) == null ? start : end;
        }
        var missing = BlockGetter.traverseBlocks(from, to, level,
                (world, pos) -> world.getChunkForCollisions(pos.getX(), pos.getZ()) == null ? pos.immutable() : null,
                world -> null);
        if (missing == null) {
            return end;
        }
        return new AABB(missing).clip(from, to)
                .map(boundary -> start.lerp(end, from.distanceTo(boundary) / from.distanceTo(to)))
                .orElse(start);
    }

    private static @Nullable BlockHitResult pickBlock(Player player, Vec3 eye, Vec3 end) {
        Level level = player.level();
        double minY = level.getMinBuildHeight();
        double maxY = level.getMaxBuildHeight();
        if ((eye.y < minY && end.y < minY) || (eye.y >= maxY && end.y >= maxY)) {
            return null;
        }
        // 只在可建造高度内逐格检查方块。实体仍可以位于该范围之外。
        Vec3 from = atBuildHeight(eye, end, minY, maxY);
        Vec3 to = atBuildHeight(end, eye, minY, maxY);
        var context = new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player);
        return BlockGetter.traverseBlocks(from, to, context, (ray, pos) -> {
            if (level.isOutsideBuildHeight(pos)) {
                return null;
            }
            BlockGetter chunk = level.getChunkForCollisions(SectionPos.blockToSectionCoord(pos.getX()),
                    SectionPos.blockToSectionCoord(pos.getZ()));
            if (chunk == null) {
                return null;
            }
            var state = chunk.getBlockState(pos);
            return level.clipWithInteractionOverride(eye, end, pos, ray.getBlockShape(state, level, pos), state);
        }, ray -> null);
    }

    private static Vec3 atBuildHeight(Vec3 from, Vec3 to, double minY, double maxY) {
        double height = Math.clamp(from.y, minY, maxY);
        return height == from.y ? from : from.lerp(to, (height - from.y) / (to.y - from.y));
    }
}
