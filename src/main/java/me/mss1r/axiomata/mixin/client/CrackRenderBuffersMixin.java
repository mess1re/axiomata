package me.mss1r.axiomata.mixin.client;

//? if <1.21 {
/*import com.mojang.blaze3d.vertex.BufferBuilder;
*///?} else {
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
//?}
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.ModelBakery;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.LinkedHashMap;

@Mixin(RenderBuffers.class)
public abstract class CrackRenderBuffersMixin {
    //? if <1.21 {
    /*@Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MultiBufferSource;immediate(Lcom/mojang/blaze3d/vertex/BufferBuilder;)Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;"))
    private MultiBufferSource.BufferSource axiomata$groupCracks(BufferBuilder fallback) {
        var buffers = new LinkedHashMap<RenderType, BufferBuilder>();
        for (RenderType type : ModelBakery.DESTROY_TYPES) buffers.put(type, new BufferBuilder(256));
    *///?} else {
    @Redirect(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MultiBufferSource;immediate(Lcom/mojang/blaze3d/vertex/ByteBufferBuilder;)Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;"))
    private MultiBufferSource.BufferSource axiomata$groupCracks(ByteBufferBuilder fallback) {
        var buffers = new LinkedHashMap<RenderType, ByteBufferBuilder>();
        for (RenderType type : ModelBakery.DESTROY_TYPES) buffers.put(type, new ByteBufferBuilder(1536));
    //?}
        return MultiBufferSource.immediateWithBuffers(buffers, fallback);
    }
}
