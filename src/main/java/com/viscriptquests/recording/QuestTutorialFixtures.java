package com.viscriptquests.recording;

import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.Node;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.GraphModel;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.CustomNodeModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeOption;
import com.viscriptquests.gui.blueprint.QuestBlueprintGraph;
import com.viscriptquests.gui.blueprint.model.QuestSubQuestNodeModel;
import com.viscriptquests.gui.blueprint.node.flow.*;
import com.viscriptquests.gui.blueprint.node.logic.CompareOperationNode;
import com.viscriptquests.gui.blueprint.node.player.GetPlayerItemCountNode;
import com.viscriptquests.gui.blueprint.node.reward.ItemRewardNode;
import com.viscriptquests.gui.blueprint.node.task.CountdownTaskNode;
import com.viscriptquests.gui.blueprint.node.task.ItemTaskNode;
import com.viscriptquests.gui.editor.QuestProject;
import com.viscriptquests.quest.data.CompareOp;
import com.viscriptquests.quest.data.QuestJoinMode;
import com.viscriptquests.quest.data.QuestSubmitMode;
import com.viscriptquests.quest.data.TaskObjectiveType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Vector2f;

import java.util.LinkedHashMap;
import java.util.Map;

final class QuestTutorialFixtures {
    final QuestBlueprintGraph graph = new QuestBlueprintGraph();
    final Map<String, CustomNodeModelImpl> nodes = new LinkedHashMap<>();

    static QuestTutorialFixtures sequential() {
        var f = new QuestTutorialFixtures();
        var start = f.node("start", new QuestStartNode(), 0, 0);
        value(start, "title", "新手村补给"); value(start, "subtitle", "收集材料，领取阶段奖励");
        var first = f.step("wood", "收集 4 个橡木", Items.OAK_LOG, 4, 310, 0);
        var second = f.step("stone", "收集 3 个圆石", Items.COBBLESTONE, 3, 620, 0);
        var end = f.node("end", new QuestEndNode(), 930, 0);
        wire(f.graph.graphModel, start, "next", first, "in");
        wire(f.graph.graphModel, first, "success", second, "in");
        wire(f.graph.graphModel, second, "success", end, "in");
        f.reward("wood", Items.BREAD, 2);
        f.reward("stone", Items.EMERALD, 1);
        return f;
    }

    static QuestTutorialFixtures branch() {
        var f = new QuestTutorialFixtures();
        var start = f.node("start", new QuestStartNode(), 0, 100);
        value(start, "title", "铁匠的委托"); value(start, "subtitle", "背包有 3 个铁锭就直接交货，否则先采集");
        var count = f.node("count", new GetPlayerItemCountNode(), 0, -250);
        value(count, "item_stack", new ItemStack(Items.IRON_INGOT));
        var compare = f.node("compare", new CompareOperationNode(), 300, -220);
        value(compare, "operator", CompareOp.GE); constant(compare, "value_b", 3f);
        var branch = f.node("branch", new QuestBranchNode(), 560, 100);
        var ready = f.step("ready", "交付 3 个铁锭", Items.IRON_INGOT, 3, 850, -110);
        var gather = f.step("gather", "先收集 3 个铁锭", Items.IRON_INGOT, 3, 850, 210);
        var end = f.node("end", new QuestEndNode(), 1170, 100);
        wire(f.graph.graphModel, start, "next", branch, "in");
        wire(f.graph.graphModel, count, "item_count", compare, "value_a");
        wire(f.graph.graphModel, compare, "result", branch, "condition");
        wire(f.graph.graphModel, branch, "true", ready, "in");
        wire(f.graph.graphModel, branch, "false", gather, "in");
        wire(f.graph.graphModel, ready, "success", end, "in");
        wire(f.graph.graphModel, gather, "success", end, "in");
        return f;
    }

    static QuestTutorialFixtures parallel(QuestJoinMode mode) {
        var f = new QuestTutorialFixtures();
        var start = f.node("start", new QuestStartNode(), 0, 100);
        value(start, "title", "村庄筹备 · " + mode); value(start, "subtitle", mode == QuestJoinMode.ALL ? "木材和石料都交齐才能继续" : "木材、石料任选一种即可继续");
        var wood = f.step("wood", "交付木材", Items.OAK_LOG, 4, 310, -140);
        var stone = f.step("stone", "交付石料", Items.COBBLESTONE, 3, 310, 240);
        var join = f.node("join", new QuestJoinNode(), 650, 100);
        value(join, "join_mode", mode); join.defineNode();
        var finish = f.step("finish", "领取筹备凭证", Items.PAPER, 1, 950, 100);
        var end = f.node("end", new QuestEndNode(), 1260, 100);
        wire(f.graph.graphModel, start, "next", wood, "in");
        wire(f.graph.graphModel, start, "next", stone, "in");
        wire(f.graph.graphModel, wood, "success", join, "in");
        wire(f.graph.graphModel, stone, "success", join, "in");
        wire(f.graph.graphModel, join, "next", finish, "in");
        wire(f.graph.graphModel, finish, "success", end, "in");
        return f;
    }

