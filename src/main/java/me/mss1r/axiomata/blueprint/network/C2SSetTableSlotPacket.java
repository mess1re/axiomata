package me.mss1r.axiomata.blueprint.network;

import dev.architectury.networking.NetworkManager;
import me.mss1r.axiomata.ResourceIds;
import me.mss1r.axiomata.blueprint.blockentity.DrawingTableBlockEntity;
import me.mss1r.axiomata.blueprint.menu.DrawingTableMenu;
import me.mss1r.axiomata.blueprint.registry.BlueprintItems;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
//? if >=1.21 {
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import me.mss1r.axiomata.blueprint.BlueprintCommon;
//?}

//? if <1.21 {
/*public record C2SSetTableSlotPacket(int slot, Action action) {
*///?} else {
public record C2SSetTableSlotPacket(int slot, Action action) implements CustomPacketPayload {
    public static final Type<C2SSetTableSlotPacket> TYPE = new Type<>(
            ResourceIds.id(BlueprintCommon.MOD_ID, "set_table_slot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, C2SSetTableSlotPacket> STREAM_CODEC =
            StreamCodec.ofMember(C2SSetTableSlotPacket::write, C2SSetTableSlotPacket::decode);

    private void write(RegistryFriendlyByteBuf buffer) {
        encode(this, buffer);
    }

    @Override
    public Type<C2SSetTableSlotPacket> type() {
        return TYPE;
    }
    //?}

    public enum Action {
        REMOVE, INSERT, PLACE_ROLL, UNROLL
    }

    public C2SSetTableSlotPacket(int slot, boolean insert) {
        this(slot, insert ? Action.INSERT : Action.REMOVE);
    }

    public static void encode(C2SSetTableSlotPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.slot);
        buffer.writeEnum(packet.action);
    }

    public static C2SSetTableSlotPacket decode(FriendlyByteBuf buffer) {
        return new C2SSetTableSlotPacket(buffer.readVarInt(), buffer.readEnum(Action.class));
    }

    public static void handle(C2SSetTableSlotPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> {
            if (!(context.getPlayer() instanceof ServerPlayer player)
                    || !(player.containerMenu instanceof DrawingTableMenu menu)) {
                return;
            }
            if (!menu.stillValid(player)) {
                return;
            }
            Item expected = itemFor(packet.slot());
            if (expected == null) {
                return;
            }

            SimpleContainer container = menu.getContainer();
            if (packet.action == Action.UNROLL || packet.action == Action.PLACE_ROLL) {
                if (packet.slot != DrawingTableBlockEntity.SLOT_PAPER || menu.table() == null) return;
            }
            if (packet.action == Action.UNROLL) {
                menu.table().unroll();
            } else if (packet.action != Action.REMOVE) {
                if (!container.getItem(packet.slot()).isEmpty()) {
                    return;
                }
                ItemStack stack = takeFromInventory(player, expected);
                if (stack.isEmpty()) return;
                if (packet.action == Action.PLACE_ROLL) menu.table().insertRoll(stack);
                else container.setItem(packet.slot(), stack);
            } else {
                ItemStack removed = container.getItem(packet.slot());
                if (removed.isEmpty()) {
                    return;
                }
                container.setItem(packet.slot(), ItemStack.EMPTY);
                player.getInventory().placeItemBackInInventory(removed);
            }
            menu.slotsChanged(container);
            menu.broadcastChanges();
        });
    }

    private static Item itemFor(int slot) {
        if (slot == DrawingTableBlockEntity.SLOT_PAPER) {
            return Items.PAPER;
        }
        if (slot == DrawingTableBlockEntity.SLOT_INK) {
            return BlueprintItems.INK_BLOCK.get();
        }
        return null;
    }

    private static ItemStack takeFromInventory(ServerPlayer player, Item item) {
        for (int index = 0; index < player.getInventory().getContainerSize(); index++) {
            ItemStack stack = player.getInventory().getItem(index);
            if (!stack.isEmpty() && stack.getItem() == item) {
                ItemStack taken = player.getInventory().removeItem(index, 1);
                // The table menu has no player slots. -2 updates the inventory even while it's open.
                player.connection.send(new ClientboundContainerSetSlotPacket(-2, 0, index,
                        player.getInventory().getItem(index)));
                return taken;
            }
        }
        return ItemStack.EMPTY;
    }
}
