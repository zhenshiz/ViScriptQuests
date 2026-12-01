package com.viscriptquests.event;

import com.viscriptquests.ViScriptQuests;
import com.viscriptquests.gui.hud.ObservationHud;
import com.viscriptquests.gui.hud.QuestHudLayer;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ViScriptQuests.MOD_ID, value = Dist.CLIENT)
public class ClientHudEvents {
    @SubscribeEvent
    public static void registerGuiLayers(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        QuestHudLayer.INSTANCE.render((ForgeGui) mc.gui, event.getGuiGraphics(), event.getPartialTick(), 0, 0);
        ObservationHud.INSTANCE.render((ForgeGui) mc.gui, event.getGuiGraphics(), event.getPartialTick(), 0, 0);
    }
}
