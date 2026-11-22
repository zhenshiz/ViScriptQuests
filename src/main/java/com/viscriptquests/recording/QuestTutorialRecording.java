package com.viscriptquests.recording;

import com.lowdragmc.lowdraglib2.Platform;
import com.lowdragmc.lowdraglib2.editor.settings.EditorSettings;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.nodegraphtookit.editor.GraphEditorView;
import com.lowdragmc.lowdraglib2.nodegraphtookit.gui.GraphView;
import com.lowdragmc.lowdraglib2.nodegraphtookit.gui.node.NodeElement;
import com.lowdragmc.lowdraglib2.nodegraphtookit.gui.node.PortElement;
import com.lowdragmc.lowdraglib2.nodegraphtookit.model.node.CustomNodeModelImpl;
import com.lowdragmc.lowdraglib2.registry.RegistrationEnvironment;
import com.lowdragmc.lowdraglib2.registry.annotation.LDLRegisterClient;
import com.lowdragmc.lowdraglib2.uitest.*;
import com.viscriptquests.config.ClientConfig;
import com.viscriptquests.config.QuestUiTheme;
import com.viscriptquests.gui.editor.QuestEditor;
import com.viscriptquests.gui.editor.QuestProject;
import com.viscriptquests.quest.data.*;
import com.viscriptquests.quest.data.runtime.*;
import com.viscriptquests.quest.runtime.QuestManager;
import com.viscriptquests.util.QuestCategoryFileHelper;
import com.viscriptquests.util.QuestFileHelper;
import com.viscriptquests.util.ViScriptQuestsServerUtil;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@LDLRegisterClient(name = "quest_wiki_tutorials", group = "viscript_quests",
        registry = UIRecording.REGISTRY, environment = RegistrationEnvironment.DEV_ONLY)
public final class QuestTutorialRecording implements UIRecording {
    private static final String ID = "wiki_tutorial/current";

    @Override
    public void configure(ScenarioOptions options) {
        options.requiresWorld(true).guiScale(2).defaultTimeoutMs(20_000)
                .scenarioTimeoutMs(600_000).tags("documentation", "quests");
    }

