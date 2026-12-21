package me.mss1r.axiomata.blueprint.client.diegesis;

import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.NodeView;
import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.event.SceneEvent;
import com.pockyl.diegesis.api.station.MenuBinding;
import me.mss1r.axiomata.ResourceIds;
import me.mss1r.axiomata.blueprint.BlueprintCommon;
import me.mss1r.axiomata.blueprint.api.definition.BlueprintDefinition;
import me.mss1r.axiomata.blueprint.internal.definition.BlueprintDefinitionRepository;
import me.mss1r.axiomata.blueprint.block.DrawingTableBlock;
import me.mss1r.axiomata.blueprint.client.ClientTracing;
import me.mss1r.axiomata.blueprint.menu.DrawingTableMenu;
import me.mss1r.axiomata.blueprint.network.C2SSelectBlueprintPacket;
import me.mss1r.axiomata.blueprint.network.C2SSetTableSlotPacket;
import me.mss1r.axiomata.blueprint.network.C2SSetTableSlotPacket.Action;
import me.mss1r.axiomata.blueprint.network.C2STakeResultFromTablePacket;
import me.mss1r.axiomata.blueprint.network.NetworkHandler;
import me.mss1r.axiomata.blueprint.registry.BlueprintBlocks;
import me.mss1r.axiomata.blueprint.registry.BlueprintItems;
import me.mss1r.axiomata.blueprint.registry.BlueprintMenus;
import me.mss1r.axiomata.blueprint.tracing.OutlineRepository;
import me.mss1r.axiomata.blueprint.tracing.TracingRules;
import me.mss1r.axiomata.blueprint.tracing.TracingState;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static me.mss1r.axiomata.blueprint.blockentity.DrawingTableBlockEntity.SLOT_INK;
import static me.mss1r.axiomata.blueprint.blockentity.DrawingTableBlockEntity.SLOT_PAPER;

public final class DrawingStation implements StationBehavior {
    private static final float PAPER_Y = 16.08F;
    private static final float HALF = 6;
    private static final float INK_LENGTH = 850;
    private final StationView view;
    private final DeskDrawing drawing = new DeskDrawing();
    private Map<String, BlueprintDefinition> catalog;
    private final List<String> pages = new ArrayList<>();
    private DrawingTableMenu menu;
    private int page;
    private boolean reading;
    private boolean holding;
    private boolean writing;
    private float opening, turn;
    private float dipping;
    private float ink;
    private int lastX, lastY;
    private boolean sampled;
    private boolean movingPaper;
    private float unfurl = 1, dropX, dropZ;
    private String paperHint;
    private boolean explained;
    private String inkHint = "ink";
    private TracingState lastState;

    public static void register() {
        var id = ResourceIds.id(BlueprintCommon.MOD_ID, "drawing_table");
        Diegesis.station(id).blocks(BlueprintBlocks.DRAWING_TABLE.get())
                .anchor((level, pos, state) -> state.getValue(DrawingTableBlock.MODEL_TYPE) == DrawingTableBlock.ModelType.SIDE
                        ? pos.relative(state.getValue(DrawingTableBlock.FACING).getCounterClockWise()) : pos)
                .openWhen((player, pos, state) -> !player.isShiftKeyDown())
                .menu(MenuBinding.of(BlueprintMenus.DRAWING_TABLE_MENU.get()).build())
                .hidesBlock().register();
        DiegesisClient.registerBehavior(id, DrawingStation::new);
    }

    private DrawingStation(StationView view) {
        this.view = view;
    }

    private NodeView node(String id) {
        return view.node(id).orElseThrow();
    }

    @Override
    public void onSceneReady(StationView view) {
        node("loose").setPainter((pose, buffers, light) -> {
            if (movingPaper) drawing.roll(pose, buffers, light, 0, 0, 0);
        });
        node("sheet").setPainter((pose, buffers, light) -> {
            if (menu == null || !view.isFocused()) return;
            if (unfurl < 1) drawing.roll(pose, buffers, light, unfurl, dropX, dropZ);
            else if (filled(SLOT_PAPER) && !menu.paperRolled()) drawing.sheet(pose, buffers, light, menu);
            else if (menu.paperRolled()) drawing.paperGuide(pose, buffers, light, movingPaper);
        });
        node("book").setPainter((pose, buffers, light) -> {
            if (opening > 0 && menu != null) drawing.book(pose, buffers, light, opening, turn);
        });
        node("book").setTooltip(label("book"));
        node("roll").setTooltip(null);
        node("rule").setTooltip(label("zoom"));
        node("feather").setTooltip(label("pen"));
        node("ink").setTooltip(label("ink"));
    }

