package com.viscriptquests.quest.data.task;

import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.viscriptquests.quest.data.DisplayIcon;
import com.viscriptquests.quest.data.QuestVariableValue;
import com.viscriptquests.quest.data.runtime.TaskObjectiveProgress;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;

import java.util.Map;

/** 通过任务书单独提交的确认目标。 */
@LDLRegister(name = "confirm_task", registry = ITask.ID)
public class ConfirmTask extends ITask {
    @Persisted
    public String buttonText = "";

    @Override
    public boolean checkCompletion(ServerPlayer player) {
        return false;
    }

    @Override
    public boolean onComplete(ServerPlayer player) {
        return true;
    }

    @Override
    public boolean allowsAutoSubmit() {
        return false;
    }

    @Override
    public boolean submitObjective(ServerPlayer player, TaskObjectiveProgress progress,
                                   Map<String, QuestVariableValue> questVariables) {
        if (progress == null || !progress.isActive() || progress.isFailureCondition()) {
            return false;
        }
        progress.requiredAmount = 1;
        progress.currentAmount = 1;
        progress.complete();
        return true;
    }

    @Override
    public Component getSubmitButtonText() {
        return buttonText == null || buttonText.isBlank()
                ? Component.translatable("viscript_quests.quest_book.confirm_button")
                : Component.translatableWithFallback(buttonText, buttonText);
    }

    @Override
    protected Component getDefaultTaskHint() {
        return Component.translatable("viscript_quests.task_hint.confirm_task");
    }

    @Override
    public DisplayIcon getDisplayIcon() {
        return DisplayIcon.item(Items.BOOK.getDefaultInstance());
    }
}
