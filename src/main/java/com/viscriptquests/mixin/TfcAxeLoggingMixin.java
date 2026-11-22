package com.viscriptquests.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.viscriptquests.quest.runtime.QuestSubmissionService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

// 群峦取消普通破坏事件并逐段砍树，按实际移除的方块更新任务进度。
@Pseudo
@Mixin(targets = "net.dries007.tfc.util.AxeLoggingHelper", remap = false)
public abstract class TfcAxeLoggingMixin {
    @WrapOperation(method = "doLogging", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/LevelAccessor;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"),
            require = 0)
    private static boolean viscriptQuests$recordFelledBlock(
            LevelAccessor level, BlockPos pos, boolean dropBlock, Entity breaker, Operation<Boolean> original) {
        var state = level.getBlockState(pos);
        boolean destroyed = original.call(level, pos, dropBlock, breaker);
        if (destroyed && breaker instanceof ServerPlayer player) {
            QuestSubmissionService.recordBlockBreak(player, state);
        }
        return destroyed;
    }
}