    @Override
    public void onMenuOpened(StationView view) {
        if (!(view.menu().handle() instanceof DrawingTableMenu table)) return;
        menu = table;
        refreshPages();
        reading = holding = writing = sampled = movingPaper = explained = false;
        opening = turn = dipping = ink = 0;
        unfurl = 1;
        paperHint = null;
        node("sheet").setTooltip(null);
        lastState = null;
    }

    @Override
    public void onClose(StationView view) {
        if (menu == null) return;
        lift();
        movingPaper = false;
        opening = 0;
        closeBook();
        ClientTracing.clear();
        drawing.close();
        menu = null;
    }

    private boolean filled(int slot) {
        return !menu.getContainer().getItem(slot).isEmpty();
    }

    private boolean hasInk() {
        return menu.getContainer().getItem(SLOT_INK).is(BlueprintItems.INK_BLOCK.get());
    }

    private static Component label(String key) {
        return Component.translatable("gui.axiomata.desk." + key);
    }

    private boolean hasPaperInInventory() {
        return Minecraft.getInstance().player.getInventory().contains(Items.PAPER.getDefaultInstance());
    }

    private void supply(int slot) {
        boolean put = !filled(slot);
        var item = slot == SLOT_PAPER ? Items.PAPER : BlueprintItems.INK_BLOCK.get();
        if (put && !Minecraft.getInstance().player.getInventory().contains(new ItemStack(item))) {
            view.showCaption(label(slot == SLOT_PAPER ? "need_paper" : "need_ink"), 2);
            return;
        }
        lift();
        if (slot == SLOT_INK) holding = false;
        Action action = !put ? Action.REMOVE : slot == SLOT_PAPER ? Action.PLACE_ROLL : Action.INSERT;
        NetworkHandler.sendToServer(new C2SSetTableSlotPacket(slot, action));
        view.playSound(slot == SLOT_PAPER ? SoundEvents.BOOK_PAGE_TURN : SoundEvents.GLASS_PLACE,
                slot == SLOT_PAPER ? "sheet" : "ink", 0.55F, 1);
    }

    private void refreshPages() {
        catalog = BlueprintDefinitionRepository.drawingCatalog();
        pages.clear();
        catalog.forEach((id, recipe) -> {
            if (OutlineRepository.isDrawable(recipe.outlineId(id))) pages.add(id);
        });
        closeBook();
        opening = 0;
        drawing.close();
        if (!catalog.containsKey(ClientTracing.blueprintId())) ClientTracing.clear();
    }

    private void browse(int step) {
        if (catalog != BlueprintDefinitionRepository.drawingCatalog()) refreshPages();
        if (pages.isEmpty()) {
            view.showCaption(Component.translatable("gui.axiomata.drawing_table.pick"), 2);
            return;
        }
        if (!reading) {
            page = Math.max(0, pages.indexOf(ClientTracing.blueprintId()));
            reading = true;
            turn = 0;
        } else {
            page = Math.floorMod(page + step, pages.size());
            turn = Math.signum(step);
        }
        node("book").setTooltip(null);
        drawing.page(catalog.get(pages.get(page)), page + 1, pages.size());
        view.playSound(SoundEvents.BOOK_PAGE_TURN, "book", 0.6F, 1);
    }

    private void choose() {
        if (catalog != BlueprintDefinitionRepository.drawingCatalog()) {
            refreshPages();
            return;
        }
        if (menu.coverage() > 0 && !pages.get(page).equals(ClientTracing.blueprintId())) {
            view.showCaption(Component.translatable("gui.axiomata.drawing_table.locked"), 2);
            return;
        }
        NetworkHandler.sendToServer(new C2SSelectBlueprintPacket(pages.get(page)));
        closeBook();
        view.playSound(SoundEvents.BOOK_PAGE_TURN, "book", 0.6F, 0.85F);
    }

    private void closeBook() {
        reading = false;
        node("book").setTooltip(label("book"));
    }

    private void dip() {
        lift();
        if (!hasInk()) {
            supply(SLOT_INK);
            return;
        }
        if (!explained) {
            view.showCaption(label("trace"), 3);
            explained = true;
        }
        holding = true;
        ink = INK_LENGTH;
        dipping = 0.32F;
        view.playSound(SoundEvents.BOTTLE_FILL, "ink", 0.22F, 1.45F);
    }

