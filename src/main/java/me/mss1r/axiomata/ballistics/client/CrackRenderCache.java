package me.mss1r.axiomata.ballistics.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import me.mss1r.axiomata.mixin.client.MultipartCrackModels;
import me.mss1r.axiomata.mixin.client.WeightedCrackModels;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.client.resources.model.WeightedBakedModel;
import net.minecraft.client.resources.model.MultiPartBakedModel;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Iterator;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.SortedSet;

/** Static block overlays are uploaded once per section. Animated and transformed models keep their normal renderer. */
public final class CrackRenderCache implements AutoCloseable {
    private static final double RANGE_SQUARED = 32 * 32;
    private static final int MAX_RESIDENT_SECTIONS = 256;
    private final Long2ObjectMap<Entry> entries = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectMap<Section> sections = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectMap<SortedSet<BlockDestructionProgress>> dynamic = new Long2ObjectOpenHashMap<>();
    private final Map<BakedModel, Boolean> staticModels = new IdentityHashMap<>();
    private final Matrix4f worldPose = new Matrix4f();
    private final Matrix4f inverseWorldPose = new Matrix4f();
    private final Matrix4f blockPose = new Matrix4f();
    private boolean transformedView;
    private ClientLevel level;
    private Vec3 camera;
    private Frustum frustum;
    private long frame;
    private boolean active;
    private boolean building;

    /** Older renderers include the camera rotation in the block pose rather than the shader's view matrix. */
    public void setWorldPose(Matrix4f pose) {
        transformedView = pose != null;
        if (transformedView) {
            worldPose.set(pose);
            inverseWorldPose.set(pose).invert();
        }
    }

    public Long2ObjectMap<SortedSet<BlockDestructionProgress>> prepare(
            Long2ObjectMap<SortedSet<BlockDestructionProgress>> progress, Frustum frustum, Vec3 camera) {
        Minecraft minecraft = Minecraft.getInstance();
        this.level = minecraft.level;
        this.camera = camera;
        this.frustum = frustum;
        active = true;
        frame++;
        dynamic.clear();
        var structural = ClientBlockCracks.visibleProgress();
        for (var tracked : progress.long2ObjectEntrySet()) {
            long key = tracked.getLongKey();
            var vanilla = tracked.getValue();
            var own = structural.get(key);
            var selected = own == null ? vanilla : stronger(vanilla, own.progress());
            track(key, selected);
        }
        for (var tracked : structural.long2ObjectEntrySet()) {
            if (!progress.containsKey(tracked.getLongKey())) track(tracked.getLongKey(), tracked.getValue().progress());
        }
        Iterator<Entry> iterator = entries.values().iterator();
        while (iterator.hasNext()) {
            Entry entry = iterator.next();
            if (entry.seen == frame) continue;
            if (entry.section != null) {
                entry.section.blocks.remove(entry.pos.asLong());
                entry.section.dirty = true;
            }
            iterator.remove();
        }
        return dynamic;
    }

    static SortedSet<BlockDestructionProgress> stronger(SortedSet<BlockDestructionProgress> vanilla,
                                                        SortedSet<BlockDestructionProgress> structural) {
        return vanilla.isEmpty() || (!structural.isEmpty()
                && structural.last().getProgress() > vanilla.last().getProgress()) ? structural : vanilla;
    }

    private void track(long key, SortedSet<BlockDestructionProgress> progress) {
        if (progress.isEmpty()) return;
        int stage = progress.last().getProgress();
        Entry entry = entries.get(key);
        if (entry == null) { entry = new Entry(BlockPos.of(key)); entries.put(key, entry); }
        entry.seen = frame;
        if (entry.stage != stage) {
            entry.stage = stage;
            if (entry.section != null) entry.section.dirty = true;
        }
        if (!entry.cached) dynamic.put(key, progress);
    }

