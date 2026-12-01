package com.viscriptquests.gui.blueprint.compiler.task;

import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.CustomNodeModelImpl;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.viscriptquests.gui.blueprint.compiler.IQuestTaskNodeCompiler;
import com.viscriptquests.gui.blueprint.compiler.QuestCompileContext;
import com.viscriptquests.gui.blueprint.node.task.ObservationTaskNode;
import com.viscriptquests.quest.data.ObservationTargetType;
import com.viscriptquests.quest.data.task.ITask;
import com.viscriptquests.quest.data.task.ObservationTask;

@LDLRegister(name = "observation_task", registry = IQuestTaskNodeCompiler.ID)
public class ObservationTaskNodeCompiler implements IQuestTaskNodeCompiler {
    @Override
    public boolean supports(CustomNodeModelImpl node) {
        return node.getNode() instanceof ObservationTaskNode;
    }

    @Override
    public ITask compileTask(QuestCompileContext context, CustomNodeModelImpl node, String stepId) {
        ObservationTask task = new ObservationTask();
        task.stepId = stepId;
        task.targetType = ObservationTargetType.fromValue(context.getOptionValue(node, "observation_target_type"));
        if (task.targetType == ObservationTargetType.ENTITY) {
            task.entityType = context.getString(node, "entity_type");
        } else {
            task.block = context.getBlock(node, "block");
        }
        task.durationSeconds = Math.max(1, context.getInt(node, "duration_seconds", ObservationTask.DEFAULT_DURATION_SECONDS));
        return task;
    }
}