    @Override
    public void onEvent(StationView view, SceneEvent event) {
        if (menu == null) return;
        if (holding && (event instanceof SceneEvent.Click click && click.button() == 1
                || event instanceof SceneEvent.Stroke press && press.button() == 1
                && press.phase() == SceneEvent.Stroke.Phase.START)) {
            lift();
            holding = false;
            dipping = 0;
            view.playSound(SoundEvents.BOOK_PAGE_TURN, "ink", 0.25F, 1.4F);
            return;
        }
        if (event instanceof SceneEvent.Stroke stroke && stroke.node().equals("roll")) {
            if (unfurl < 1) return;
            if (stroke.phase() == SceneEvent.Stroke.Phase.START) {
                if (stroke.button() == 1 && (!filled(SLOT_PAPER) || menu.paperRolled())) {
                    supply(SLOT_PAPER);
                } else if (stroke.button() == 0 && menu.paperRolled()) {
                    movingPaper = true;
                } else if (stroke.button() == 0 && !filled(SLOT_PAPER)) {
                    view.showCaption(label("place_paper"), 2);
                }
            } else if (stroke.phase() == SceneEvent.Stroke.Phase.END && movingPaper) {
                movingPaper = false;
                Vector3f p = view.cursorOn(20).orElse(null);
                if (p != null && menu.paperRolled() && over("sheet", HALF, HALF)) {
                    dropX = 16 - p.x;
                    dropZ = 7.25F - p.z;
                    unfurl = 0;
                    NetworkHandler.sendToServer(new C2SSetTableSlotPacket(SLOT_PAPER, Action.UNROLL));
                    view.playSound(SoundEvents.BOOK_PAGE_TURN, "sheet", 0.6F, 0.82F);
                }
            }
        } else if (event instanceof SceneEvent.Stroke stroke && stroke.node().equals("sheet")) {
            switch (stroke.phase()) {
                case START -> pressSheet(stroke.button());
                case MOVE -> sample();
                case END -> lift();
                default -> {}
            }
        } else if (event instanceof SceneEvent.Click click) {
            boolean right = click.button() == 1;
            switch (click.node()) {
                case "book" -> {
                    if (right) closeBook();
                    else if (!reading) browse(0);
                    else choose();
                }
                case "feather" -> { if (!right) dip(); }
                case "ink" -> {
                    if (!hasInk() || right) supply(SLOT_INK);
                    else dip();
                }
                case "rule" -> zoom();
            }
        }
    }

    private void pressSheet(int button) {
        if (unfurl < 1 || movingPaper) return;
        if (!filled(SLOT_PAPER) || menu.paperRolled()) {
            view.showCaption(label(menu.paperRolled() ? "paper" : "place_paper"), 2);
        } else if (button == 1) {
            view.glanceBack();
            supply(SLOT_PAPER);
        } else if (menu.state() == TracingState.DONE) {
            NetworkHandler.sendToServer(new C2STakeResultFromTablePacket());
        } else if (menu.state() == TracingState.RUINED) {
            view.showCaption(Component.translatable("gui.axiomata.drawing_table.ruined"), 2);
        } else if (ClientTracing.outline() == null) {
            browse(0);
        } else if (!hasInk()) {
            view.showCaption(label("need_ink"), 2);
        } else if (!holding || ink <= 0) {
            view.showCaption(label(holding ? "dry" : "pen"), 2);
        } else if (dipping <= 0) {
            writing = true;
            sample();
        }
    }

    private boolean over(String node, float width, float depth) {
        Vector3f p = view.pointerOn(node, 0).orElse(null);
        return p != null && Math.abs(p.x) <= width && Math.abs(p.z) <= depth;
    }

    private void zoom() {
        if (!filled(SLOT_PAPER) || menu.paperRolled() || movingPaper || unfurl < 1) return;
        if (view.currentGlance().isPresent()) view.glanceBack();
        else view.glance("detail");
    }

    @Override
    public boolean onScroll(StationView view, String node, double amount) {
        if (menu == null || writing || movingPaper || unfurl < 1 || amount == 0) return false;
        if (over("book", 4.3F, 4.4F)) browse(amount > 0 ? -1 : 1);
        else if (filled(SLOT_PAPER) && !menu.paperRolled() && (over("sheet", HALF, HALF) || "rule".equals(node))) {
            if (amount > 0) view.glance("detail");
            else view.glanceBack();
        } else return false;
        return true;
    }

    @Override
    public boolean onKey(StationView view, int key, int scanCode, int modifiers) {
        if (menu == null || writing || movingPaper || unfurl < 1 || key != GLFW.GLFW_KEY_Z) return false;
        zoom();
        return true;
    }

    private void sample() {
        if (!writing) return;
        if (menu.state() != TracingState.READY && menu.state() != TracingState.DRAWING) {
            lift();
            return;
        }
        // Stroke.point is camera-facing. Only the horizontal plane stays on the paper when zooming.
        Vector3f p = view.pointerOn("sheet", 0).orElse(null);
        if (p == null || Math.abs(p.x) > HALF || Math.abs(p.z) > HALF) {
            lift();
            return;
        }
        int x = (int) ((p.x + HALF) * TracingRules.CANVAS_PIXELS / (2 * HALF));
        int y = (int) ((p.z + HALF) * TracingRules.CANVAS_PIXELS / (2 * HALF));
        if (sampled) {
            if (x == lastX && y == lastY) return;
            ink -= (float) Math.hypot(x - lastX, y - lastY);
        }
        ClientTracing.sample(x, y);
        sampled = true;
        lastX = x;
        lastY = y;
        if (ink <= 0) {
            lift();
            view.showCaption(label("dry"), 3);
        }
    }

