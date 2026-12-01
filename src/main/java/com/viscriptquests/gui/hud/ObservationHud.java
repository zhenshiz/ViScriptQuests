package com.viscriptquests.gui.hud;

import com.lowdragmc.lowdraglib2.gui.hud.ModularHudLayer;
import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ProgressBar;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;
import com.viscriptquests.ViScriptQuests;
import com.viscriptquests.network.c2s.C2SPayload;
import com.viscriptquests.quest.data.runtime.ObservationHit;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.TaffyPosition;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

/** 在准星下方展示服务端确认的连续观察进度。 */
@EventBusSubscriber(modid = ViScriptQuests.MOD_ID, value = Dist.CLIENT)
public final class ObservationHud implements ModularHudLayer {
    public static final ResourceLocation ID = ViScriptQuests.id("observation_hud");
    private static final int BAR_WIDTH = 100;
    private static final int FINISHED_DISPLAY_TICKS = 6;
    private static final int MAX_PREDICTION_TICKS = 4;
    public static final ObservationHud INSTANCE = new ObservationHud();

    private static @Nullable Progress progress;
    private static int interruptedAttempt = Integer.MIN_VALUE;
    private static boolean receivedObservationSync;
    private static boolean paused;
    private final ProgressBar bar = new ProgressBar();
    private final ModularUI modularUI;

    private ObservationHud() {
        var root = new UIElement().layout(layout -> layout.widthPercent(100).heightPercent(100));
        var panel = new UIElement().layout(layout -> layout.positionType(TaffyPosition.ABSOLUTE)
                .topPercent(50).widthPercent(100).paddingTop(13).gapAll(3)
                .flexDirection(FlexDirection.COLUMN).alignItems(AlignItems.CENTER));
        root.setAllowHitTest(false);
        bar.layout(layout -> layout.width(BAR_WIDTH + 2).height(6));
        bar.progressBarStyle(style -> style.interpolate(false));
        bar.label.setVisible(false);
        bar.barContainer.layout(layout -> layout.paddingAll(1))
                .style(style -> style.backgroundTexture(new ColorRectTexture(0xBC161619)));
        bar.barBackground.style(style -> style.backgroundTexture(new ColorRectTexture(0xCB38383D)));
        bar.bar.style(style -> style.backgroundTexture(new ColorRectTexture(0xFFFFD45A)));
        var label = new Label();
        label.setText(Component.translatable("viscript_quests.hud.observing"));
        label.layout(layout -> layout.widthPercent(100));
        label.textStyle(style -> style.textAlignHorizontal(Horizontal.CENTER).textColor(0xFFF4E2AF));
        panel.addChildren(bar, label);
        root.addChild(panel);
        modularUI = new ModularUI(UI.of(root));
    }

    @Override
    public ModularUI getModularUI() {
        return modularUI;
    }

    /**
     * 更新当前观察进度，或清除已停止的尝试。
     *
     * @param data 服务端同步的命中对象和游戏刻数
     */
    public static void update(CompoundTag data) {
        Minecraft minecraft = Minecraft.getInstance();
        receivedObservationSync = true;
        int attempt = data.getInt("attempt");
        long duration = data.getLong("duration");
        if (duration <= 0) {
            if (progress != null && progress.attempt == attempt) {
                progress = null;
            }
        } else if (!paused && attempt != interruptedAttempt && minecraft.player != null && minecraft.level != null) {
            ObservationHit target = new ObservationHit(data.getBoolean("entity"), data.getLong("target"));
            progress = new Progress(minecraft.player, minecraft.level, attempt, target, data.getLong("elapsed"),
                    duration, minecraft.player.tickCount);
        }
    }

    /**
     * 绘制当前准星仍命中的观察进度条。
     *
     * @param graphics HUD 图形上下文
     * @param deltaTracker 当前帧的游戏刻时间
     */
    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        Progress current = visibleProgress(minecraft);
        if (current == null || minecraft.options.hideGui) {
            return;
        }
        int filled = BAR_WIDTH;
        if (!current.completed()) {
            float sinceSample = current.player.tickCount - current.receivedAt + deltaTracker.getGameTimeDeltaPartialTick(false);
            double elapsed = current.elapsed + Math.clamp(sinceSample, 0f, MAX_PREDICTION_TICKS);
            filled = Math.min(BAR_WIDTH - 1, (int) (BAR_WIDTH * elapsed / current.duration));
        }

        bar.setProgress((float) filled / BAR_WIDTH);
        ModularHudLayer.super.render(graphics, deltaTracker);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!receivedObservationSync || minecraft.player == null || minecraft.getConnection() == null) {
            return;
        }
        boolean shouldPause = !hasCrosshair(minecraft);
        if (shouldPause != paused) {
            paused = shouldPause;
            progress = null;
            RPCPacketDistributor.rpcToServer(C2SPayload.SET_OBSERVATION_PAUSED, paused);
        }
        visibleProgress(minecraft);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        progress = null;
        interruptedAttempt = Integer.MIN_VALUE;
        receivedObservationSync = false;
        paused = false;
    }

    private static @Nullable Progress visibleProgress(Minecraft minecraft) {
        Progress current = progress;
        if (current == null) {
            return null;
        }
        if (current.player != minecraft.player || current.level != minecraft.level) {
            progress = null;
            return null;
        }
        if (!hasCrosshair(minecraft)) {
            return null;
        }
        if (!current.hit.equals(ObservationHit.from(minecraft.hitResult))) {
            progress = null;
            interruptedAttempt = current.attempt;
            if (minecraft.getConnection() != null) {
                RPCPacketDistributor.rpcToServer(C2SPayload.CANCEL_OBSERVATION, current.attempt);
            }
            return null;
        }
        if (current.completed() && current.player.tickCount - current.receivedAt >= FINISHED_DISPLAY_TICKS) {
            progress = null;
            return null;
        }
        return current;
    }

    private static boolean hasCrosshair(Minecraft minecraft) {
        return minecraft.screen == null && minecraft.getCameraEntity() == minecraft.player
                && minecraft.options.getCameraType().isFirstPerson();
    }

    private record Progress(LocalPlayer player, ClientLevel level, int attempt, ObservationHit hit, long elapsed,
                            long duration, int receivedAt) {
        private boolean completed() {
            return elapsed >= duration;
        }
    }
}
