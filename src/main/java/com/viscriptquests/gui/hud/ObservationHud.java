package com.viscriptquests.gui.hud;

import com.google.common.base.Suppliers;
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
import com.viscriptquests.quest.data.runtime.ObservationRay;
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
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** 在准星下方展示服务端确认的连续观察进度。 */
@EventBusSubscriber(modid = ViScriptQuests.MOD_ID, value = Dist.CLIENT)
public final class ObservationHud implements ModularHudLayer {
    public static final ResourceLocation ID = ViScriptQuests.id("observation_hud");
    private static final Component DEFAULT_TEXT = Component.translatable("viscript_quests.hud.observing");
    private static final int BAR_WIDTH = 100;
    private static final int FINISHED_DISPLAY_TICKS = 6;
    private static final int MAX_PREDICTION_TICKS = 4;
    public static final ObservationHud INSTANCE = new ObservationHud();

    private static @Nullable Progress progress;
    private static int interruptedAttempt = Integer.MIN_VALUE;
    private static boolean receivedObservationSync;
    private static boolean paused;
    private final Supplier<HudView> view = Suppliers.memoize(ObservationHud::createView);

    private ObservationHud() {
    }

    private static HudView createView() {
        var bar = new ProgressBar();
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
        label.setText(DEFAULT_TEXT);
        label.layout(layout -> layout.widthPercent(100));
        label.textStyle(style -> style.textAlignHorizontal(Horizontal.CENTER).textColor(0xFFF4E2AF));
        panel.addChildren(bar, label);
        root.addChild(panel);
        return new HudView(new ModularUI(UI.of(root)), bar, label);
    }

    @Override
    public ModularUI getModularUI() {
        return view.get().ui();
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
            String customText = data.getString("text");
            Component text = customText.isBlank() ? DEFAULT_TEXT : Component.translatableWithFallback(customText, customText);
            progress = new Progress(minecraft.player, minecraft.level, attempt, target, data.getLong("elapsed"),
                    duration, minecraft.player.tickCount, data.getDouble("distance"), data.getDouble("scanDistance"), text);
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
        Progress current = visibleProgress(minecraft, deltaTracker.getGameTimeDeltaPartialTick(true));
        if (current == null || minecraft.options.hideGui) {
            return;
        }
        int filled = BAR_WIDTH;
        if (!current.completed()) {
            float sinceSample = current.player.tickCount - current.receivedAt + deltaTracker.getGameTimeDeltaPartialTick(false);
            double elapsed = current.elapsed + Math.clamp(sinceSample, 0f, MAX_PREDICTION_TICKS);
            filled = Math.min(BAR_WIDTH - 1, (int) (BAR_WIDTH * elapsed / current.duration));
        }

        HudView hud = view.get();
        hud.bar().setProgress((float) filled / BAR_WIDTH);
        if (!current.text.equals(hud.label().getText())) {
            hud.label().setText(current.text);
        }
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
        visibleProgress(minecraft, 1.0f);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        progress = null;
        interruptedAttempt = Integer.MIN_VALUE;
        receivedObservationSync = false;
        paused = false;
    }

    private static @Nullable Progress visibleProgress(Minecraft minecraft, float partialTick) {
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
        HitResult hit = minecraft.hitResult;
        if (current.scanDistance > 0.0) {
            double nativeDistance = Math.max(current.player.blockInteractionRange(), current.player.entityInteractionRange());
            hit = ObservationRay.pick(current.player, partialTick, Math.max(nativeDistance, current.scanDistance));
        }
        if (!current.hit.equals(ObservationHit.from(hit))) {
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
        if (current.scanDistance > 0.0) {
            double distance = ObservationRay.targetDistance(current.player, current.hit.entity(), current.distance);
            if (!current.player.getEyePosition(partialTick).closerThan(hit.getLocation(), distance)) {
                return null;
            }
        }
        return current;
    }

    private static boolean hasCrosshair(Minecraft minecraft) {
        return minecraft.screen == null && minecraft.getCameraEntity() == minecraft.player
                && minecraft.options.getCameraType().isFirstPerson();
    }

    private record HudView(ModularUI ui, ProgressBar bar, Label label) {
    }

    private record Progress(LocalPlayer player, ClientLevel level, int attempt, ObservationHit hit, long elapsed,
                            long duration, int receivedAt, double distance, double scanDistance, Component text) {
        private boolean completed() {
            return elapsed >= duration;
        }
    }
}