    private void lift() {
        if (sampled) {
            ClientTracing.lift();
            ClientTracing.flush();
        }
        sampled = writing = false;
    }

    @Override
    public void tick(StationView view) {
        if (menu == null) return;
        if (catalog != BlueprintDefinitionRepository.drawingCatalog()) refreshPages();
        ClientTracing.flush();
        TracingState state = menu.state();
        if (state != lastState) {
            lastState = state;
            if (state == TracingState.DONE || state == TracingState.RUINED) {
                lift();
                holding = false;
                view.glanceBack();
                String caption = state == TracingState.DONE ? "take"
                        : hasPaperInInventory() ? "ruined" : "out_of_paper";
                view.showCaption(label(caption), 3);
            }
        }
    }

    @Override
    public void frame(StationView view, float delta) {
        boolean hidden = view.isBlockHidden();
        node("desk").setVisible(hidden);
        if (turn == 0 || opening < 1) {
            opening = Math.max(0, Math.min(1, opening + delta * (reading ? 2.1F : -2.35F)));
            if (!reading) turn = 0;
        }
        node("cover").setVisible(hidden && opening == 0);
        boolean active = menu != null && view.isFocused();
        boolean bottle = active && hasInk();
        if (!bottle) holding = false;
        boolean placed = active && filled(SLOT_INK);
        String hint = !placed ? "ink" : !bottle ? "empty" : holding ? "dip" : "take_pen";
        if (!hint.equals(inkHint)) {
            inkHint = hint;
            node("ink").setTooltip(label(hint));
        }
        node("hint").setVisible(hidden && active && !placed);
        node("bottle").setVisible(hidden && placed);
        if (menu == null || !menu.paperRolled()) movingPaper = false;
        if (movingPaper) {
            view.cursorOn(20).ifPresent(p -> node("loose").moveTo(p.x, PAPER_Y, p.z, 0));
        }
        if (active && unfurl < 1) {
            unfurl = Math.min(1, unfurl + delta * 1.45F);
            if (unfurl == 1 && filled(SLOT_PAPER)) view.showCaption(label("scale"), 2);
        }
        boolean rolled = active && menu.paperRolled() && filled(SLOT_PAPER);
        boolean vacant = active && !filled(SLOT_PAPER);
        node("roll_hint").setVisible(hidden && vacant);
        node("scroll").setVisible(hidden && rolled && !movingPaper && unfurl == 1);
        node("roll").setEnabled(vacant || rolled);
        String paperAction = vacant ? "place_paper" : rolled && !movingPaper && unfurl == 1 ? "paper" : "";
        if (!paperAction.equals(paperHint)) {
            paperHint = paperAction;
            Component tip = paperAction.isEmpty() ? null : label(paperAction);
            node("sheet").setTooltip(tip);
            node("roll").setTooltip(tip);
        }
        node("pen").setVisible(hidden && bottle);
        node("feather").setEnabled(bottle && !holding && !vacant && !rolled);
        if (!active) return;
        if (opening == 1) turn = Math.copySign(Math.max(0, Math.abs(turn) - 3.1F * delta), turn);
        dipping = Math.max(0, dipping - delta);
        // The tall plume would cover the next line, especially in the close-up.
        float inHand = holding ? 1 - Math.min(1, dipping / 0.15F) : 0;
        node("pen").scaleTo(1 - inHand * 0.47F, 0);
        node("pen").rotateTo(inHand * 43, 0, inHand * 7, 0);
        if (holding && dipping > 0) {
            float depth = (float) Math.sin(Math.PI * dipping / 0.32F);
            node("pen").moveTo(7.2F, 19.55F - 1.25F * depth, 11, 0);
        } else if (!holding) {
            node("pen").moveTo(7.55F, 17.66F, 11, 0);
        } else {
            // The ink well stands above the paper. Reproject to the rim so the nib stays under the cursor.
            float height = writing ? PAPER_Y + 0.02F : PAPER_Y + 0.45F;
            if (!writing) {
                if (node("ink").isHovered() || over("ink", 2.4F, 2.5F)) height = 19.9F;
                else if (node("book").isHovered()) height = 18.4F;
                else if (node("roll").isHovered()) height = 18.4F;
                else if (node("rule").isHovered()) height = 16.9F;
            }
            Vector3f p = view.cursorOn(writing ? PAPER_Y : height).orElse(null);
            if (p != null) node("pen").moveTo(p.x, height, p.z, 0);
        }
    }
}