    static QuestTutorialFixtures timed() {
        var f = new QuestTutorialFixtures();
        var start = f.node("start", new QuestStartNode(), 0, 50);
        value(start, "title", "限时补给"); value(start, "subtitle", "8 秒内交付 4 个橡木；超时进入补救任务");
        var timed = f.step("delivery", "限时交付木材", Items.OAK_LOG, 4, 320, 50);
        var inner = (CustomGraphModelImpl) ((QuestSubQuestNodeModel) timed).ensureLocalSubgraph();
        var subStart = f.nodes.get("delivery_start");
        var timer = create(inner, new CountdownTaskNode(), 320, 260);
        constant(timer, "duration_seconds", 8); value(timer, "objective_type", TaskObjectiveType.FAILURE);
        f.nodes.put("timer", timer);
        wire(inner, subStart, "objectives", timer, "in");
        var recovery = f.step("recovery", "超时补救：交付 1 个圆石", Items.COBBLESTONE, 1, 660, 260);
        var end = f.node("end", new QuestEndNode(), 1010, 50);
        wire(f.graph.graphModel, start, "next", timed, "in");
        wire(f.graph.graphModel, timed, "success", end, "in");
        wire(f.graph.graphModel, timed, "failure", recovery, "in");
        wire(f.graph.graphModel, recovery, "success", end, "in");
        return f;
    }

    private CustomNodeModelImpl step(String key, String title, Item item, int count, float x, float y) {
        var step = node(key, new SubQuestNode(), x, y);
        value(step, "title", title); value(step, "description", new String[]{"教程示例：按目标栏提交材料，观察流程推进。"});
        var inner = (CustomGraphModelImpl) ((QuestSubQuestNodeModel) step).ensureLocalSubgraph();
        var start = (CustomNodeModelImpl) inner.getNodeModels().get(0);
        nodes.put(key + "_start", start);
        var task = create(inner, new ItemTaskNode(), 320, -60);
        value(task, "item_stack", new ItemStack(item, count));
        value(task, "submit_mode", QuestSubmitMode.MANUAL);
        constant(task, "item_count", count);
        nodes.put(key + "_task", task);
        wire(inner, start, "objectives", task, "in");
        return step;
    }

    private void reward(String key, Item item, int count) {
        var inner = (CustomGraphModelImpl) ((QuestSubQuestNodeModel) nodes.get(key)).ensureLocalSubgraph();
        var reward = create(inner, new ItemRewardNode(), 320, 230);
        value(reward, "item_stack", new ItemStack(item, count)); constant(reward, "item_count", count);
        nodes.put(key + "_reward", reward);
        wire(inner, nodes.get(key + "_start"), "rewards", reward, "in");
    }

    CustomNodeModelImpl node(String key, Node node, float x, float y) {
        var model = create(graph.graphModel, node, x, y); nodes.put(key, model); return model;
    }

    QuestProject project() { return QuestProject.createProject(graph.graphModel.serializeNBT(Platform.getFrozenRegistry())); }

    static CustomNodeModelImpl create(CustomGraphModelImpl graph, Node node, float x, float y) {
        return (CustomNodeModelImpl) graph.createNodeModel(node, new Vector2f(x, y));
    }

    static void value(CustomNodeModelImpl node, String key, Object value) { constant(node, NodeOption.PORT_ID_PREFIX + key, value); }
    static void constant(CustomNodeModelImpl node, String key, Object value) {
        var constant = node.getInputConstantsById().get(key);
        if (constant == null) throw new IllegalArgumentException("Missing tutorial parameter " + key);
        constant.setValue(value); constant.setDefaultValue(value);
    }
    static void wire(GraphModel graph, CustomNodeModelImpl from, String out, CustomNodeModelImpl to, String in) {
        graph.createWire(to.getInputsById().get(in), from.getOutputsById().get(out));
    }
}