    @Override
    public void define(ScenarioBuilder s) {
        s.step("保存偏好并加载中文", ctx -> {
                    ctx.put("language", ctx.mc().options.languageCode);
                    ctx.put("theme", ClientConfig.QUEST_UI_THEME.get());
                    ClientConfig.QUEST_UI_THEME.set(QuestUiTheme.GLASS_DARK);
                    ctx.mc().options.languageCode = "zh_cn";
                    ctx.mc().getLanguageManager().setSelected("zh_cn");
                    ctx.put("reload", ctx.mc().reloadResourcePacks());
                }).waitUntil("中文资源就绪", ctx -> ctx.<CompletableFuture<Void>>get("reload").isDone())
                .server("备份隔离世界数据", ctx -> {
                    ctx.put("inventory", ctx.player().getInventory().save(new ListTag()));
                    ctx.put("quests", QuestSavedData.get(ctx.server()).getPlayer(ctx.player().getUUID()).serializeNBT(ctx.player().registryAccess()));
                    ctx.put("categories", QuestCategoryFileHelper.copyData());
                });

        editor(s, "sequential");
        s.take("01_structure_and_subgraph", o -> o.size(1920, 1080).fps(30).burnCaptions("zh").poster(2000), t -> {
            caption(t, "根图安排阶段：先交木材，再交石料，最后结束", "The root graph orders stages: wood, stone, then finish");
            t.hold(2500).spotlight("#tutorial_wood").hold(1000).clearSpotlight();
            caption(t, "双击小任务标题，进入这个阶段的目标和奖励", "Double-click a subquest title to edit its objectives and rewards");
            t.doubleClick("#tutorial_wood")
                    .waitUntil("进入小任务子图", ctx -> graph(ctx).getGraph().graphModel.getNodeModels().size() == 3)
                    .step("适配子图视野", QuestTutorialRecording::frameAndTag).hold(1600);
            caption(t, "目标从 objectives 接出；阶段奖励从 rewards 接出", "Objectives connect to objectives; stage rewards connect to rewards");
            t.click("#tutorial_wood_task").awaitElement(".__quest-node-properties-panel__").hold(3000)
                    .check("子图选择打开真实参数栏", ctx -> ctx.count(".__quest-node-properties-panel__") == 1);
            caption(t, "选中节点后在右侧改参数；橡木数量与提交方式属于目标", "Select a node to edit its parameters on the right");
            t.hold(2600).click("#tutorial_wood_reward").hold(2200);
            caption(t, "点击顶部根图面包屑返回，子图不另建一个大任务", "Use the root breadcrumb to return; a subgraph is not a separate quest");
            t.click("返回根图", ctx -> ctx.el(".__graph-breadcrumb_segment__").element(), 0)
                    .waitUntil("回到根图", ctx -> graph(ctx).getGraph().graphModel.getNodeModels().size() == 4)
                    .step("恢复根图视野", QuestTutorialRecording::frameAndTag).hold(2200);
        });

        editor(s, "wiring");
        s.doubleClick("#tutorial_wood")
                .waitUntil("打开待连线子图", ctx -> graph(ctx).getGraph().graphModel.getNodeModels().size() == 3)
                .step("适配待连线子图", QuestTutorialRecording::frameAndTag);
        s.take("06_connect_move_undo", o -> o.size(1920, 1080).fps(30).burnCaptions("zh").poster(1800), t -> {
            caption(t, "从起点的 objectives 圆点拖到物品目标的 in 圆点", "Drag the objectives connector to the item objective's in connector");
            t.hold(2200);
            connect(t, "wood_start", "objectives", "wood_task", "in");
            t.check("目标连线真实创建", ctx -> graph(ctx).getGraph().graphModel.getWireModels().size() == 1).hold(1800);
            caption(t, "再从 rewards 接到物品奖励；两种线各有自己的用途", "Connect rewards to the item reward; each output has its own role");
            connect(t, "wood_start", "rewards", "wood_reward", "in");
            t.check("奖励连线真实创建", ctx -> graph(ctx).getGraph().graphModel.getWireModels().size() == 2).hold(2200);
            caption(t, "拖动标题只改变排版；点击 Undo 撤销刚才的移动", "Dragging a title changes layout; click Undo to undo the movement");
            t.step("记住移动前位置", ctx -> ctx.put("beforeMove", new org.joml.Vector2f(node(ctx, "wood_reward").getPosition())))
                    .drag("拖动奖励标题", ctx -> title(ctx, "wood_reward"), ctx -> {
                        var b = ElementBounds.of(title(ctx, "wood_reward"));
                        return new float[]{b.centerX() + 55, b.centerY() + 25};
                    }).check("拖动改变节点位置", ctx -> !node(ctx, "wood_reward").getPosition().equals(ctx.get("beforeMove")))
                    .hold(1800).click("点击画布 Undo", ctx -> ctx.query("button").withText("Undo").one().element(), 0)
                    .check("撤销恢复位置", ctx -> node(ctx, "wood_reward").getPosition().distance(ctx.<org.joml.Vector2f>get("beforeMove")) < 1)
                    .step("重新标记撤销后的节点", QuestTutorialRecording::frameAndTag).hold(1600)
                    .check("连线后项目可编译", ctx -> ctx.<QuestProject>get("project").compileQuestFile().tasks.size() == 2);
            caption(t, "节点和连线都会保存到工程；运行时需另外导出并上传", "Save the project; export and upload the runtime quest separately");
            t.hold(2400);
        });
        prepareRuntime(s, "sequential", 4, 3);
        s.take("02_submit_and_rewards", o -> o.size(1920, 1080).fps(30).burnCaptions("zh").poster(1500), t -> {
            caption(t, "任务书中：分类收纳大任务，大任务下是当前小任务", "Categories contain quests; active subquests appear under each quest");
            t.hold(2500).checkServer("第二阶段开始锁定", ctx -> status(ctx, "收集 3 个圆石") == TaskStatus.LOCKED);
            caption(t, "材料已备好；点击提交才消耗 4 个橡木", "The materials are ready; Submit consumes four oak logs");
            submit(t, "收集 4 个橡木");
            t.waitUntilServer("木材阶段完成并发面包", ctx -> status(ctx, "收集 4 个橡木") == TaskStatus.COMPLETED
                            && ctx.player().getInventory().countItem(Items.BREAD) == 2)
                    .checkServer("只扣对应材料", ctx -> ctx.player().getInventory().countItem(Items.OAK_LOG) == 0
                            && ctx.player().getInventory().countItem(Items.COBBLESTONE) == 3).hold(2200);
            caption(t, "success 连线激活下一阶段；面包奖励已经发放", "The success wire activates the next stage; bread is already awarded");
            select(t, "收集 3 个圆石"); t.hold(2700);
            caption(t, "提交石料后到达成功终点，整项任务完成", "Submit stone to reach the success end and complete the whole quest");
            submitCurrent(t);
            t.waitUntilServer("整任务完成且奖励一次", ctx -> state(ctx).status == QuestStatus.COMPLETED
                            && ctx.player().getInventory().countItem(Items.EMERALD) == 1)
                    .checkServer("两阶段只各自发奖一次", ctx -> state(ctx).rewardedSteps.size() == 2)
                    .click("#quest_book_status_completed").hold(2800);
        });

        editor(s, "branch");
        s.take("03_branch_by_inventory", o -> o.size(1920, 1080).fps(30).burnCaptions("zh").poster(2000), t -> {
            caption(t, "场景：已有 3 个铁锭就交货，否则进入采集路线", "Scenario: deliver with three iron ingots, otherwise gather them first");
            t.hold(2600).click("#tutorial_compare").hold(2400);
            caption(t, "数量数据接比较的 A；B 为 3，比较方式为大于等于", "Connect inventory count to A; B is 3 and the comparison is >=");
            t.hold(2800).click("#tutorial_branch").hold(1500);
            caption(t, "比较结果接 condition；白色流程线决定何时判断", "The comparison feeds condition; flow wires decide when it is evaluated");
            t.hold(2600);
            prepareRuntime(t, "branch", 0, 0);
            t.checkServer("无铁锭选择采集路线", ctx -> status(ctx, "先收集 3 个铁锭") == TaskStatus.ACTIVE
                    && status(ctx, "交付 3 个铁锭") == TaskStatus.LOCKED).hold(2300);
            caption(t, "第一次发放时没有铁锭，所以只激活采集路线", "The first grant has no iron, so only the gather route activates");
            t.hold(2300).closeScreen().server("重新发放前准备3铁锭", ctx -> {
                ViScriptQuestsServerUtil.revoke(ctx.player(), ID);
                ctx.player().getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 3));
                ctx.player().inventoryMenu.broadcastChanges();
                ctx.check("再次发放成功", ViScriptQuestsServerUtil.grant(ctx.player(), ID, false));
                ViScriptQuestsServerUtil.openQuestBook(ctx.player());
            }).awaitModularUI().awaitElement("#quest_book_list")
                    .checkServer("有铁锭选择交付路线", ctx -> status(ctx, "交付 3 个铁锭") == TaskStatus.ACTIVE);
            caption(t, "重新发放时有 3 个铁锭，改走 true 交付路线", "Granting again with three ingots selects the true delivery route");
            t.hold(2800);
        });

        editor(s, "all");
        s.take("04_parallel_all_and_any", o -> o.size(1920, 1080).fps(30).burnCaptions("zh").poster(1700), t -> {
            caption(t, "开始节点分出两条线：木材和石料会同时激活", "Two start wires activate wood and stone tasks in parallel");
            t.hold(2600).click("#tutorial_join").hold(2300);
            caption(t, "ALL 要求两路到达；ANY 只要一路；COUNT 要求至少 N 路", "ALL waits for both, ANY for one, COUNT for at least N arrivals");
            t.hold(3000);
            prepareRuntime(t, "all", 4, 3);
            t.checkServer("两路同时活跃", ctx -> status(ctx, "交付木材") == TaskStatus.ACTIVE && status(ctx, "交付石料") == TaskStatus.ACTIVE);
            submit(t, "交付木材");
            t.waitUntilServer("木材完成", ctx -> status(ctx, "交付木材") == TaskStatus.COMPLETED)
                    .checkServer("ALL尚未放行", ctx -> status(ctx, "领取筹备凭证") == TaskStatus.LOCKED);
            caption(t, "ALL：只交木材还不能解锁后续", "ALL: finishing wood alone does not unlock the next stage");
            t.hold(2200); submit(t, "交付石料");
            t.waitUntilServer("ALL两路后放行", ctx -> status(ctx, "领取筹备凭证") == TaskStatus.ACTIVE);
            caption(t, "两路都完成，筹备凭证阶段才出现", "After both routes complete, the certificate stage activates");
            select(t, "领取筹备凭证"); t.hold(2200);
            prepareRuntime(t, "any", 4, 3);
            submit(t, "交付木材");
            t.waitUntilServer("ANY一路即放行", ctx -> status(ctx, "领取筹备凭证") == TaskStatus.ACTIVE)
                    .checkServer("ANY石料分支被跳过", ctx -> status(ctx, "交付石料") == TaskStatus.SKIPPED);
            caption(t, "ANY：只交木材就继续，另一条路线被跳过", "ANY: wood alone advances the flow and skips the other route");
            select(t, "领取筹备凭证"); t.hold(2700);
        });

        editor(s, "timed");
        s.step("给限时小任务标记导航", QuestTutorialRecording::frameAndTag)
                .doubleClick("#tutorial_delivery")
                .waitUntil("限时子图打开", ctx -> graph(ctx).getGraph().graphModel.getNodeModels().size() == 3)
                .step("适配限时子图", QuestTutorialRecording::frameAndTag);
        s.take("05_timeout_and_recovery", o -> o.size(1920, 1080).fps(30).burnCaptions("zh").poster(2200), t -> {
            caption(t, "物品目标是必做；倒计时设为失败条件，单位为秒", "The item objective is required; countdown is a failure condition in seconds");
            t.click("#tutorial_timer").hold(3000)
                    .click("返回根图", ctx -> ctx.el(".__graph-breadcrumb_segment__").element(), 0).step("显示失败路线", QuestTutorialRecording::frameAndTag);
            caption(t, "failure 连到补救小任务；不必直接结束整个任务", "Connect failure to a recovery subquest instead of ending everything");
            t.hold(3000);
            prepareRuntime(t, "timed", 0, 1);
            caption(t, "现在故意不交材料，观察 8 秒倒计时", "Leave the materials unsubmitted and watch the eight-second timer");
            t.hold(1500).waitUntilServer("倒计时激活补救路线", ctx -> status(ctx, "超时补救：交付 1 个圆石") == TaskStatus.ACTIVE)
                    .checkServer("限时阶段记录失败", ctx -> status(ctx, "限时交付木材") == TaskStatus.FAILED);
            caption(t, "超时后补救任务激活；不是自动算作原任务成功", "Timeout activates recovery; it does not count as delivery success");
            select(t, "超时补救：交付 1 个圆石"); t.hold(2500);
        });
        s.teardown("恢复客户端偏好", ctx -> {
                    ClientConfig.QUEST_UI_THEME.set(ctx.get("theme", QuestUiTheme.CLASSIC_BOOK));
                    String language = ctx.get("language", "en_us");
                    ctx.mc().options.languageCode = language; ctx.mc().getLanguageManager().setSelected(language);
                    ctx.mc().setScreen(null);
                }).teardownServer("恢复隔离世界数据", ctx -> {
                    if (ctx.get("inventory") != null) ctx.player().getInventory().load(ctx.get("inventory"));
                    if (ctx.get("quests") != null) QuestSavedData.get(ctx.server()).getPlayer(ctx.player().getUUID()).deserializeNBT(ctx.player().registryAccess(), ctx.get("quests"));
                    try { if (ctx.get("categories") != null) QuestCategoryFileHelper.saveCategories(ctx.<QuestCategoryListData>get("categories")); }
                    catch (Exception e) { throw new IllegalStateException(e); }
                    ctx.player().inventoryMenu.broadcastChanges();
                });
    }

    private static void caption(ScenarioBuilder t, String zh, String en) { t.caption("zh", zh).caption("en", en); }

    private static QuestTutorialFixtures fixture(String kind) {
        return switch (kind) {
            case "sequential", "wiring" -> QuestTutorialFixtures.sequential();
            case "branch" -> QuestTutorialFixtures.branch();
            case "all" -> QuestTutorialFixtures.parallel(QuestJoinMode.ALL);
            case "any" -> QuestTutorialFixtures.parallel(QuestJoinMode.ANY);
            default -> QuestTutorialFixtures.timed();
        };
    }

    private static void editor(ScenarioBuilder s, String kind) {
        s.closeScreen().openModularUI("打开实际任务编辑器 " + kind, ctx -> {
                    var f = fixture(kind); ctx.put("fixture", f);
                    if (kind.equals("wiring")) {
                        var inner = ((com.viscriptquests.gui.blueprint.model.QuestSubQuestNodeModel) f.nodes.get("wood")).ensureLocalSubgraph();
                        inner.deleteWires(List.copyOf(inner.getWireModels()));
                    }
                    var project = f.project(); ctx.put("project", project);
                    var editor = new QuestEditor() {
                        @Override protected EditorSettings createSettings() {
                            return super.createSettings().setSettingsFile(output().resolve("editor-settings.json").toFile());
                        }
                    };
                    editor.loadProject(project, null);
                    return new ModularUI(UI.of(editor), ctx.player()).shouldCloseOnKeyInventory(false);
                }).awaitModularUI().awaitElement(".__graph-editor-view__")
                .step("适配蓝图视野", QuestTutorialRecording::frameAndTag).settleMs(250);
    }

    private static GraphEditorView editorView(TestContext ctx) {
        return ctx.query(".__graph-editor-view__").one().as(GraphEditorView.class);
    }
    private static GraphView graph(TestContext ctx) { return editorView(ctx).getCurrentView(); }
    private static void frameAndTag(TestContext ctx) {
        var view = graph(ctx); view.fitGraphChildren(45);
        var f = ctx.<QuestTutorialFixtures>get("fixture");
        for (var entry : f.nodes.entrySet()) {
            for (var raw : view.getGraph().graphModel.getNodeModels()) {
                if (raw instanceof CustomNodeModelImpl node && raw.getUid().equals(entry.getValue().getUid())
                        && view.getModelElement(node) instanceof NodeElement element) {
                    element.getNodeTittle().setId("tutorial_" + entry.getKey());
                }
            }
        }
    }

    private static CustomNodeModelImpl node(TestContext ctx, String key) {
        var uid = ctx.<QuestTutorialFixtures>get("fixture").nodes.get(key).getUid();
        return (CustomNodeModelImpl) graph(ctx).getGraph().graphModel.getNodeModels().stream()
                .filter(n -> n.getUid().equals(uid)).findFirst().orElseThrow();
    }
    private static UIElement title(TestContext ctx, String key) {
        return ((NodeElement) graph(ctx).getModelElement(node(ctx, key))).getNodeTittle();
    }
    private static UIElement connector(TestContext ctx, String key, String port, boolean output) {
        var node = node(ctx, key);
        var p = (output ? node.getOutputsById() : node.getInputsById()).get(port);
        return ((PortElement) graph(ctx).getModelElement(p)).getConnector().getConnectorIcon();
    }
    private static void connect(ScenarioBuilder t, String from, String out, String to, String in) {
        t.drag("连接 " + out + " → " + in, ctx -> connector(ctx, from, out, true), ctx -> {
            var b = ElementBounds.of(connector(ctx, to, in, false));
            return new float[]{b.centerX(), b.centerY()};
        });
    }

    private static void prepareRuntime(ScenarioBuilder s, String kind, int wood, int stone) {
        s.closeScreen().step("编译演示蓝图 " + kind, ctx -> {
                    var f = fixture(kind); var p = f.project();
                    ctx.put("runtime", p.compileQuestFile()); ctx.put("tag", p.currentGraphTag());
                    ctx.put("runtimeKind", kind);
                }).server("导出、分类并发放真实任务", ctx -> {
                    try {
                        var file = ctx.<QuestFile>get("runtime");
                        Files.createDirectories(output().resolve("examples"));
                        QuestFileHelper.writeQuest(ID, file, ctx.player().registryAccess());
                        QuestFileHelper.writeProject(ID, ctx.get("tag"));
                        Files.copy(QuestFileHelper.questDirectory().resolve(ID + ".quest"), output().resolve("examples/" + kind + ".quest"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        Files.copy(QuestFileHelper.projectDirectory().resolve(ID + ".questproj"), output().resolve("examples/" + kind + ".questproj"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        var category = QuestCategoryData.of("wiki_main", "教程 · 村庄委托", "minecraft:writable_book");
                        category.questIds.add(ID); QuestCategoryFileHelper.saveCategories(List.of(category));
                        QuestSavedData.get(ctx.server()).resetPlayerData(ctx.player().getUUID());
                        ctx.player().getInventory().clearContent();
                        if (wood > 0) ctx.player().getInventory().setItem(0, new ItemStack(Items.OAK_LOG, wood));
                        if (stone > 0) ctx.player().getInventory().setItem(1, new ItemStack(Items.COBBLESTONE, stone));
                        ctx.player().inventoryMenu.broadcastChanges();
                        ctx.check("任务编译、分类后可发放 " + kind, ViScriptQuestsServerUtil.grant(ctx.player(), ID, false));
                        ViScriptQuestsServerUtil.openQuestBook(ctx.player());
                    } catch (Exception e) { throw new IllegalStateException(e); }
                }).awaitModularUI().awaitElement("#quest_book_list");
    }

    private static Path output() { return Path.of(System.getProperty("ldlib2.uitest.recordingsOut"), "quest_wiki_tutorials"); }
    private static PlayerQuestState state(ServerContext ctx) { return ViScriptQuestsServerUtil.getQuest(ctx.player(), ID); }
    private static TaskStatus status(ServerContext ctx, String title) {
        return state(ctx).taskProgresses.stream().filter(p -> p.title.equals(title)).findFirst().orElseThrow().status;
    }
    private static void select(ScenarioBuilder s, String title) {
        s.waitUntil("任务书显示 " + title, ctx -> ctx.query(".quest-step").where(e -> hasText(e, title)).count() > 0)
                .click("选择小任务 " + title, ctx -> ctx.query(".quest-step").where(e -> hasText(e, title)).one().element(), 0).settleMs(150);
    }
    private static boolean hasText(UIElement root, String text) {
        if (root instanceof com.lowdragmc.lowdraglib2.gui.ui.elements.TextElement label && label.getText().getString().equals(text)) return true;
        return root.getChildren().stream().anyMatch(child -> hasText(child, text));
    }
    private static void submit(ScenarioBuilder s, String title) { select(s, title); submitCurrent(s); }
    private static void submitCurrent(ScenarioBuilder s) {
        s.awaitElement("#quest_objective_0")
                .click("提交选中阶段的第一个目标", ctx -> ctx.query("#quest_objective_0 button").one().element(), 0);
    }
}
