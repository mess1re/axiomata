package me.mss1r.axiomata.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import me.mss1r.axiomata.ballistics.client.CrackRenderAccess;
import me.mss1r.axiomata.ballistics.client.CrackRenderCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
//? if <1.21 {
/*import com.mojang.blaze3d.vertex.PoseStack;
*///?} else {
import net.minecraft.client.DeltaTracker;
//?}
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.server.level.BlockDestructionProgress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.SortedSet;

@Mixin(LevelRenderer.class)
public abstract class LevelCrackRenderMixin implements CrackRenderAccess {
    @Shadow private Frustum cullingFrustum;
    @Shadow private Frustum capturedFrustum;
    @Unique private Vec3 axiomata$camera;
    @Unique private final CrackRenderCache axiomata$cracks = new CrackRenderCache();

    @Override public CrackRenderCache axiomata$crackCache() { return axiomata$cracks; }

    @Inject(method = "renderLevel", at = @At("HEAD"))
    //? if <1.21 {
    /*private void axiomata$camera(PoseStack poses, float partialTick, long finishTime, boolean outline, Camera camera,
                                  GameRenderer renderer, LightTexture light, Matrix4f projection, CallbackInfo ci) {
    *///?} else {
    private void axiomata$camera(DeltaTracker delta, boolean outline, Camera camera, GameRenderer renderer,
                                 LightTexture light, Matrix4f view, Matrix4f projection, CallbackInfo ci) {
    //?}
        axiomata$camera = camera.getPosition();
        //? if <1.21 {
        /*axiomata$cracks.setWorldPose(poses.last().pose());
        *///?} else {
        axiomata$cracks.setWorldPose(null);
        //?}
    }

    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target =
            "Lit/unimi/dsi/fastutil/longs/Long2ObjectMap;long2ObjectEntrySet()Lit/unimi/dsi/fastutil/objects/ObjectSet;"))
    private ObjectSet<Long2ObjectMap.Entry<SortedSet<BlockDestructionProgress>>> axiomata$cachedCracks(
            Long2ObjectMap<SortedSet<BlockDestructionProgress>> progress,
            Operation<ObjectSet<Long2ObjectMap.Entry<SortedSet<BlockDestructionProgress>>>> original) {
        Frustum frustum = capturedFrustum != null ? capturedFrustum : cullingFrustum;
        return original.call(axiomata$cracks.prepare(progress, frustum, axiomata$camera));
    }

    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endBatch()V"))
    private void axiomata$drawCracks(MultiBufferSource.BufferSource buffers, Operation<Void> original) {
        if (buffers == Minecraft.getInstance().renderBuffers().crumblingBufferSource()) {
            try {
                axiomata$cracks.draw();
                original.call(buffers);
            } finally {
                axiomata$cracks.endPass();
            }
        } else original.call(buffers);
    }

    @Inject(method = "setSectionDirty(IIIZ)V", at = @At("HEAD"))
    private void axiomata$invalidateCracks(int x, int y, int z, boolean playerChanged, CallbackInfo ci) {
        axiomata$cracks.invalidateSection(x, y, z);
    }

    @Inject(method = {"allChanged", "setLevel", "close"}, at = @At("HEAD"))
    private void axiomata$clearCracks(CallbackInfo ci) { axiomata$cracks.close(); }
}