    /** Called after other mods have applied the block's render pose, including Sable's moving-world transform. */
    public boolean intercept(BlockState state, BlockPos pos, BlockAndTintGetter world, PoseStack poses) {
        if (!active || building) return false;
        Entry entry = entries.get(pos.asLong());
        Matrix4f pose = transformedView ? blockPose.set(inverseWorldPose).mul(poses.last().pose()) : poses.last().pose();
        if (entry != null && canCache(state, pos, pose)) {
            Section section = sections.computeIfAbsent(SectionPos.asLong(pos), Section::new);
            if (!entry.cached || entry.state != state) {
                entry.state = state;
                entry.cached = true;
                entry.section = section;
                section.blocks.put(pos.asLong(), entry);
                section.dirty = true;
            }
            return true;
        }
        // The supplied pose is camera-relative. Use it rather than a sublevel's storage coordinates for culling.
        AABB bounds = state.getShape(world, pos).isEmpty() ? new AABB(BlockPos.ZERO)
                : state.getShape(world, pos).bounds().minmax(new AABB(BlockPos.ZERO));
        Vector3f min = new Vector3f();
        Vector3f max = new Vector3f();
        pose.transformAab((float) bounds.minX, (float) bounds.minY, (float) bounds.minZ,
                (float) bounds.maxX, (float) bounds.maxY, (float) bounds.maxZ, min, max);
        return !visible(new AABB(min.x + camera.x, min.y + camera.y, min.z + camera.z,
                max.x + camera.x, max.y + camera.y, max.z + camera.z));
    }

    private boolean canCache(BlockState state, BlockPos pos, Matrix4f pose) {
        if (state.hasBlockEntity() || state.getRenderShape() != RenderShape.MODEL) return false;
        if (Math.abs(pose.m30() - (pos.getX() - camera.x)) > .001
                || Math.abs(pose.m31() - (pos.getY() - camera.y)) > .001
                || Math.abs(pose.m32() - (pos.getZ() - camera.z)) > .001) return false;
        if (Math.abs(pose.m00() - 1) + Math.abs(pose.m11() - 1) + Math.abs(pose.m22() - 1)
                + Math.abs(pose.m01()) + Math.abs(pose.m02()) + Math.abs(pose.m10())
                + Math.abs(pose.m12()) + Math.abs(pose.m20()) + Math.abs(pose.m21()) > .0001) return false;
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        return staticModels.computeIfAbsent(model, this::staticModel);
    }

    private boolean staticModel(BakedModel model) {
        if (model.getClass() == SimpleBakedModel.class) return true;
        if (model.getClass() == WeightedBakedModel.class) {
            for (var child : ((WeightedCrackModels) model).axiomata$models()) {
                //? if <1.21 {
                /*BakedModel childModel = child.getData();
                *///?} else {
                BakedModel childModel = child.data();
                //?}
                if (!staticModel(childModel)) return false;
            }
            return true;
        }
        if (model.getClass() == MultiPartBakedModel.class) {
            for (var child : ((MultipartCrackModels) model).axiomata$models())
                if (!staticModel(child.getRight())) return false;
            return true;
        }
        return false;
    }

    public void invalidateSection(int x, int y, int z) {
        Section section = sections.get(SectionPos.asLong(x, y, z));
        if (section == null) return;
        section.dirty = true;
        for (Entry entry : section.blocks.values()) entry.cached = false;
    }

    public void draw() {
        if (!active || level == null) return;
        Iterator<Section> iterator = sections.values().iterator();
        int resident = 0;
        while (iterator.hasNext()) {
            Section section = iterator.next();
            section.blocks.values().removeIf(entry -> !entry.cached);
            if (section.blocks.isEmpty()) {
                section.close();
                iterator.remove();
                continue;
            }
            if (level.hasChunkAt(section.origin) && visible(section.bounds)) {
                if (section.dirty) rebuild(section);
                section.used = frame;
                draw(section);
            }
            if (section.resident()) resident++;
        }
        // Eviction only discards GPU geometry. Damage data and overlays are rebuilt when their section is visible again.
        while (resident > MAX_RESIDENT_SECTIONS) {
            Section oldest = null;
            for (Section section : sections.values()) {
                if (section.resident() && section.used != frame && (oldest == null || section.used < oldest.used)) oldest = section;
            }
            if (oldest == null) break;
            oldest.close();
            resident--;
        }
    }

