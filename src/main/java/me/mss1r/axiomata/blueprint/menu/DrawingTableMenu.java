package me.mss1r.axiomata.blueprint.menu;

import me.mss1r.axiomata.blueprint.config.BlueprintServerConfig;
import me.mss1r.axiomata.blueprint.blockentity.DrawingTableBlockEntity;
import me.mss1r.axiomata.blueprint.tracing.BlueprintOutline;
import me.mss1r.axiomata.blueprint.tracing.TracingRules;
import me.mss1r.axiomata.blueprint.tracing.TracingSession;
import me.mss1r.axiomata.blueprint.tracing.TracingState;
import me.mss1r.axiomata.blueprint.api.definition.BlueprintDefinition;
import me.mss1r.axiomata.blueprint.api.definition.BlueprintDefinitions;
import me.mss1r.axiomata.blueprint.api.event.BlueprintCreatedEvent;
import me.mss1r.axiomata.blueprint.api.event.BlueprintCreationCheckEvent;
import me.mss1r.axiomata.blueprint.api.event.BlueprintEvents;
import me.mss1r.axiomata.blueprint.item.BlueprintItem;
import me.mss1r.axiomata.blueprint.registry.BlueprintItems;
import me.mss1r.axiomata.blueprint.registry.BlueprintMenus;
import me.mss1r.axiomata.blueprint.network.NetworkHandler;
import me.mss1r.axiomata.blueprint.network.S2CTracingStatePacket;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.Predicate;

public class DrawingTableMenu extends AbstractContainerMenu {
    private final SimpleContainer container;
    private final ContainerData data;
    private final net.minecraft.world.level.Level level;
    private final BlockPos tablePos;
    private final Player viewer;
    private long lastSheetRevision = Long.MIN_VALUE;
    private BlueprintOutline lastOutline;

    // A delayed connection can deliver several client ticks at once.
    private static final int BURST_TICKS = 4;
    private static final int BURST_SAMPLES = BURST_TICKS * TracingRules.MAX_SAMPLES_PER_TICK;
    private long strokeTick;
    private int availableSamples = BURST_SAMPLES;
    private TracingSession.Pen pen;
    private long lastInkRevision;
    private boolean missedSamples;

    public DrawingTableMenu(int id, Inventory playerInv, DrawingTableBlockEntity table, ContainerData data) {
        this(id, playerInv, table.getContainer(), data, table.getBlockPos());
    }

    // The client gets the slots and counters from the menu. Only the server needs the block position.
    public DrawingTableMenu(int id, Inventory playerInv) {
        this(id, playerInv, new SimpleContainer(DrawingTableBlockEntity.SLOT_COUNT),
                new net.minecraft.world.inventory.SimpleContainerData(DrawingTableBlockEntity.DATA_COUNT), null);
    }

    private DrawingTableMenu(int id, Inventory playerInv, SimpleContainer container, ContainerData data, BlockPos pos) {
        super(BlueprintMenus.DRAWING_TABLE_MENU.get(), id);
        this.container = container;
        this.data = data;
        this.level = playerInv.player.level();
        this.tablePos = pos;
        this.viewer = playerInv.player;

        addSlot(new LockedSlot(container, DrawingTableBlockEntity.SLOT_PAPER,
                DrawingTableLayout.slotX(DrawingTableLayout.PAPER_FRAME_X), DrawingTableLayout.slotY(),
                stack -> stack.is(Items.PAPER)));

        addSlot(new LockedSlot(container, DrawingTableBlockEntity.SLOT_INK,
                DrawingTableLayout.slotX(DrawingTableLayout.INK_FRAME_X), DrawingTableLayout.slotY(),
                stack -> stack.getItem() == BlueprintItems.INK_BLOCK.get()));

        addSlot(new LockedSlot(container, DrawingTableBlockEntity.SLOT_RESULT,
                DrawingTableLayout.slotX(DrawingTableLayout.RESULT_FRAME_X), DrawingTableLayout.slotY(),
                stack -> false));

        addDataSlots(data);
    }

