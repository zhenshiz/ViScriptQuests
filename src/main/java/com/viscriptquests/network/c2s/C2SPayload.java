package com.viscriptquests.network.c2s;

import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacket;
import com.lowdragmc.lowdraglib2.networking.rpc.RPCPacketDistributor;
import com.lowdragmc.lowdraglib2.syncdata.rpc.RPCSender;
import com.viscriptquests.ViScriptQuests;
import com.viscriptquests.network.s2c.S2CPayload;
import com.viscriptquests.quest.data.QuestFile;
import com.viscriptquests.gui.blueprint.compiler.QuestBlueprintValidator;
import com.viscriptquests.quest.data.runtime.QuestCategoryListData;
import com.viscriptquests.quest.data.runtime.QuestStatus;
import com.viscriptquests.quest.data.runtime.TaskStatus;
import com.viscriptquests.quest.runtime.QuestManager;
import com.viscriptquests.quest.runtime.QuestObservationService;
import com.viscriptquests.quest.runtime.QuestTrackingService;
import com.viscriptquests.util.QuestCategoryFileHelper;
import com.viscriptquests.util.QuestFileHelper;
import com.viscriptquests.quest.data.QuestSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;

public class C2SPayload {
    public static final String UPLOAD_PROJECT_FILE = ViScriptQuests.MOD_ID + ":upload_project_file";
    public static final String UPLOAD_QUEST_FILE = ViScriptQuests.MOD_ID + ":upload_quest_file";
    public static final String SAVE_QUEST_CATEGORIES = ViScriptQuests.MOD_ID + ":save_quest_categories";
    public static final String REQUEST_OPEN_EDITOR_PROJECT = ViScriptQuests.MOD_ID + ":request_open_editor_project";
    public static final String SAVE_TRACKED_QUEST = ViScriptQuests.MOD_ID + ":save_tracked_quest";
    public static final String SUBMIT_QUEST_TASK = ViScriptQuests.MOD_ID + ":submit_quest_task";
    public static final String REQUEST_OPEN_QUEST_BOOK = ViScriptQuests.MOD_ID + ":request_open_quest_book";
    public static final String SAVE_QUEST_BOOK_CATEGORY = ViScriptQuests.MOD_ID + ":save_quest_book_category";
    public static final String CANCEL_OBSERVATION = ViScriptQuests.MOD_ID + ":cancel_observation";
    public static final String SET_OBSERVATION_PAUSED = ViScriptQuests.MOD_ID + ":set_observation_paused";

    /**
     * 接收客户端对当前观察尝试的中断通知。
     *
     * @param sender 发出通知的玩家连接
     * @param attemptId 当前 HUD 对应的尝试编号
     */
    @RPCPacket(value = CANCEL_OBSERVATION, modId = ViScriptQuests.MOD_ID)
    public static void cancelObservation(RPCSender sender, int attemptId) {
        if (!sender.isServer() && sender.asPlayer() instanceof ServerPlayer player) {
            QuestObservationService.cancel(player, attemptId);
        }
    }

    /**
     * 接收客户端进入或退出可用准星的视角的通知。
     *
     * @param sender 发出通知的玩家连接
     * @param paused 客户端当前是否暂停观察
     */
    @RPCPacket(value = SET_OBSERVATION_PAUSED, modId = ViScriptQuests.MOD_ID)
    public static void setObservationPaused(RPCSender sender, boolean paused) {
        if (!sender.isServer() && sender.asPlayer() instanceof ServerPlayer player) {
            QuestObservationService.setPaused(player, paused);
        }
    }

    // 客户端上传项目文件到服务端（.questproj），保存完整图数据供后续编辑
    @RPCPacket(value = UPLOAD_PROJECT_FILE, modId = ViScriptQuests.MOD_ID)
    public static void uploadProjectFile(RPCSender sender, CompoundTag data) {
        if (sender.isServer()) return;
        ServerPlayer player = sender.asPlayer();
        if (player == null || !player.hasPermissions(Commands.LEVEL_OWNERS)) return;
        String fileName = data.getString("fileName");
        if (fileName.isBlank()) return;
        CompoundTag graphTag = data.getCompound("graph");
        try {
            QuestFileHelper.writeProject(fileName, graphTag);
        } catch (IOException e) {
            ViScriptQuests.LOGGER.error(Component.translatable("commands.viscript_quests.quest.upload.project.failed", e.getMessage()).getString());
        }
    }

