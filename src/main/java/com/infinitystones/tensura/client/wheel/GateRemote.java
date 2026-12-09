package com.infinitystones.tensura.client.wheel;

import com.infinitystones.tensura.InfinityStones;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The far side of a portal that can't be rendered live (another dimension, or beyond the client's chunks), rebuilt
 * from what the server sends ({@link GateScenes}): the blocks around the other end as a small mesh, faded into that
 * place's own sky by fog, and every entity standing there (players with their skins and gear, dropped items, mobs)
 * moving in real time. Drawn into the portal window image, seen through the tear like the live view.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class GateRemote {
    private static final long SCENE_STALE_MS = 1500, STEP_MS = 150;

    /** The block view around one gate end ("<uuid>:from" / ":to"). */
    private static final class View implements BlockAndTintGetter {
        final int r, down, up, side, sky;
        final BlockState[] states;
        final byte[] light;
        final Holder<Biome> biome;
        final Map<RenderType, VertexBuffer> meshes = new IdentityHashMap<>();
        boolean built;

        View(GatePayloads.GateBlocks m, Holder<Biome> biome) {
            r = m.r(); down = m.down(); up = m.up(); side = 2 * r + 1; sky = m.sky();
            states = new BlockState[m.states().length];
            for (int i = 0; i < states.length; i++) states[i] = Block.stateById(m.states()[i]);
            light = m.light();
            this.biome = biome;
        }

        private int index(int x, int y, int z) {
            if (x < -r || x > r || z < -r || z > r || y < -down || y > up) return -1;
            return ((y + down) * side + (z + r)) * side + (x + r);
        }

        @Override public BlockState getBlockState(BlockPos p) { int i = index(p.getX(), p.getY(), p.getZ()); return i < 0 ? Blocks.AIR.defaultBlockState() : states[i]; }
        @Override public FluidState getFluidState(BlockPos p) { return getBlockState(p).getFluidState(); }
        @Nullable @Override public BlockEntity getBlockEntity(BlockPos p) { return null; }
        @Override public int getHeight() { return 384; }
        @Override public int getMinBuildHeight() { return -64; }
        @Override public float getShade(Direction d, boolean shade) { var l = Minecraft.getInstance().level; return l == null ? 1F : l.getShade(d, shade); }
        @Override public LevelLightEngine getLightEngine() { return Minecraft.getInstance().level.getLightEngine(); }
        @Override public int getBlockTint(BlockPos p, ColorResolver c) { return c.getColor(biome.value(), p.getX(), p.getZ()); }

        @Override
        public int getBrightness(LightLayer layer, BlockPos p) {
            int i = index(p.getX(), p.getY(), p.getZ());
            if (i < 0) return layer == LightLayer.SKY ? 15 : 0;
            return layer == LightLayer.SKY ? (light[i] >> 4) & 15 : light[i] & 15;
        }

        @Override
        public int getRawBrightness(BlockPos p, int darken) {
            return Math.max(getBrightness(LightLayer.SKY, p) - darken, getBrightness(LightLayer.BLOCK, p));
        }

        int packedLight(double x, double y, double z) {
            BlockPos p = BlockPos.containing(x, y + 0.5, z);
            return LightTexture.pack(getBrightness(LightLayer.BLOCK, p), getBrightness(LightLayer.SKY, p));
        }

        void build(Minecraft mc) {
            free();
            built = true;
            var brd = mc.getBlockRenderer();
            RandomSource rand = RandomSource.create();
            Map<RenderType, ByteBufferBuilder> bytes = new IdentityHashMap<>();
            Map<RenderType, BufferBuilder> builders = new IdentityHashMap<>();
            PoseStack ps = new PoseStack();
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            try {
                for (int y = -down; y <= up; y++) for (int z = -r; z <= r; z++) for (int x = -r; x <= r; x++) {
                    p.set(x, y, z);
                    BlockState st = states[index(x, y, z)];
                    if (st.isAir()) continue;
                    FluidState fl = st.getFluidState();
                    if (!fl.isEmpty()) {
                        RenderType rt = ItemBlockRenderTypes.getRenderLayer(fl);
                        // the fluid tesselator writes section-local coordinates (pos & 15): shift them back
                        brd.renderLiquid(p, this, new Offset(builder(rt, bytes, builders), x - (x & 15), y - (y & 15), z - (z & 15)), st, fl);
                    }
                    if (st.getRenderShape() != RenderShape.MODEL) continue;
                    var model = brd.getBlockModel(st);
                    rand.setSeed(st.getSeed(p));
                    for (RenderType rt : model.getRenderTypes(st, rand, ModelData.EMPTY)) {
                        ps.pushPose();
                        ps.translate(x, y, z);
                        brd.renderBatched(st, p, this, ps, builder(rt, bytes, builders), true, rand, ModelData.EMPTY, rt);
                        ps.popPose();
                    }
                }
                for (var en : builders.entrySet()) {
                    MeshData md = en.getValue().build();
                    if (md == null) continue;
                    VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
                    vb.bind();
                    vb.upload(md);
                    VertexBuffer.unbind();
                    meshes.put(en.getKey(), vb);
                }
            } finally {
                for (ByteBufferBuilder b : bytes.values()) b.close();
            }
        }

        private static BufferBuilder builder(RenderType rt, Map<RenderType, ByteBufferBuilder> bytes, Map<RenderType, BufferBuilder> builders) {
            return builders.computeIfAbsent(rt, k -> {
                ByteBufferBuilder b = new ByteBufferBuilder(k.bufferSize());
                bytes.put(k, b);
                return new BufferBuilder(b, VertexFormat.Mode.QUADS, k.format());
            });
        }

        void free() {
            for (VertexBuffer vb : meshes.values()) vb.close();
            meshes.clear();
        }
    }

    /** Shifts every vertex (the fluid tesselator's section-local positions back into the view's space). */
    private record Offset(VertexConsumer d, float ox, float oy, float oz) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { d.addVertex(x + ox, y + oy, z + oz); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { d.setColor(r, g, b, a); return this; }
        @Override public VertexConsumer setUv(float u, float v) { d.setUv(u, v); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { d.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { d.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { d.setNormal(x, y, z); return this; }
    }

    /** One far-side entity drawn here: a client-only copy, moved smoothly between updates. */
    private static final class Body {
        final Entity e;
        GatePayloads.Ghost prev, cur;
        long at;
        Body(Entity e, GatePayloads.Ghost g) { this.e = e; prev = cur = g; at = System.currentTimeMillis(); }
    }

    private record Scene(List<GatePayloads.Ghost> ghosts, long at) {}

    private static final Map<String, View> VIEWS = new HashMap<>();
    private static final Map<String, Scene> SCENES = new HashMap<>();
    private static final Map<String, Body> BODIES = new HashMap<>();

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut e) {
        for (View v : VIEWS.values()) v.free();
        VIEWS.clear(); SCENES.clear(); BODIES.clear();
    }

    static void blocks(GatePayloads.GateBlocks m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        ResourceLocation id = ResourceLocation.tryParse(m.biome());
        var reg = mc.level.registryAccess().registryOrThrow(Registries.BIOME);
        Holder<Biome> biome = id == null ? null : reg.getHolder(ResourceKey.create(Registries.BIOME, id)).orElse(null);
        if (biome == null) biome = mc.level.getBiome(mc.player.blockPosition());
        String key = m.gate() + (m.aroundFrom() ? ":from" : ":to");
        View old = VIEWS.put(key, new View(m, biome));
        if (old != null) old.free();
    }

    static void scene(GatePayloads.GateScene m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        String key = m.gate() + (m.aroundFrom() ? ":from" : ":to");
        SCENES.put(key, new Scene(m.ghosts(), System.currentTimeMillis()));
        Set<String> alive = new HashSet<>();
        for (GatePayloads.Ghost g : m.ghosts()) {
            String bk = key + "#" + g.id();
            alive.add(bk);
            Body b = BODIES.get(bk);
            if (b == null || b.e.level() != mc.level) {
                Entity e = create(mc, g);
                if (e == null) continue;
                b = new Body(e, g);
                BODIES.put(bk, b);
            } else {
                b.prev = lerp(b, System.currentTimeMillis());
                b.cur = g;
                b.at = System.currentTimeMillis();
            }
            apply(b.e, g);
        }
        BODIES.keySet().removeIf(k -> k.startsWith(key + "#") && !alive.contains(k));
    }

    @Nullable
    private static Entity create(Minecraft mc, GatePayloads.Ghost g) {
        try {
            if ((g.flags() & GatePayloads.Ghost.PLAYER) != 0) return new RemotePlayer(mc.level, new GameProfile(g.uuid(), g.name()));
            var type = BuiltInRegistries.ENTITY_TYPE.byId(g.type());
            Entity e = type.create(mc.level);
            if (e != null) e.setUUID(g.uuid());
            return e;
        } catch (Throwable t) {
            return null; // an entity that can't exist client-side alone is simply not shown
        }
    }

    private static void apply(Entity e, GatePayloads.Ghost g) {
        try {
            if (g.data() != null) e.getEntityData().assignValues(g.data());
            if (e instanceof ItemEntity it) { if (!g.gear().isEmpty()) it.setItem(g.gear().get(0)); }
            else if (e instanceof LivingEntity le) {
                int i = 0;
                for (EquipmentSlot s : EquipmentSlot.values()) {
                    if (s.getType() == EquipmentSlot.Type.ANIMAL_ARMOR) continue;
                    if (i < g.gear().size()) le.setItemSlot(s, g.gear().get(i));
                    i++;
                }
                for (int k = 0; k < 3; k++) le.walkAnimation.update(g.walk(), 0.4F);
            }
            e.setPose((g.flags() & GatePayloads.Ghost.CROUCH) != 0 ? Pose.CROUCHING : Pose.STANDING);
            e.tickCount += 3;
        } catch (Throwable ignored) {}
    }

    /** Where a body is drawn at time now: between its last two updates. */
    private static GatePayloads.Ghost lerp(Body b, long now) {
        float k = Mth.clamp((now - b.at) / (float) STEP_MS, 0F, 1F);
        GatePayloads.Ghost a = b.prev, c = b.cur;
        if (k >= 1F) return c;
        return new GatePayloads.Ghost(c.id(), c.uuid(), c.type(), c.name(),
                Mth.lerp(k, a.dx(), c.dx()), Mth.lerp(k, a.dy(), c.dy()), Mth.lerp(k, a.dz(), c.dz()),
                Mth.rotLerp(k, a.body(), c.body()), Mth.rotLerp(k, a.head(), c.head()), Mth.lerp(k, a.pitch(), c.pitch()),
                c.walk(), c.flags(), c.gear(), null);
    }

    /** Blocks of the far side around the given end ("<uuid>:from" / ":to") have arrived. */
    static boolean has(String end) { return VIEWS.containsKey(end); }

    /**
     * Draws the far side around "end" as seen through the portal at "here" into target: the far end's centre is placed
     * on this end's centre, turned so its facing matches this end's (theta), viewed by the real camera with the near
     * plane cut at the portal (proj is oblique).
     */
    static void render(Minecraft mc, String end, BlockPos here, float hnx, float hnz, float tnx, float tnz,
                       Vec3 cam, Matrix4f view, Matrix4f proj, float pt, RenderTarget target) {
        View v = VIEWS.get(end);
        if (v == null) return;
        if (!v.built) v.build(mc);
        float theta = (float) (Math.atan2(hnz, hnx) - Math.atan2(tnz, tnx));
        float cos = Mth.cos(theta), sin = Mth.sin(theta);
        Matrix4f place = new Matrix4f(view)
                .translate((float) (here.getX() + 0.5 - cam.x), (float) (here.getY() - cam.y), (float) (here.getZ() + 0.5 - cam.z))
                .rotateY(-theta)
                .translate(-0.5F, 0, -0.5F);

        int sky = v.sky;
        float sr = (sky >> 16 & 255) / 255F, sg = (sky >> 8 & 255) / 255F, sb = (sky & 255) / 255F;
        float[] oldFog = RenderSystem.getShaderFogColor().clone();
        float oldStart = RenderSystem.getShaderFogStart(), oldEnd = RenderSystem.getShaderFogEnd();
        FogShape oldShape = RenderSystem.getShaderFogShape();
        Matrix4f oldProj = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting oldSort = RenderSystem.getVertexSorting();
        Matrix4fStack mv = RenderSystem.getModelViewStack();
        var dispatcher = mc.getEntityRenderDispatcher();
        boolean shadows = mc.options.entityShadows().get();
        target.setClearColor(sr, sg, sb, 1F);
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        mv.pushMatrix();
        try {
            RenderSystem.setProjectionMatrix(proj, VertexSorting.DISTANCE_TO_ORIGIN);
            // the view ends in that place's own sky: blocks fade out before the edge of what was sent
            RenderSystem.setShaderFogColor(sr, sg, sb, 1F);
            RenderSystem.setShaderFogStart(v.r - 5F);
            RenderSystem.setShaderFogEnd(v.r + 0.5F);
            RenderSystem.setShaderFogShape(FogShape.SPHERE);
            for (RenderType rt : RenderType.chunkBufferLayers()) {
                VertexBuffer vb = v.meshes.get(rt);
                if (vb == null) continue;
                rt.setupRenderState();
                ShaderInstance sh = RenderSystem.getShader();
                if (sh != null) {
                    if (sh.CHUNK_OFFSET != null) sh.CHUNK_OFFSET.set(0F, 0F, 0F);
                    vb.bind();
                    vb.drawWithShader(place, proj, sh);
                    VertexBuffer.unbind();
                }
                rt.clearRenderState();
            }

            Scene s = SCENES.get(end);
            if (s != null && System.currentTimeMillis() - s.at() < SCENE_STALE_MS) {
                mv.identity().mul(view);
                RenderSystem.applyModelViewMatrix();
                Lighting.setupLevel();
                dispatcher.setRenderShadow(false); // a shadow would land on this side's blocks
                var buf = mc.renderBuffers().bufferSource();
                PoseStack ps = new PoseStack();
                long now = System.currentTimeMillis();
                float turn = theta * Mth.RAD_TO_DEG;
                for (GatePayloads.Ghost g0 : s.ghosts()) {
                    if (mc.player != null && g0.uuid().equals(mc.player.getUUID())) continue;
                    Body b = BODIES.get(end + "#" + g0.id());
                    if (b == null) continue;
                    GatePayloads.Ghost g = lerp(b, now);
                    double lx = g.dx() - 0.5, lz = g.dz() - 0.5;
                    double x = here.getX() + 0.5 + lx * cos - lz * sin, y = here.getY() + g.dy(), z = here.getZ() + 0.5 + lx * sin + lz * cos;
                    float body = g.body() + turn, head = g.head() + turn;
                    Entity e = b.e;
                    e.setPos(x, y, z); e.xo = x; e.yo = y; e.zo = z;
                    e.xOld = x; e.yOld = y; e.zOld = z;
                    e.setYRot(body); e.yRotO = body;
                    e.setXRot(g.pitch()); e.xRotO = g.pitch();
                    e.setYHeadRot(head);
                    if (e instanceof LivingEntity le) { le.yBodyRot = body; le.yBodyRotO = body; le.yHeadRotO = head; }
                    try {
                        dispatcher.render(e, x - cam.x, y - cam.y, z - cam.z, body, pt, ps, buf, v.packedLight(g.dx(), g.dy(), g.dz()));
                    } catch (Throwable ignored) {} // one odd entity never takes the window down
                }
                buf.endBatch();
            }
        } finally {
            dispatcher.setRenderShadow(shadows);
            mv.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(oldProj, oldSort);
            RenderSystem.setShaderFogColor(oldFog[0], oldFog[1], oldFog[2], oldFog[3]);
            RenderSystem.setShaderFogStart(oldStart);
            RenderSystem.setShaderFogEnd(oldEnd);
            RenderSystem.setShaderFogShape(oldShape);
            mc.getMainRenderTarget().bindWrite(true);
        }
    }

    // ---- seamless crossing: until the new world's chunks are drawn, the far side already known from the window stands in ----
    private static String bridgeEnd, bridgeDim;
    private static BlockPos bridgeAt;
    private static long bridgeMs;

    /** Called right before the server moves this player through a gate: remember which far end we are about to land at. */
    static void startBridge() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        String dim = mc.level.dimension().location().toString();
        double best = 10 * 10;
        bridgeEnd = null;
        for (GatePayloads.GateSync g : GateClientState.gates()) {
            if (dim.equals(g.dimFrom()) && mc.player.distanceToSqr(Vec3.atBottomCenterOf(g.from())) < best) {
                best = mc.player.distanceToSqr(Vec3.atBottomCenterOf(g.from()));
                bridgeEnd = g.id() + ":to"; bridgeAt = g.to(); bridgeDim = g.dimTo();
            }
            if (dim.equals(g.dimTo()) && mc.player.distanceToSqr(Vec3.atBottomCenterOf(g.to())) < best) {
                best = mc.player.distanceToSqr(Vec3.atBottomCenterOf(g.to()));
                bridgeEnd = g.id() + ":from"; bridgeAt = g.from(); bridgeDim = g.dimFrom();
            }
        }
        bridgeMs = System.currentTimeMillis();
    }

    @SubscribeEvent
    public static void bridge(net.neoforged.neoforge.client.event.RenderLevelStageEvent e) {
        if (e.getStage() != net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_SKY || bridgeEnd == null) return;
        Minecraft mc = Minecraft.getInstance();
        // done once the real terrain is up (or after a few seconds whatever happens)
        if (mc.level == null || System.currentTimeMillis() - bridgeMs > 5000) { bridgeEnd = null; return; }
        if (!mc.level.dimension().location().toString().equals(bridgeDim)) return; // still the old world this frame
        if (mc.levelRenderer.countRenderedSections() > 24) { bridgeEnd = null; return; }
        View v = VIEWS.get(bridgeEnd);
        if (v == null) return;
        if (!v.built) v.build(mc);
        Vec3 cam = e.getCamera().getPosition();
        Matrix4f place = new Matrix4f(e.getModelViewMatrix())
                .translate((float) (bridgeAt.getX() - cam.x), (float) (bridgeAt.getY() - cam.y), (float) (bridgeAt.getZ() - cam.z));
        Matrix4f proj = e.getProjectionMatrix();
        for (RenderType rt : RenderType.chunkBufferLayers()) {
            VertexBuffer vb = v.meshes.get(rt);
            if (vb == null) continue;
            rt.setupRenderState();
            ShaderInstance sh = RenderSystem.getShader();
            if (sh != null) {
                if (sh.CHUNK_OFFSET != null) sh.CHUNK_OFFSET.set(0F, 0F, 0F);
                vb.bind();
                vb.drawWithShader(place, proj, sh);
                VertexBuffer.unbind();
            }
            rt.clearRenderState();
        }
    }

    private GateRemote() {}
}
