package me.mss1r.axiomata.ballistics.network;

import dev.architectury.networking.NetworkManager;
import me.mss1r.axiomata.Axiomata;
import me.mss1r.axiomata.ResourceIds;
import net.minecraft.network.FriendlyByteBuf;
//? if >=1.21 {
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
//?}

//? if <1.21 {
/*public record BlockCrackS2CPacket(net.minecraft.resources.ResourceLocation dimension, net.minecraft.core.BlockPos pos, int stage) {
*///?} else {
public record BlockCrackS2CPacket(net.minecraft.resources.ResourceLocation dimension, net.minecraft.core.BlockPos pos, int stage) implements CustomPacketPayload {
    public static final Type<BlockCrackS2CPacket> TYPE = new Type<>(
            ResourceIds.id(Axiomata.MOD_ID, "structural_block_crack"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BlockCrackS2CPacket> STREAM_CODEC =
            StreamCodec.ofMember(BlockCrackS2CPacket::write, BlockCrackS2CPacket::decode);

    private void write(RegistryFriendlyByteBuf buffer) {
        encode(this, buffer);
    }

    @Override
    public Type<BlockCrackS2CPacket> type() {
        return TYPE;
    }
    //?}

    public static void encode(BlockCrackS2CPacket packet, FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(packet.dimension);
        buffer.writeBlockPos(packet.pos);
        buffer.writeVarInt(packet.stage);
    }

    public static BlockCrackS2CPacket decode(FriendlyByteBuf buffer) {
        return new BlockCrackS2CPacket(buffer.readResourceLocation(), buffer.readBlockPos(), buffer.readVarInt());
    }

    public static void handle(BlockCrackS2CPacket packet, NetworkManager.PacketContext context) {
        context.queue(() -> ClientHandler.receive(packet));
    }

    public static void register() {
        //? if >=1.21 {
        dev.architectury.utils.EnvExecutor.runInEnv(dev.architectury.utils.Env.SERVER, () -> () ->
                NetworkManager.registerS2CPayloadType(TYPE, STREAM_CODEC));
        //?}
        dev.architectury.utils.EnvExecutor.runInEnv(dev.architectury.utils.Env.CLIENT, () -> () -> {
            //? if <1.21 {
            /*NetworkManager.registerReceiver(NetworkManager.s2c(), id(),
                    (buffer, context) -> handle(decode(buffer), context));
            *///?} else {
            NetworkManager.registerReceiver(NetworkManager.s2c(), TYPE, STREAM_CODEC, BlockCrackS2CPacket::handle);
            //?}
            ClientHandler.register();
        });
    }

    public static void send(net.minecraft.server.level.ServerPlayer player, BlockCrackS2CPacket packet) {
        //? if <1.21 {
        /*FriendlyByteBuf buffer = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        encode(packet, buffer);
        NetworkManager.sendToPlayer(player, id(), buffer);
        *///?} else {
        NetworkManager.sendToPlayer(player, packet);
        //?}
    }

    private static net.minecraft.resources.ResourceLocation id() {
        return ResourceIds.id(Axiomata.MOD_ID, "structural_block_crack");
    }

    private static final class ClientHandler {
        private static void register() {
            me.mss1r.axiomata.ballistics.client.ClientBlockCracks.register();
        }
        private static void receive(BlockCrackS2CPacket packet) {
            me.mss1r.axiomata.ballistics.client.ClientBlockCracks.receive(packet.dimension, packet.pos, packet.stage);
        }
    }
}