    // 客户端编译并上传运行时文件到服务端（.quest），QuestManager 可直接加载执行
    @RPCPacket(value = UPLOAD_QUEST_FILE, modId = ViScriptQuests.MOD_ID)
    public static void uploadQuestFile(RPCSender sender, CompoundTag data) {
        if (sender.isServer()) return;
        ServerPlayer player = sender.asPlayer();
        if (player == null || !player.hasPermissions(Commands.LEVEL_OWNERS)) return;
        String fileName = data.getString("fileName");
        if (fileName.isBlank()) return;
        CompoundTag questTag = data.getCompound("quest");
        try {
            QuestFile questFile = new QuestFile();
            questFile.deserializeNBT(Platform.getFrozenRegistry(), questTag);
            QuestBlueprintValidator.validateExport(questFile);
            QuestFileHelper.writeQuest(fileName, questFile, Platform.getFrozenRegistry());
            QuestFileHelper.clearCache();
        } catch (Exception e) {
            ViScriptQuests.LOGGER.error(Component.translatable("commands.viscript_quests.quest.upload.quest.failed", e.getMessage()).getString());
        }
    }

    @RPCPacket(value = SAVE_QUEST_CATEGORIES, modId = ViScriptQuests.MOD_ID)
    public static void saveQuestCategories(RPCSender sender, CompoundTag data) {
        ServerPlayer player = sender.asPlayer();
        if (player == null || !player.hasPermissions(2)) return;
        QuestCategoryListData listData = new QuestCategoryListData();
        listData.deserializeNBT(Platform.getFrozenRegistry(), data);
        try {
            QuestCategoryFileHelper.saveCategories(listData);
        } catch (IOException e) {
            ViScriptQuests.LOGGER.error("Failed to save quest category config", e);
        }
    }

    @RPCPacket(value = REQUEST_OPEN_EDITOR_PROJECT, modId = ViScriptQuests.MOD_ID)
    public static void requestOpenEditorProject(RPCSender sender, CompoundTag data) {
        ServerPlayer player = sender.asPlayer();
        if (player == null || !player.hasPermissions(4)) return;
        String projectId = QuestFileHelper.normalizeProjectId(data.getString("projectId"));
        if (projectId.isBlank()) return;
        QuestFileHelper.readProject(projectId)
                .ifPresent(graphTag -> RPCPacketDistributor.rpcToPlayer(player, S2CPayload.OPEN_EDITOR_WITH_PROJECT, graphTag));
    }

    @RPCPacket(value = SAVE_TRACKED_QUEST, modId = ViScriptQuests.MOD_ID)
    public static void saveTrackedQuest(RPCSender sender, CompoundTag data) {
        ServerPlayer player = sender.asPlayer();
        if (player == null) return;
        QuestSavedData savedData = QuestSavedData.get(player.getServer());
        var playerData = savedData.getPlayer(player.getUUID());
        String trackedQuestId = data.getString("trackedQuestId");
        String trackedStepId = data.getString("trackedStepId");
        if (trackedQuestId.isBlank()) {
            playerData.trackedQuestId = "";
            playerData.trackedStepId = "";
            savedData.setDirty();
            QuestTrackingService.refresh(player);
            return;
        }
        var questState = playerData.findQuest(trackedQuestId);
        if (questState.isEmpty() || questState.get().status != QuestStatus.ACTIVE) {
            playerData.trackedQuestId = "";
            playerData.trackedStepId = "";
            savedData.setDirty();
            QuestTrackingService.refresh(player);
            return;
        }
        if (!trackedStepId.isBlank() && questState.get().findStepProgress(trackedStepId)
                .filter(progress -> progress.status == TaskStatus.ACTIVE)
                .isEmpty()) {
            playerData.trackedQuestId = "";
            playerData.trackedStepId = "";
            savedData.setDirty();
            QuestTrackingService.refresh(player);
            return;
        }
        playerData.trackedQuestId = trackedQuestId;
        playerData.trackedStepId = trackedStepId;
        savedData.setDirty();
        QuestTrackingService.refresh(player);
    }

    @RPCPacket(value = REQUEST_OPEN_QUEST_BOOK, modId = ViScriptQuests.MOD_ID)
    public static void openQuestBook(RPCSender sender) {
        ServerPlayer player = sender.asPlayer();
        if (player == null) return;
        QuestManager.openQuestBook(player);
    }

    @RPCPacket(value = SAVE_QUEST_BOOK_CATEGORY, modId = ViScriptQuests.MOD_ID)
    public static void saveQuestBookCategory(RPCSender sender, String categoryId) {
        if (sender.isServer()) return;
        ServerPlayer player = sender.asPlayer();
        if (player == null) return;
        QuestManager.rememberQuestBookCategory(player, categoryId);
    }

    @RPCPacket(value = SUBMIT_QUEST_TASK, modId = ViScriptQuests.MOD_ID)
    public static void submitQuestTask(RPCSender sender, CompoundTag data) {
        ServerPlayer player = sender.asPlayer();
        if (player == null) return;
        String questId = data.getString("questId");
        String stepId = data.getString("stepId");
        if (!questId.isBlank() && !stepId.isBlank() && data.contains("objectiveIndex", Tag.TAG_INT)) {
            QuestManager.submitObjective(player, questId, stepId, data.getInt("objectiveIndex"),
                    data.getString("objectiveId"));
        }
        QuestManager.refreshQuestBookDisplayData(player);
        QuestTrackingService.refresh(player);
        QuestManager.syncQuestBook(player);
    }
}