    private static final class LockedSlot extends Slot {
        private final Predicate<ItemStack> placementRule;

        private LockedSlot(SimpleContainer container, int index, int x, int y, Predicate<ItemStack> placementRule) {
            super(container, index, x, y);
            this.placementRule = placementRule;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return placementRule.test(stack);
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }

    public SimpleContainer getContainer() {
        return container;
    }

    public DrawingTableBlockEntity table() {
        return tablePos != null && level.getBlockEntity(tablePos) instanceof DrawingTableBlockEntity table
                && table.getContainer() == container ? table : null;
    }
    public TracingState state() {
        return TracingState.byOrdinal(data.get(DrawingTableBlockEntity.DATA_STATE));
    }

    public boolean paperRolled() {
        return data.get(DrawingTableBlockEntity.DATA_ROLLED) != 0;
    }

    public float coverage() {
        return data.get(DrawingTableBlockEntity.DATA_COVERAGE) / 1000.0F;
    }

    public int wandered() {
        return data.get(DrawingTableBlockEntity.DATA_WANDERED);
    }

    public int wanderBudget() {
        return data.get(DrawingTableBlockEntity.DATA_WANDER_BUDGET);
    }

    public void stroke(byte[] points, boolean lift) {
        DrawingTableBlockEntity table = table();
        if (table == null || !stillValid(viewer)) return;
        long now = level.getGameTime();
        int elapsed = (int) Math.max(0, Math.min(now - strokeTick, BURST_TICKS));
        strokeTick = now;
        availableSamples = Math.min(BURST_SAMPLES,
                availableSamples + elapsed * TracingRules.MAX_SAMPLES_PER_TICK);

        int count = points.length / 2;
        if (count == 0 && (!lift || pen == null)) return;
        if (count > availableSamples) {
            // Don't join the two ends of a missing stretch across the middle of the drawing.
            if (pen == null) {
                lastInkRevision = -1;
                return;
            }
            missedSamples = true;
            pen = new TracingSession.Pen();
            if (!lift) return;
        } else if (count > 0) {
            availableSamples -= count;
            int[] samples = new int[count * 2];
            for (int i = 0; i < samples.length; i++) samples[i] = points[i] & 0xFF;
            if (pen == null) pen = new TracingSession.Pen();
            table.trace(pen, samples, count);
        }
        if (lift) finishStroke(table);
        refreshResult();
        broadcastChanges();
    }

    private void finishStroke(DrawingTableBlockEntity table) {
        if (pen != null) {
            boolean upToDate = lastInkRevision == table.inkRevision();
            table.liftPen();
            pen = null;
            // Only other viewers need the new ink, unless the server skipped some of our points.
            if (upToDate) lastInkRevision = table.inkRevision();
        }
        if (missedSamples) {
            lastInkRevision = -1;
            missedSamples = false;
        }
    }

    @Override
    public void slotsChanged(net.minecraft.world.Container changed) {
        refreshResult();
        super.slotsChanged(changed);
    }

    @Override
    public void broadcastChanges() {
        DrawingTableBlockEntity table = table();
        BlueprintOutline outline = table == null ? null : table.outline();
        if (outline != lastOutline) {
            // A reload can bring a disabled drawing back while the menu is still open.
            lastOutline = outline;
            lastSheetRevision = Long.MIN_VALUE;
            refreshResult();
        } else if (table != null && !container.getItem(DrawingTableBlockEntity.SLOT_RESULT).isEmpty()
                && table.state() != TracingState.DONE) {
            container.setItem(DrawingTableBlockEntity.SLOT_RESULT, ItemStack.EMPTY);
        }
        super.broadcastChanges();
        if (viewer instanceof ServerPlayer player && table != null
                && (table.sheetRevision() != lastSheetRevision || pen == null && table.inkRevision() != lastInkRevision)) {
            pen = null;
            missedSamples = false;
            lastInkRevision = table.inkRevision();
            lastSheetRevision = table.sheetRevision();
            if (outline != null) NetworkHandler.sendToPlayer(player, S2CTracingStatePacket.of(table, outline));
        }
    }

