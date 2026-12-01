package com.viscriptquests.uitest;

import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Selector;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.node.Node;
import com.lowdragmc.lowdraglib2.nodegraphtookit.api.type.TypeHandle;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.graph.CustomGraphModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.CustomNodeModelImpl;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.NodeOption;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.ScenarioBuilder;
import com.lowdragmc.lowdraglib2.uitest.ScenarioOptions;
import com.lowdragmc.lowdraglib2.uitest.TestContext;
import com.lowdragmc.lowdraglib2.uitest.UIScenario;
import com.viscript_lib.gui.components.search.ItemTagSearchBox;
import com.viscript_lib.gui.components.search.BlockTagSearchBox;
import com.viscriptquests.gui.blueprint.QuestBlueprintGraph;
import com.viscriptquests.gui.blueprint.data.QuestRegistryId;
import com.viscriptquests.gui.blueprint.model.QuestNodeParametersPanel;
import com.viscriptquests.gui.blueprint.model.QuestSubQuestNodeModel;
import com.viscriptquests.gui.blueprint.node.flow.QuestStartNode;
import com.viscriptquests.gui.blueprint.node.flow.QuestEndNode;
import com.viscriptquests.gui.blueprint.node.flow.SubQuestNode;
import com.viscriptquests.gui.blueprint.node.task.ItemTaskNode;
import com.viscriptquests.gui.blueprint.node.task.BreakBlockTaskNode;
import com.viscriptquests.gui.blueprint.node.task.EatFoodTaskNode;
import com.viscriptquests.gui.editor.QuestProject;
import com.viscriptquests.quest.data.ItemTargetType;
import com.viscriptquests.quest.data.BlockTargetType;
import com.viscriptquests.quest.data.DisplayIcon;
import com.viscriptquests.quest.data.task.ItemTask;
import com.viscriptquests.quest.data.task.BreakBlockTask;
import com.viscriptquests.quest.data.task.EatFoodTask;
import dev.vfyjxf.taffy.style.AlignContent;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.joml.Vector2f;

@LDLRegisterClient(name = "quest_target_tag_editor", group = "viscript_quests", registry = UIScenario.REGISTRY,
        environment = RegistrationEnvironment.DEV_ONLY)
public final class QuestTargetTagEditorScenario implements UIScenario {
    private QuestBlueprintGraph graph;
    private CustomNodeModelImpl item;
    private CustomNodeModelImpl block;
    private CustomNodeModelImpl food;

    @Override
    public void configure(ScenarioOptions options) {
        options.defaultTimeoutMs(30_000).scenarioTimeoutMs(120_000).tags("quests", "tags", "editor");
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.openModularUI("open real objective parameter panels", context -> {
                    createGraph(context);
                    var root = new UIElement().layout(layout -> layout.widthPercent(100).heightPercent(100)
                            .flexDirection(FlexDirection.ROW).alignItems(AlignItems.FLEX_START)
                            .justifyContent(AlignContent.CENTER).paddingAll(12).gapAll(10));
                    root.addChildren(panel("item", item), panel("block", block), panel("food", food));
                    return new ModularUI(UI.of(root, "ldlib2:lss/gdp.lss"), context.player());
                }).awaitModularUI()
                .checkExists("#item_panel #quest_parameter_option_item_stack")
                .checkExists("#block_panel #quest_parameter_option_block")
                .checkNotExists("#item_panel #quest_parameter_option_item_tag");
        selectMode(s, "item", "item_target_type", 1);
        s.awaitElement("#item_panel #quest_parameter_option_item_tag")
                .checkNotExists("#item_panel #quest_parameter_option_item_stack")
                .checkNotExists("#item_panel #quest_parameter_option_item_match_rule")
                .step("verify real item tag search and compiled target", context -> {
                    context.check("item target uses the existing tag search widget", !context.query("#item_panel").one()
                            .element().getChildren().isEmpty() && find(context.el("#item_panel").element(), ItemTagSearchBox.class) != null);
                    context.check("mode changed through the selector", value(item, "item_target_type") == ItemTargetType.TAG);
                    var task = compiledItem();
                    context.check("item tag is compiled", task.itemTargetType == ItemTargetType.TAG && task.itemTag.equals("minecraft:logs"));
                });
        selectMode(s, "item", "item_target_type", 0);
        s.awaitElement("#item_panel #quest_parameter_option_item_stack")
                .step("specific item and component settings survive mode changes", context -> {
                    context.check("previous item survives", ((ItemStack) value(item, "item_stack")).is(Items.DIAMOND));
                    context.check("tag remains stored while hidden", ((QuestRegistryId) value(item, "item_tag")).value().equals("minecraft:logs"));
                    context.check("specific target compiles", compiledItem().itemTargetType == ItemTargetType.ITEM);
                });
        selectMode(s, "item", "item_target_type", 1);
        selectMode(s, "block", "block_target_type", 1);
        s.awaitElement("#block_panel #quest_parameter_option_block_tag")
                .checkNotExists("#block_panel #quest_parameter_option_block")
                .step("block tag widget and hidden block are retained", context -> {
                    context.check("block target uses the existing tag search widget", find(context.el("#block_panel").element(), BlockTagSearchBox.class) != null);
                    context.check("previous block survives", value(block, "block") == Blocks.OAK_LOG);
                });
        selectMode(s, "food", "item_target_type", 1);
        s.awaitElement("#food_panel #quest_parameter_option_item_tag")
                .step("save and reload the complete quest project", context -> {
                    var project = QuestProject.createProject(graph.graphModel.serializeNBT(Platform.getFrozenRegistry()));
                    var saved = project.serializeNBT(Platform.getFrozenRegistry());
                    var restored = new QuestProject();
                    restored.deserializeNBT(Platform.getFrozenRegistry(), saved);
                    var file = restored.compileQuestFile();
                    context.check("all three objective nodes compile", file.tasks.size() == 3);
                    context.check("saved item tag compiles", file.tasks.stream().anyMatch(task -> task instanceof ItemTask t
                            && t.itemTargetType == ItemTargetType.TAG && t.itemTag.equals("minecraft:logs")));
                    context.check("saved block tag compiles", file.tasks.stream().anyMatch(task -> task instanceof BreakBlockTask t
                            && t.blockTargetType == BlockTargetType.TAG && t.blockTag.equals("minecraft:logs")));
                    context.check("saved food tag compiles", file.tasks.stream().anyMatch(task -> task instanceof EatFoodTask t
                            && !t.anyFood && t.itemTargetType == ItemTargetType.TAG && t.itemTag.equals("c:foods")));
                }).screenshot("tag_objective_options").closeScreen();
    }

