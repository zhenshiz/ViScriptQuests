package com.viscriptquests.gui.blueprint.compiler.task;

import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.CustomNodeModelImpl;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegister;
import com.viscriptquests.gui.blueprint.compiler.IQuestTaskNodeCompiler;
import com.viscriptquests.gui.blueprint.compiler.QuestCompileContext;
import com.viscriptquests.gui.blueprint.node.task.ConfirmTaskNode;
import com.viscriptquests.quest.data.task.ConfirmTask;
import com.viscriptquests.quest.data.task.ITask;

@LDLRegister(name = "confirm_task", registry = IQuestTaskNodeCompiler.ID)
public class ConfirmTaskNodeCompiler implements IQuestTaskNodeCompiler {
    @Override
    public boolean supports(CustomNodeModelImpl node) {
        return node.getNode() instanceof ConfirmTaskNode;
    }

    @Override
    public ITask compileTask(QuestCompileContext context, CustomNodeModelImpl node, String stepId) {
        ConfirmTask task = new ConfirmTask();
        task.stepId = stepId;
        task.buttonText = context.getString(node, "confirm_button_text");
        return task;
    }
}
