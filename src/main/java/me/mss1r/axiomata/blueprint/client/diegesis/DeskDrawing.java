package me.mss1r.axiomata.blueprint.client.diegesis;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import me.mss1r.axiomata.ResourceIds;
import me.mss1r.axiomata.blueprint.BlueprintCommon;
import me.mss1r.axiomata.blueprint.api.definition.BlueprintDefinitions;
import me.mss1r.axiomata.blueprint.client.ClientTracing;
import me.mss1r.axiomata.blueprint.client.renderer.InkTextures;
import me.mss1r.axiomata.blueprint.item.BlueprintItem;
import me.mss1r.axiomata.blueprint.menu.DrawingTableMenu;
import me.mss1r.axiomata.blueprint.tracing.BlueprintOutline;
import me.mss1r.axiomata.blueprint.tracing.TracingState;
import me.mss1r.axiomata.blueprint.tracing.TracingRules;
import me.mss1r.axiomata.blueprint.tracing.TracingSession;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

final class DeskDrawing {
    private static final ResourceLocation PAPER = ResourceIds.id(BlueprintCommon.MOD_ID, "textures/gui/paper.png");
    private final List<Line> lines = new ArrayList<>();
    private TracingSession lastSession;
    private float coverage;
    private float cornerX, cornerZ;
    private static final ResourceLocation TABLE = ResourceIds.id(BlueprintCommon.MOD_ID, "textures/block/drawing_table.png");
    private record Spread(ItemStack icon, List<ItemStack> materials, String number) {}
    private Spread current, previous;

    void page(String id, int page, int count) {
        var recipe = BlueprintDefinitions.get(id);
        previous = current;
        var materials = recipe.totals().stream().map(m -> {
            ItemStack stack = m.displayStack();
            stack.setCount(m.count());
            return stack;
        }).toList();
        current = new Spread(BlueprintItem.createResultStack(recipe), materials, page + " / " + count);
    }

    void close() {
        current = previous = null;
        lastSession = null;
        lines.clear();
        InkTextures.clear();
    }

    private final ItemStack paper = new ItemStack(Items.PAPER);