    private void createGraph(TestContext context) {
        graph = new QuestBlueprintGraph();
        // 用工程中保存的类型 ID 查询，覆盖冷启动后尚未定义任何节点的读取时机。
        context.check("saved item tag type resolves before the first node",
                TypeHandle.create("viscript_quests:item_tag_id").resolve() == QuestRegistryId.class);
        context.check("saved item stack type resolves before the first node",
                TypeHandle.create("viscript_quests:item_identity_stack").resolve() == ItemStack.class);
        context.check("saved display icon type resolves before the first node",
                TypeHandle.create("viscript_quests:display_icon").resolve() == DisplayIcon.class);
        var start = create(graph.graphModel, new QuestStartNode());
        var step = (QuestSubQuestNodeModel) create(graph.graphModel, new SubQuestNode());
        var end = create(graph.graphModel, new QuestEndNode());
        wire(graph.graphModel, start, "next", step, "in");
        wire(graph.graphModel, step, "success", end, "in");
        var inner = (CustomGraphModelImpl) step.ensureLocalSubgraph();
        var innerStart = (CustomNodeModelImpl) inner.getNodeModels().getFirst();
        item = create(inner, new ItemTaskNode());
        block = create(inner, new BreakBlockTaskNode());
        food = create(inner, new EatFoodTaskNode());
        set(item, "item_stack", new ItemStack(Items.DIAMOND));
        set(block, "block", Blocks.OAK_LOG);
        set(food, "any_food", false);
        food.defineNode();
        set(food, "item_stack", new ItemStack(Items.APPLE));
        wire(inner, innerStart, "objectives", item, "in");
        wire(inner, innerStart, "objectives", block, "in");
        wire(inner, innerStart, "objectives", food, "in");
    }

    private ItemTask compiledItem() {
        return QuestProject.createProject(graph.graphModel.serializeNBT(Platform.getFrozenRegistry())).compileQuestFile()
                .tasks.stream().filter(ItemTask.class::isInstance).map(ItemTask.class::cast).findFirst().orElseThrow();
    }

    private static UIElement panel(String id, CustomNodeModelImpl node) {
        var container = new UIElement().addClass("panel_bg").layout(layout -> layout.width(245).paddingAll(6).gapAll(8));
        container.addChild(new Label().setText(node.getNode().getDisplayName()));
        container.addChild(new QuestNodeParametersPanel(node, null).setId(id + "_panel"));
        return container;
    }

    private static void selectMode(ScenarioBuilder s, String panel, String field, int index) {
        String selector = "#" + panel + "_panel #quest_parameter_option_" + field + " selector";
        s.click("open " + panel + " target mode", context -> context.el(selector).as(Selector.class).display, 0)
                .click("select " + panel + " target mode " + index, context -> context.el(selector).as(Selector.class)
                        .listView.getChildren().get(index).select("button").findFirst().orElseThrow(), 0);
    }

    private static <T> T find(UIElement parent, Class<T> type) {
        if (type.isInstance(parent)) return type.cast(parent);
        for (var child : parent.getChildren()) {
            T found = find(child, type);
            if (found != null) return found;
        }
        return null;
    }

    private static CustomNodeModelImpl create(CustomGraphModelImpl graph, Node node) {
        return (CustomNodeModelImpl) graph.createNodeModel(node, new Vector2f());
    }

    private static void wire(CustomGraphModelImpl graph, CustomNodeModelImpl from, String output, CustomNodeModelImpl to, String input) {
        graph.createWire(to.getInputsById().get(input), from.getOutputsById().get(output));
    }

    private static Object value(CustomNodeModelImpl node, String id) {
        return node.getInputConstantsById().get(NodeOption.PORT_ID_PREFIX + id).getValue();
    }

    private static void set(CustomNodeModelImpl node, String id, Object value) {
        node.getInputConstantsById().get(NodeOption.PORT_ID_PREFIX + id).setValue(value);
    }
}