    public void refreshResult() {
        DrawingTableBlockEntity table = table();
        if (table == null) {
            return;
        }
        table.notePaperChanged();
        ItemStack shown = ItemStack.EMPTY;
        if (table.state() == TracingState.DONE) {
            BlueprintDefinition recipe = BlueprintDefinitions.get(table.blueprintId());
            if (recipe != null) {
                shown = BlueprintItem.create(recipe, table.blueprintId());
            }
        }
        container.setItem(DrawingTableBlockEntity.SLOT_RESULT, shown);
    }

    @Override
    public boolean stillValid(Player player) {
        if (player.level() != this.level) {
            return false;
        }
        if (tablePos == null) {
            return level.isClientSide;
        }
        if (table() == null) {
            return false;
        }
        double dx = player.getX() - (tablePos.getX() + 0.5);
        double dy = player.getY() - (tablePos.getY() + 0.5);
        double dz = player.getZ() - (tablePos.getZ() + 0.5);
        return (dx * dx + dy * dy + dz * dz) <= 64.0;
    }

    public ItemStack takeResult(Player player) {
        DrawingTableBlockEntity table = table();
        if (table == null || table.state() != TracingState.DONE) {
            return ItemStack.EMPTY;
        }
        BlueprintDefinition recipe = BlueprintDefinitions.get(table.blueprintId());
        if (recipe == null) {
            return ItemStack.EMPTY;
        }

        ItemStack paper = container.getItem(DrawingTableBlockEntity.SLOT_PAPER);
        ItemStack ink = container.getItem(DrawingTableBlockEntity.SLOT_INK);
        if (paper.isEmpty() || ink.isEmpty() || ink.getItem() != BlueprintItems.INK_BLOCK.get()) {
            return ItemStack.EMPTY;
        }

        if (BlueprintServerConfig.disabled(table.blueprintId())) return ItemStack.EMPTY;
        ItemStack out = BlueprintItem.create(recipe, table.blueprintId());
        if (out.isEmpty()) {
            return ItemStack.EMPTY;
        }
        TracingSession session = table.session();
        BlueprintItem.stamp(out, player.getGameProfile().getName(),
                session == null ? 0 : session.wandered(),
                session == null ? 0 : session.wanderBudget());
        if (player instanceof ServerPlayer serverPlayer) {
            BlueprintCreationCheckEvent check = new BlueprintCreationCheckEvent(serverPlayer, out);
            BlueprintEvents.CREATION_CHECK.invoker().check(check);
            if (!check.allowed()) {
                return ItemStack.EMPTY;
            }
        }

        paper.shrink(1);
        ink.shrink(1);
        if (paper.getCount() <= 0) {
            container.setItem(DrawingTableBlockEntity.SLOT_PAPER, ItemStack.EMPTY);
        }
        if (ink.getCount() <= 0) {
            container.setItem(DrawingTableBlockEntity.SLOT_INK, new ItemStack(BlueprintItems.INKWELL.get()));
        }

        table.clearSheet();
        container.setItem(DrawingTableBlockEntity.SLOT_RESULT, ItemStack.EMPTY);
        broadcastChanges();

        if (player instanceof ServerPlayer serverPlayer) {
            BlueprintEvents.CREATED.invoker().created(new BlueprintCreatedEvent(serverPlayer, out));
        }
        return out;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index == DrawingTableBlockEntity.SLOT_RESULT) {
            ItemStack produced = takeResult(player);
            if (produced.isEmpty()) {
                return ItemStack.EMPTY;
            }
            if (!player.addItem(produced) && !produced.isEmpty()) {
                player.drop(produced, false);
            }
            return produced;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        DrawingTableBlockEntity table = table();
        if (table != null) finishStroke(table);
    }
}