    void paperGuide(PoseStack pose, MultiBufferSource buffers, int light, boolean hover) {
        int tint = hover ? 0xffe6ba : 0xba9469;
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i * 90));
            pose.translate(-5.4F, 0, -5.92F);
            plane(pose, buffers, light, PAPER, 1.2F, 0.16F, 0, tint);
            pose.translate(-0.52F, 0, 0.6F);
            plane(pose, buffers, light, PAPER, 0.16F, 1.04F, 0, tint);
            pose.popPose();
        }
        item(pose, buffers, light, paper, 0, 0, hover ? 2 : 1.75F);
    }

    void roll(PoseStack pose, MultiBufferSource buffers, int light, float progress, float startX, float startZ) {
        float lift = 1 - ease(Math.min(1, progress / 0.26F));
        float remaining = 12 * (1 - ease(Math.max(0, (progress - 0.24F) / 0.76F)));
        pose.pushPose();
        pose.translate((startX - 6) * remaining / 12, 3.92F * lift, startZ * lift);
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(PAPER));
        if (remaining < 12) quad(pose, out, light, 0xffffff, 0, remaining / 12, 0, 1, 1, 12, 12);

        // Each strip keeps its place on the texture as it rolls off onto the desk.
        float x = remaining - 6, y = 0, u = remaining / 12;
        for (int i = 1; i <= 60; i++) {
            float s = Math.min(remaining, i * 0.2F);
            float r = 0.84F - 0.019F * s;
            float angle = s / (0.84F - 0.0095F * s);
            float nextX = remaining - 6 - r * (float) Math.sin(angle);
            float nextY = 0.84F - r * (float) Math.cos(angle);
            float nextU = (remaining - s) / 12;
            int shade = 0x010101 * (int) (217 - 36 * Math.cos(angle));
            vertex(pose, out, light, shade, nextY, nextU, 0, nextX, -6);
            vertex(pose, out, light, shade, nextY, nextU, 1, nextX, 6);
            vertex(pose, out, light, shade, y, u, 1, x, 6);
            vertex(pose, out, light, shade, y, u, 0, x, -6);
            if (s >= remaining) break;
            x = nextX;
            y = nextY;
            u = nextU;
        }
        pose.popPose();
    }

    void sheet(PoseStack pose, MultiBufferSource buffers, int light, DrawingTableMenu menu) {
        plane(pose, buffers, light, PAPER, 12, 12, 0, 0xffffff);
        BlueprintOutline outline = ClientTracing.outline();
        TracingSession session = ClientTracing.session();
        if (outline == null || session == null) return;
        if (lastSession != session) findCorner(outline);
        boolean done = menu.state() == TracingState.DONE;
        VertexConsumer pen = buffers.getBuffer(RenderType.entityCutoutNoCull(InkTextures.white(outline.texture())));
        if (done) {
            // The server accepts a slightly wider stroke. Don't leave pale gaps on a finished plan.
            quad(pose, pen, light, 0x293d7c, 0.024F, 0, 0, 1, 1, 12, 12);
        } else {
            if (lastSession != session || coverage != session.coverage()) {
                coverage = session.coverage();
                cacheLines(outline, session);
            }
            int guide = coverage >= TracingRules.HINT_COVERAGE ? 0xb94c26 : 0x9d8460;
            for (Line run : lines) {
                quad(pose, pen, light, run.ink ? 0x293d7c : guide, 0.024F,
                        run.u, run.v, run.u2, run.v2, 12, 12);
            }
        }
        lastSession = session;
        if (menu.state() == TracingState.IDLE) return;
        int progress = done ? 100 : Math.min(99, Math.round(100 * menu.coverage()));
        int color = menu.wanderBudget() > 0 && menu.wandered() >= menu.wanderBudget() * 0.8F
                ? 0xff932d1d : 0xff61442b;
        label(pose, buffers, light, progress + "%", cornerX, cornerZ, 0.072F, 1.65F, color);
    }

    // A long diagonal drawing can run right into the usual bottom-right corner.
    private void findCorner(BlueprintOutline outline) {
        var mask = outline.mask();
        int n = mask.resolution();
        int best = Integer.MAX_VALUE;
        for (int corner = 0; corner < 4; corner++) {
            boolean right = (corner & 1) == 0;
            boolean bottom = (corner & 2) == 0;
            int hits = 0;
            for (int y = 0; y < n / 8; y++) {
                for (int x = 0; x < n / 5; x++) {
                    if (mask.ink(right ? n - 1 - x : x, bottom ? n - 1 - y : y)) hits++;
                }
            }
            if (hits < best) {
                best = hits;
                cornerX = right ? 4.5F : -4.5F;
                cornerZ = bottom ? 4.8F : -5.35F;
                if (best == 0) break;
            }
        }
    }

    // Only the colour comes from the hit mask. The fine edges still come from the original drawing.
    private void cacheLines(BlueprintOutline outline, TracingSession session) {
        lines.clear();
        if (coverage == 0) {
            lines.add(new Line(0, 0, 1, 1, false));
            return;
        }
        var mask = outline.mask();
        int n = mask.resolution();
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n;) {
                int start = x;
                boolean ink = session.covered(x++, y);
                while (x < n && session.covered(x, y) == ink) x++;
                lines.add(new Line((float) start / n, (float) y / n, (float) x / n, (float) (y + 1) / n, ink));
            }
        }
    }

    private record Line(float u, float v, float u2, float v2, boolean ink) {}

    void book(PoseStack pose, MultiBufferSource buffers, int light, float opening, float turn) {
        if (current == null) return;
        float flat = ease(opening);
        float closed = 1 - flat;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-22.5F * closed));
        // Keep the spine between the two stacks. Closed, the upper stack rests on the lower one.
        pose.translate(-3 * closed, 0, 0);
        pose.scale(1 + closed / 3, 1, 1 + closed / 15);
        binding(pose, buffers, light, 1);
        pageSide(pose, buffers, light, turn < 0 ? previous : current, false);
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(-180 * closed));
        binding(pose, buffers, light, -1);
        pageSide(pose, buffers, light, turn > 0 ? previous : current, true);
        pose.popPose();

        if (turn != 0 && previous != null) {
            float t = ease(1 - Math.abs(turn));
            boolean front = t < 0.5F;
            float angle = (front ? t : t - 1) * Math.signum(turn) * 180;
            pose.pushPose();
            pose.translate(0, 0.15, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(angle));
            pageSide(pose, buffers, light, front ? previous : current, front == (turn < 0));
            pose.popPose();
        }
        pose.popPose();
    }

    private static float ease(float t) {
        return t * t * (3 - 2 * t);
    }

    private static void binding(PoseStack pose, MultiBufferSource buffers, int light, int side) {
        pose.pushPose();
        pose.translate(2.25 * side, -0.53, 0);
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TABLE));
        // The cover and fore edge use the same patches as the ledger on the block.
        leather(pose, out, light, 4.5F, 7.5F, 0.49F, 32, 12, 38, 20);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(180));
        leather(pose, out, light, 4.5F, 7.5F, 0.5F, 32, 12, 38, 20);
        pose.popPose();
        for (int sign = -1; sign <= 1; sign += 2) {
            pose.pushPose();
            pose.mulPose(Axis.XP.rotationDegrees(sign * 90));
            leather(pose, out, light, 4.5F, 1, 3.75F, 32, 20, 42, 24);
            pose.popPose();
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotationDegrees(sign * 90));
            leather(pose, out, light, 1, 7.5F, 2.25F, 32, 20, 34, 21);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void leather(PoseStack pose, VertexConsumer out, int light, float w, float d, float y,
                                int u0, int v0, int u1, int v1) {
        float u = u0 / 64F, v = v0 / 64F, u2 = u1 / 64F, v2 = v1 / 64F;
        vertex(pose, out, light, 0xffffff, y, u, v, -w / 2, -d / 2);
        vertex(pose, out, light, 0xffffff, y, u, v2, -w / 2, d / 2);
        vertex(pose, out, light, 0xffffff, y, u2, v2, w / 2, d / 2);
        vertex(pose, out, light, 0xffffff, y, u2, v, w / 2, -d / 2);
    }

    private static void pageSide(PoseStack pose, MultiBufferSource buffers, int light, Spread spread, boolean left) {
        pose.pushPose();
        pose.translate(left ? -2.17 : 2.17, 0, 0);
        plane(pose, buffers, light, PAPER, 4.22F, 6.95F, 0, left ? 0xffffff : 0xf9eed6);
        if (left) {
            label(pose, buffers, light, spread.icon.getHoverName().getString(), 0, -2.7F, 0.071F, 3.8F);
            item(pose, buffers, light, spread.icon, 0, 0, 2.95F);
            label(pose, buffers, light, spread.number, 0, 2.3F, 0.065F, 3.7F);
        } else {
            for (int i = 0; i < spread.materials.size(); i++) {
                ItemStack stack = spread.materials.get(i);
                float x = -0.95F + 1.8F * (i % 2);
                float z = -2.4F + (i / 2) * 1.55F;
                item(pose, buffers, light, stack, x - 0.12F, z, 1.05F);
                label(pose, buffers, light, Integer.toString(stack.getCount()), x + 0.4F, z + 0.33F, 0.048F, 0.82F);
            }
        }
        pose.popPose();
    }

    private static void item(PoseStack pose, MultiBufferSource buffers, int light, ItemStack stack, float x, float z, float size) {
        Minecraft mc = Minecraft.getInstance();
        pose.pushPose();
        pose.translate(x, 0.09, z);
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.scale(size, size, 0.08F);
        mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.GUI, light, OverlayTexture.NO_OVERLAY, pose, buffers, mc.level, 0);
        pose.popPose();
    }

    private static void label(PoseStack pose, MultiBufferSource buffers, int light, String text, float x, float z, float scale, float width) {
        label(pose, buffers, light, text, x, z, scale, width, 0xff422814);
    }

    private static void label(PoseStack pose, MultiBufferSource buffers, int light, String text, float x, float z, float scale, float width, int color) {
        Font font = Minecraft.getInstance().font;
        float size = Math.min(scale, width / Math.max(1, font.width(text)));
        pose.pushPose();
        pose.translate(x, 0.07, z);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(size, size, -size);
        font.drawInBatch(text, -font.width(text) / 2F, 0, color, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, light);
        pose.popPose();
    }

    private static void plane(PoseStack pose, MultiBufferSource buffers, int light, ResourceLocation texture,
                              float width, float depth, float y, int color) {
        quad(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(texture)), light, color, y, 0, 0, 1, 1, width, depth);
    }

    private static void quad(PoseStack pose, VertexConsumer out, int light, int color, float y,
                             float u, float v, float u2, float v2, float w, float d) {
        point(pose, out, light, color, y, u, v, w, d);
        point(pose, out, light, color, y, u, v2, w, d);
        point(pose, out, light, color, y, u2, v2, w, d);
        point(pose, out, light, color, y, u2, v, w, d);
    }

    private static void point(PoseStack pose, VertexConsumer out, int light, int color, float y,
                              float u, float v, float w, float d) {
        float x = (u - 0.5F) * w;
        float z = (v - 0.5F) * d;
        vertex(pose, out, light, color, y, u, v, x, z);
    }

    private static void vertex(PoseStack pose, VertexConsumer out, int light, int color, float y,
                               float u, float v, float x, float z) {
        //? if <1.21 {
        /*out.vertex(pose.last().pose(), x, y, z).color(color | 0xff000000).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.last().normal(), 0, 1, 0).endVertex();
        *///?} else {
        out.addVertex(pose.last().pose(), x, y, z).setColor(color | 0xff000000).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(), 0, 1, 0);
        //?}
    }
}
