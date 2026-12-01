package com.viscriptquests.quest.runtime;

import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;
import com.viscriptquests.ViScriptQuests;
import com.viscriptquests.network.s2c.S2CPayload;
import com.viscriptquests.quest.data.QuestSavedData;
import com.viscriptquests.quest.data.runtime.ObservationHit;
import com.viscriptquests.quest.data.runtime.QuestStatus;
import com.viscriptquests.quest.data.runtime.TaskStatus;
import com.viscriptquests.quest.data.task.ObservationTask;
import com.viscriptquests.util.QuestFileHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** 在服务端逐刻检查准星和连续观察时间，满足时提交目标。 */
@EventBusSubscriber(modid = ViScriptQuests.MOD_ID)
public final class QuestObservationService {
    private static final int HUD_SYNC_INTERVAL = 4;
    private static final Map<UUID, Attempt> ATTEMPTS = new HashMap<>();
    private static final Set<UUID> PAUSED_PLAYERS = new HashSet<>();

    private QuestObservationService() {
    }

    /**
     * 在玩家刻结束时检查观察进度。只有达到持续时间的目标会写入任务进度。
     *
     * @param event 玩家刻结束事件
     */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            tick(player);
        }
    }

    /**
     * 移除离线玩家尚未完成的观察尝试。
     *
     * @param event 玩家退出事件
     */
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ATTEMPTS.remove(player.getUUID());
            PAUSED_PLAYERS.remove(player.getUUID());
        }
    }

    /**
     * 清除关闭服务器时仍保留的临时观察状态。
     *
     * @param event 服务端关闭完成事件
     */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ATTEMPTS.clear();
        PAUSED_PLAYERS.clear();
    }

    /**
     * 取消客户端已看到的观察尝试。准星可在两次服务端旋转更新之间短暂离开。
     *
     * @param player 发出取消请求的玩家
     * @param attemptId 客户端收到的尝试编号
     */
    public static void cancel(ServerPlayer player, int attemptId) {
        Attempt current = ATTEMPTS.get(player.getUUID());
        if (current != null && current.player == player && current.id == attemptId) {
            ATTEMPTS.remove(player.getUUID());
        }
    }

    /**
     * 更新客户端能否使用准星观察。暂停时立即丢弃尚未完成的计时。
     *
     * @param player 发出通知的玩家
     * @param paused 客户端当前是否暂停观察
     */
    public static void setPaused(ServerPlayer player, boolean paused) {
        if (paused) {
            PAUSED_PLAYERS.add(player.getUUID());
            clear(player);
        } else {
            PAUSED_PLAYERS.remove(player.getUUID());
        }
    }

    private static void tick(ServerPlayer player) {
        var activeTasks = player.isAlive() && !player.isSpectator() && !player.isSleeping()
                && player.getCamera() == player && player.containerMenu == player.inventoryMenu
                && !PAUSED_PLAYERS.contains(player.getUUID())
                ? findActiveTasks(player) : List.<ObservationTask>of();
        if (activeTasks.isEmpty()) {
            clear(player);
            return;
        }

        HitResult hit = pick(player);
        ObservationHit target = ObservationHit.from(hit);
        if (target == null) {
            clear(player);
            return;
        }

        long now = player.level().getGameTime();
        Attempt previous = ATTEMPTS.get(player.getUUID());
        boolean sameTarget = previous != null && previous.player == player && previous.level == player.level()
                && previous.tick + 1 == now && previous.target.equals(target);
        Map<ObservationTask, Long> starts = new HashMap<>();
        Set<ObservationTask> finished = new HashSet<>();
        ObservationTask shownTask = null;
        long shownElapsed = 0;
        for (ObservationTask task : activeTasks) {
            if (!task.matches(player.level(), hit)) {
                continue;
            }
            long start = sameTarget ? previous.starts.getOrDefault(task, now) : now;
            long elapsed = now - start;
            if (elapsed >= task.durationTicks()) {
                finished.add(task);
            } else {
                starts.put(task, start);
            }
            if (shownTask == null) {
                shownTask = task;
                shownElapsed = elapsed;
            }
        }

        if (shownTask == null) {
            clear(player);
            return;
        }

        if (!finished.isEmpty()) {
            QuestSubmissionService.recordTaskProgress(player, ObservationTask.class, (source, task, objective, state) -> {
                if (!finished.contains(task)) {
                    return false;
                }
                objective.currentAmount = objective.requiredAmount;
                objective.complete();
                return true;
            });
        }

        boolean sameProgress = sameTarget && shownTask == previous.shownTask;
        int id = sameTarget ? previous.id : player.server.getTickCount();
        if (!sameProgress || shownElapsed % HUD_SYNC_INTERVAL == 0 || finished.contains(shownTask)) {
            sendProgress(player, id, target, shownElapsed, shownTask.durationTicks());
        }
        if (starts.isEmpty()) {
            ATTEMPTS.remove(player.getUUID());
        } else {
            ATTEMPTS.put(player.getUUID(), new Attempt(player, player.serverLevel(), target, id, now, starts, shownTask));
        }
    }

    private static List<ObservationTask> findActiveTasks(ServerPlayer player) {
        var playerData = QuestSavedData.get(player.server).getPlayer(player.getUUID());
        List<ObservationTask> active = new ArrayList<>();
        for (var quest : playerData.quests) {
            if (quest.status != QuestStatus.ACTIVE) {
                continue;
            }
            var file = QuestFileHelper.getQuest(quest.questId, player.registryAccess()).orElse(null);
            if (file == null || file.tasks.stream().noneMatch(ObservationTask.class::isInstance)) {
                continue;
            }
            for (var step : quest.taskProgresses) {
                if (step.status != TaskStatus.ACTIVE) {
                    continue;
                }
                var tasks = file.findTasksForStep(step.stepId);
                for (int i = 0; i < tasks.size() && i < step.objectives.size(); i++) {
                    var objective = step.objectives.get(i);
                    if (tasks.get(i) instanceof ObservationTask task && objective.isActive()
                            && Objects.equals(task.objectiveId, objective.objectiveId)) {
                        active.add(task);
                    }
                }
            }
        }
        return active;
    }

    // 使用与游戏准星相同的交互距离和遮挡顺序，取服务端玩家本刻的视线。
    private static @Nullable HitResult pick(ServerPlayer player) {
        double blockRange = player.blockInteractionRange();
        double entityRange = player.entityInteractionRange();
        double range = Math.max(blockRange, entityRange);
        var eye = player.getEyePosition();
        var blockHit = player.pick(range, 1, false);
        double blockDistanceSquared = eye.distanceToSqr(blockHit.getLocation());
        var ray = player.getViewVector(1).scale(Math.sqrt(blockDistanceSquared));
        var entityHit = ProjectileUtil.getEntityHitResult(player, eye, eye.add(ray),
                player.getBoundingBox().expandTowards(ray).inflate(1),
                entity -> entity.isPickable() && !entity.isSpectator(), blockDistanceSquared);
        if (entityHit != null && eye.distanceToSqr(entityHit.getLocation()) < blockDistanceSquared) {
            return eye.closerThan(entityHit.getLocation(), entityRange) ? entityHit : null;
        }
        return blockHit.getType() == HitResult.Type.BLOCK && eye.closerThan(blockHit.getLocation(), blockRange)
                ? blockHit : null;
    }

    private static void clear(ServerPlayer player) {
        Attempt previous = ATTEMPTS.remove(player.getUUID());
        if (previous != null) {
            CompoundTag data = new CompoundTag();
            data.putInt("attempt", previous.id);
            RPCPacketDistributor.rpcToPlayer(player, S2CPayload.SYNC_OBSERVATION_PROGRESS, data);
        }
    }

    private static void sendProgress(ServerPlayer player, int attemptId, ObservationHit hit, long elapsed, long duration) {
        CompoundTag data = new CompoundTag();
        data.putInt("attempt", attemptId);
        data.putBoolean("entity", hit.entity());
        data.putLong("target", hit.id());
        data.putLong("elapsed", elapsed);
        data.putLong("duration", duration);
        RPCPacketDistributor.rpcToPlayer(player, S2CPayload.SYNC_OBSERVATION_PROGRESS, data);
    }

    private record Attempt(ServerPlayer player, ServerLevel level, ObservationHit target, int id, long tick,
                           Map<ObservationTask, Long> starts, ObservationTask shownTask) {
    }
}