    private boolean visible(AABB bounds) {
        return bounds.distanceToSqr(camera) <= RANGE_SQUARED && (frustum == null || frustum.isVisible(bounds));
    }

    private void rebuild(Section section) {
        section.close();
        building = true;
        try {
            for (int stage = 0; stage < 10; stage++) {
                //? if <1.21 {
                /*var builder = Tesselator.getInstance().getBuilder();
                builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
                *///?} else {
                var builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
                //?}
                for (Entry entry : section.blocks.values()) {
                    if (entry.stage != stage) continue;
                    PoseStack poses = new PoseStack();
                    poses.translate(entry.pos.getX() - section.origin.getX(), entry.pos.getY() - section.origin.getY(),
                            entry.pos.getZ() - section.origin.getZ());
                    //? if <1.21 {
                    /*var vertices = new SheetedDecalTextureGenerator(builder, poses.last().pose(), poses.last().normal(), 1);
                    *///?} else {
                    var vertices = new SheetedDecalTextureGenerator(builder, poses.last(), 1);
                    //?}
                    Minecraft.getInstance().getBlockRenderer().renderBreakingTexture(entry.state, entry.pos, level, poses, vertices);
                }
                //? if <1.21 {
                /*var mesh = builder.endOrDiscardIfEmpty();
                *///?} else {
                var mesh = builder.build();
                //?}
                if (mesh != null) {
                    VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
                    section.buffers[stage] = buffer;
                    buffer.bind();
                    buffer.upload(mesh);
                }
            }
            section.dirty = false;
        } finally {
            building = false;
            VertexBuffer.unbind();
        }
    }

    private void draw(Section section) {
        Matrix4f view = new Matrix4f(RenderSystem.getModelViewMatrix());
        if (transformedView) view.mul(worldPose);
        view.translate(
                (float) (section.origin.getX() - camera.x), (float) (section.origin.getY() - camera.y),
                (float) (section.origin.getZ() - camera.z));
        for (int stage = 0; stage < section.buffers.length; stage++) {
            VertexBuffer buffer = section.buffers[stage];
            if (buffer == null) continue;
            RenderType type = ModelBakery.DESTROY_TYPES.get(stage);
            type.setupRenderState();
            try {
                buffer.bind();
                buffer.drawWithShader(view, RenderSystem.getProjectionMatrix(), RenderSystem.getShader());
            } finally {
                VertexBuffer.unbind();
                type.clearRenderState();
            }
        }
    }

    public void endPass() {
        active = false;
    }

    @Override public void close() {
        for (Section section : sections.values()) section.close();
        sections.clear();
        entries.clear();
        dynamic.clear();
        staticModels.clear();
        level = null;
        camera = null;
        frustum = null;
        active = false;
    }

    private static final class Entry {
        final BlockPos pos;
        int stage = -1;
        long seen;
        boolean cached;
        BlockState state;
        Section section;
        Entry(BlockPos pos) { this.pos = pos; }
    }

    private static final class Section implements AutoCloseable {
        final BlockPos origin;
        final AABB bounds;
        final Long2ObjectMap<Entry> blocks = new Long2ObjectOpenHashMap<>();
        final VertexBuffer[] buffers = new VertexBuffer[10];
        boolean dirty = true;
        long used;
        Section(long key) {
            origin = SectionPos.of(key).origin();
            bounds = new AABB(origin.getX(), origin.getY(), origin.getZ(),
                    origin.getX() + 16, origin.getY() + 16, origin.getZ() + 16).inflate(1);
        }
        boolean resident() {
            for (VertexBuffer buffer : buffers) if (buffer != null) return true;
            return false;
        }
        @Override public void close() {
            for (int i = 0; i < buffers.length; i++) {
                if (buffers[i] != null) buffers[i].close();
                buffers[i] = null;
            }
            dirty = true;
        }
    }
}
