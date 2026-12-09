package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.compat.create.space.FoldControllerBlockEntity;
import com.infinitystones.tensura.compat.create.space.StoneSocketBlockEntity;
import com.infinitystones.tensura.compat.create.space.VoidCondenserBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Renderers of the Space line, Create style: static housing in the block model, moving parts drawn here and driven by
 * the network speed (shaft, rotor, cog, iris), plus the dust level and the socket's claws. Glowing parts use a strong
 * torch level of block light (never full bright), so they glow at night without looking out of place by day.
 */
public final class SpaceRenderers {
    private static final float DEG = (float) (Math.PI / 180);

    /** Block light raised to a strong torch, sky light kept: glows, but within the world's range. */
    static int glow(int light) {
        return LightTexture.pack(Math.max(LightTexture.block(light), 12), LightTexture.sky(light));
    }

    /** Angle of a part turning on Y at {@code rpm} (Create's formula), in radians. */
    static float angle(KineticBlockEntity be, float rpm, float pt) {
        if (be.getLevel() == null || rpm == 0) return 0;
        float t = be.getLevel().getGameTime() + pt;
        return (t * rpm * 3F / 10F % 360F) * DEG;
    }

    /** The input shaft coming up from below, turning at the network speed (drawn with Create's own shaft model). */
    static void shaftBelow(KineticBlockEntity be, PoseStack ms, MultiBufferSource buf, int light) {
        SuperByteBuffer shaft = CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, be.getBlockState(), Direction.DOWN);
        KineticBlockEntityRenderer.kineticRotationTransform(shaft, be, Direction.Axis.Y, KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), Direction.Axis.Y), light)
                .renderInto(ms, buf.getBuffer(RenderType.solid()));
    }

    public static final class Condenser extends SafeBlockEntityRenderer<VoidCondenserBlockEntity> {
        /** Shown dial value per condenser, eased toward the real fill like Create's gauges. */
        private static final Map<VoidCondenserBlockEntity, float[]> DIAL = new WeakHashMap<>();

        public Condenser(BlockEntityRendererProvider.Context c) {}
        @Override
        protected void renderSafe(VoidCondenserBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            shaftBelow(be, ms, buf, light);
            // the rotor follows the shaft; fed by a seated stone it turns on its own, slowly
            float rpm = be.getSpeed() != 0 ? be.getSpeed() : be.socketPowered() ? 24 : 0;
            CachedBuffers.partial(SpacePartials.ROTOR, be.getBlockState())
                    .center().rotateY(angle(be, rpm, pt)).uncenter()
                    .light(light).renderInto(ms, buf.getBuffer(RenderType.solid()));
            float fill = be.fill();
            float[] d = DIAL.computeIfAbsent(be, k -> new float[]{fill});
            d[0] += (fill - d[0]) * 0.08F;
            float px = 8 / 16F, py = 1.5F / 16F, pz = -0.6F / 16F;
            CachedBuffers.partial(SpacePartials.NEEDLE, be.getBlockState())
                    .translate(px, py, pz).rotateZ((70 - d[0] * 140) * DEG).translate(-px, -py, -pz)
                    .light(glow(light)).renderInto(ms, buf.getBuffer(RenderType.solid()));
            float level = d[0];
            if (level > 0.01F) {
                float y0 = 6.5F / 16F;
                CachedBuffers.partial(SpacePartials.DUST, be.getBlockState())
                        .translate(0, y0, 0).scale(1, Math.max(0.04F, level), 1).translate(0, -y0, 0)
                        .light(glow(light)).renderInto(ms, buf.getBuffer(RenderType.translucent()));
                vortex(be, pt, ms, buf, level, rpm);
            }
        }

        /**
         * The stored dust as a vortex round the rotor: grains on helices, inner ones orbiting faster (like a whirlpool),
         * drifting up through the cloud and sinking back, twinkling; a fed, turning machine stirs it much harder.
         */
        private static void vortex(VoidCondenserBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, float level, float rpm) {
            if (be.getLevel() == null) return;
            float t = be.getLevel().getGameTime() + pt;
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            net.minecraft.world.phys.Vec3 camLocal = cam.getPosition().subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(be.getBlockPos()));
            org.joml.Matrix4f m = ms.last().pose();
            var vc = buf.getBuffer(RenderType.lightning());
            float stir = 0.35F + Math.min(1F, Math.abs(rpm) / 64F) * 1.4F;
            double bottom = 6.7 / 16, top = bottom + (12.5 / 16 - bottom) * level;
            int n = 10 + (int) (34 * level);
            for (int i = 0; i < n; i++) {
                double h0 = (i * 0.618034) % 1.0;                                   // golden spread of heights and radii
                double r = 0.1 + 0.24 * ((i * 0.381966) % 1.0);
                double ang = i * 2.39996 + t * 0.06 * stir * (0.18 / r);           // inner grains whirl faster
                double rise = (h0 + t * 0.004 * stir + 0.05 * Math.sin(t * 0.07 + i)) % 1.0;
                double y = bottom + (top - bottom) * rise;
                net.minecraft.world.phys.Vec3 p = new net.minecraft.world.phys.Vec3(0.5 + Math.cos(ang) * r, y, 0.5 + Math.sin(ang) * r);
                double back = 0.06 * stir * (0.18 / r) * 3;                          // short trail along the orbit
                net.minecraft.world.phys.Vec3 q = new net.minecraft.world.phys.Vec3(0.5 + Math.cos(ang - back) * r, y - 0.004 * stir, 0.5 + Math.sin(ang - back) * r);
                float tw = 0.55F + 0.45F * net.minecraft.util.Mth.sin(t * 0.5F + i * 2.7F);
                float edge = (float) Math.min(1, Math.min(rise, 1 - rise) * 6);       // fade in at the bottom, out at the surface
                SocketLinkFx.ribbon(vc, m, camLocal, q, p, 0.012F, 0x2F8CFF, 0.6F * tw * edge);
                SocketLinkFx.flare(vc, m, p, cam.getLeftVector(), cam.getUpVector(), 0.028F + 0.018F * tw, 0x4FA0FF, 0.95F * tw * edge);
            }
        }
    }

    public static final class Controller extends SafeBlockEntityRenderer<FoldControllerBlockEntity> {
        public Controller(BlockEntityRendererProvider.Context c) {}
        @Override
        protected void renderSafe(FoldControllerBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            shaftBelow(be, ms, buf, light);
            // Create's own cogwheel turning inside the windows
            SuperByteBuffer cog = CachedBuffers.partial(AllPartialModels.SHAFTLESS_COGWHEEL, be.getBlockState());
            KineticBlockEntityRenderer.kineticRotationTransform(cog, be, Direction.Axis.Y, KineticBlockEntityRenderer.getAngleForBe(be, be.getBlockPos(), Direction.Axis.Y), light)
                    .renderInto(ms, buf.getBuffer(RenderType.solid()));
            // the iris on top: half speed, lit while the ring is fed
            boolean on = be.active();
            float rpm = be.getSpeed() != 0 ? be.getSpeed() * 0.5F : on ? 12 : 0;
            CachedBuffers.partial(SpacePartials.IRIS, be.getBlockState())
                    .center().rotateY(-angle(be, rpm, pt)).uncenter()
                    .light(on ? glow(light) : light).renderInto(ms, buf.getBuffer(RenderType.translucent()));
            FilteringRenderer.renderOnBlockEntity(be, pt, ms, buf, light, overlay);
            if (be.formed()) ring(be, pt, ms, buf, on || gateOpen(be), gateOpen(be));
        }

        /** A portal is open in this ring (either ring of the pair may be the one powering it): the emitters must be firing. */
        private static boolean gateOpen(FoldControllerBlockEntity be) {
            if (be.getLevel() == null) return false;
            net.minecraft.core.BlockPos gp = be.getBlockPos().above();
            String dim = be.getLevel().dimension().location().toString();
            for (var g : com.infinitystones.tensura.client.wheel.GateClientState.gates())
                if (g.from().equals(gp) && dim.equals(g.dimFrom()) || g.to().equals(gp) && dim.equals(g.dimTo())) return true;
            return false;
        }

        /** Power of each ring's emitters, 0..1, eased so the beams swell in and die out. */
        private static final Map<FoldControllerBlockEntity, float[]> POWER = new WeakHashMap<>();

        /** The four corner emitters aim at the ring's centre and spin while fed; their beams feed a light in the middle. */
        private static void ring(FoldControllerBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, boolean on, boolean portal) {
            if (be.getLevel() == null) return;
            float[] pw = POWER.computeIfAbsent(be, k -> new float[]{on ? 1 : 0});
            pw[0] += ((on ? 1 : 0) - pw[0]) * 0.04F;
            float t = be.getLevel().getGameTime() + pt, power = pw[0];
            Direction right = be.getBlockState().getValue(com.simibubi.create.content.kinetics.base.HorizontalKineticBlock.HORIZONTAL_FACING).getClockWise();
            boolean alongX = right.getAxis() == Direction.Axis.X;
            int S = be.span();
            net.minecraft.world.phys.Vec3 centre = new net.minecraft.world.phys.Vec3(0.5, S + 0.5, 0.5);
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            net.minecraft.world.phys.Vec3 camLocal = cam.getPosition().subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(be.getBlockPos()));
            float spin = power > 0.01F ? t * 6F * power * DEG : 0;
            java.util.List<net.minecraft.world.phys.Vec3> tips = new java.util.ArrayList<>();
            for (int u = -S; u <= S; u += 2 * S) for (int v = 0; v <= 2 * S; v += 2 * S) {
                net.minecraft.core.BlockPos cp = be.getBlockPos().relative(right, u).above(v);
                if (!(be.getLevel().getBlockState(cp).getBlock() instanceof com.infinitystones.tensura.compat.create.space.FoldCasingBlock)) continue;
                int ox = right.getStepX() * u, oz = right.getStepZ() * u;
                double dx = -ox, dz = -oz, dy = S - v, len = Math.sqrt(dx * dx + dy * dy + dz * dz);
                float tilt = alongX ? (float) Math.atan2(-dx, dy) : (float) Math.atan2(dz, dy);
                int l = glow(net.minecraft.client.renderer.LevelRenderer.getLightColor(be.getLevel(), cp));
                // mounted on the corner's diagonal brace (the octagon), 0.85 block in from the corner block on both axes
                double bx = -Math.signum(ox) * 0.85, by = Math.signum(dy) * 0.85, bz = -Math.signum(oz) * 0.85;
                ms.pushPose();
                ms.translate(ox + bx, v + by, oz + bz);
                SuperByteBuffer em = CachedBuffers.partial(SpacePartials.EMITTER, be.getBlockState()).center();
                (alongX ? em.rotateZ(tilt) : em.rotateX(tilt)).rotateY(spin).uncenter().light(l).renderInto(ms, buf.getBuffer(RenderType.solid()));
                ms.popPose();
                tips.add(new net.minecraft.world.phys.Vec3(ox + bx + 0.5 + dx / len * 0.6, v + by + 0.5 + dy / len * 0.6, oz + bz + 0.5 + dz / len * 0.6));
            }
            int rgb = 0x2F8CFF;
            float flow = Math.max(power, be.dust.amount() > 0 ? 0.18F : 0F);
            // drawn in the world pass (this BER buffer drops additive types): dust before the pipe glass, beams over the portal
            org.joml.Matrix4f m = ms.last().pose();
            var vc = buf.getBuffer(RenderType.lightning());   // vanilla additive type: safe in a BER with any renderer mod
            if (flow > 0.01F) dustFlow(vc, m, camLocal, cam.getLeftVector(), cam.getUpVector(), right, t, flow, rgb, S);
            if (power < 0.02F || tips.isEmpty()) return;
            // with a portal open its window sits in the ring plane and hides what is behind it: bring the beam ends and
            // sparks a little toward the viewer, or they are cut in half by the window (white half-domes)
            net.minecraft.world.phys.Vec3 n = net.minecraft.world.phys.Vec3.atLowerCornerOf(right.getClockWise().getNormal());
            if (camLocal.subtract(centre).dot(n) < 0) n = n.scale(-1);
            net.minecraft.world.phys.Vec3 lift = portal ? n.scale(0.4) : net.minecraft.world.phys.Vec3.ZERO;
            centre = centre.add(lift);
            for (int i = 0; i < tips.size(); i++) {
                net.minecraft.world.phys.Vec3 a = tips.get(i);
                // with a portal open the beams feed its rim (the open iris covers the middle); idle they meet in a spark
                // the beams always meet in the middle (drawn over the iris, so they read as feeding it); the rim sparks where they cross it
                // open portal: the beams stop at the rim and pour into the slit, nothing crosses the window
                net.minecraft.world.phys.Vec3 rim = centre.add(a.add(lift).subtract(centre).normalize().scale(1.3 * (2 * S - 1) / 3.0));
                net.minecraft.world.phys.Vec3 end = portal ? rim : centre;
                float flick = 0.85F + 0.15F * net.minecraft.util.Mth.sin(t * 0.7F + i * 1.7F);
                SocketLinkFx.ribbon(vc, m, camLocal, a, end, 0.16F * power, rgb, 0.45F * power * flick);
                SocketLinkFx.ribbon(vc, m, camLocal, a, end, 0.045F * power, 0xF2F8FF, 1F * power);
                float k = (t * 0.06F + i * 0.25F) % 1F;                               // pulses running into the iris
                SocketLinkFx.flare(vc, m, a.lerp(end, k), cam.getLeftVector(), cam.getUpVector(), 0.18F * power, rgb, 1F * power);
                if (portal) SocketLinkFx.flare(vc, m, rim, cam.getLeftVector(), cam.getUpVector(), (0.28F + 0.08F * net.minecraft.util.Mth.sin(t * 0.9F + i)) * power, rgb, 0.9F * power);
                SocketLinkFx.flare(vc, m, a, cam.getLeftVector(), cam.getUpVector(), 0.2F * power * flick, rgb, 0.8F * power);
            }
            if (!portal) SocketLinkFx.flare(vc, m, centre, cam.getLeftVector(), cam.getUpVector(), (0.35F + 0.08F * net.minecraft.util.Mth.sin(t * 0.3F)) * power, rgb, 0.85F * power);
        }

        /**
         * Dust running in the ring's glass pipes (both faces): from the controller round each side up to the top, every
         * grain spiralling inside the glass, the stream surging and twinkling, now and then a bright packet racing ahead.
         * {@code flow} 0..1 sets speed and brightness (a fed ring runs fast, a stocked idle one just drifts).
         */
        private static void dustFlow(com.mojang.blaze3d.vertex.VertexConsumer vc, org.joml.Matrix4f m, net.minecraft.world.phys.Vec3 cam,
                                     org.joml.Vector3f left, org.joml.Vector3f up, Direction right, float t, float flow, int rgb, int S) {
            Direction normal = right.getCounterClockWise();
            final int N = 11 * S;
            float speed = (0.012F + 0.05F * flow) * 2F / S;                  // same grain speed on any ring size                                   // path fractions per tick
            for (int sgn = -1; sgn <= 1; sgn += 2) for (int face = -1; face <= 1; face += 2) {
                double n0 = face * 6.5 / 16;
                for (int i = 0; i < N; i++) {
                    float surge = 0.035F * net.minecraft.util.Mth.sin(t * 0.11F + i * 0.9F + sgn);
                    float k = ((i / (float) N) + t * speed + surge + 10F) % 1F;
                    float a = 0.55F + 0.45F * net.minecraft.util.Mth.sin(t * 0.45F + i * 3.1F + face);
                    double ang = t * 0.28F + i * 2.39996F, r = 0.045;              // golden-angle spiral round the pipe axis
                    net.minecraft.world.phys.Vec3 p = ringPath(right, normal, sgn, k, n0, Math.cos(ang) * r, Math.sin(ang) * r, S);
                    net.minecraft.world.phys.Vec3 q = ringPath(right, normal, sgn, Math.max(0, k - 0.012F), n0, Math.cos(ang - 0.3) * r, Math.sin(ang - 0.3) * r, S);
                    SocketLinkFx.ribbon(vc, m, cam, q, p, 0.02F, rgb, 0.8F * a * flow);
                    SocketLinkFx.flare(vc, m, p, left, up, 0.05F + 0.025F * a, rgb, a * flow);
                }
                float pk = (t * speed * 2.6F + sgn * 0.37F + face * 0.19F + 10F) % 1F; // the bright packet
                SocketLinkFx.flare(vc, m, ringPath(right, normal, sgn, pk, n0, 0, 0, S), left, up, 0.13F, rgb, flow * net.minecraft.util.Mth.sin(pk * net.minecraft.util.Mth.PI));
            }
        }

        /** Point at fraction k of one half of the ring's pipe loop (controller -> side corner -> up -> top middle), pipe on face n0, plus a small offset (a across, b along the normal). */
        private static net.minecraft.world.phys.Vec3 ringPath(Direction right, Direction normal, int sgn, float k, double n0, double a, double b, int S) {
            double d = k * 4 * S, s, h, ds, dh;                                     // S out + 2S up + S back in
            if (d < S) { s = sgn * d; h = 0; ds = 0; dh = 1; }
            else if (d < 3 * S) { s = sgn * S; h = d - S; ds = 1; dh = 0; }
            else { s = sgn * (4 * S - d); h = 2 * S; ds = 0; dh = 1; }
            s += ds * a; h += dh * a;
            double n = n0 + b;
            return new net.minecraft.world.phys.Vec3(0.5 + right.getStepX() * s + normal.getStepX() * n, 0.5 + h,
                    0.5 + right.getStepZ() * s + normal.getStepZ() * n);
        }

        @Override public boolean shouldRenderOffScreen(FoldControllerBlockEntity be) { return true; }
    }

    /**
     * Fold Port: a leaving batch arcs out in front of the ring, shrinking and spinning, and is swallowed by the iris;
     * an arriving one is born from the paired iris and arcs down into its port. A spark rides with each.
     */
    public static final class Port extends SafeBlockEntityRenderer<com.infinitystones.tensura.compat.create.space.FoldPortBlockEntity> {
        public Port(BlockEntityRendererProvider.Context c) {}
        @Override public boolean shouldRenderOffScreen(com.infinitystones.tensura.compat.create.space.FoldPortBlockEntity be) { return true; }

        @Override
        protected void renderSafe(com.infinitystones.tensura.compat.create.space.FoldPortBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            if (be.getLevel() == null || be.ring == null || be.ringFacing == null) return;
            float now = be.getLevel().getGameTime() + pt, leg = com.infinitystones.tensura.compat.create.space.FoldPortBlockEntity.LEG;
            float out = (now - be.sentAt) / leg, in = (now - (be.arriveAt - leg)) / leg;
            if (!be.sent.isEmpty() && out >= 0 && out < 1) fly(be, be.sent, out, pt, ms, buf, true);
            if (!be.coming.isEmpty() && in >= 0 && in < 1) fly(be, be.coming, in, pt, ms, buf, false);
        }

        private static void fly(com.infinitystones.tensura.compat.create.space.FoldPortBlockEntity be, net.minecraft.world.item.ItemStack st, float k, float pt,
                                PoseStack ms, MultiBufferSource buf, boolean leaving) {
            net.minecraft.world.phys.Vec3 port = new net.minecraft.world.phys.Vec3(0.5, 0.5, 0.5);
            net.minecraft.world.phys.Vec3 iris = net.minecraft.world.phys.Vec3.atLowerCornerOf(be.ring.subtract(be.getBlockPos())).add(0.5, 2.5, 0.5);
            net.minecraft.world.phys.Vec3 n = net.minecraft.world.phys.Vec3.atLowerCornerOf(be.ringFacing.getNormal());
            net.minecraft.world.phys.Vec3 bow = port.lerp(iris, 0.5).add(n.scale(1.2)).add(0, 0.6, 0);
            float e = leaving ? k * k * (3 - 2 * k) : 1 - (1 - k) * (1 - k) * (1 + 2 * k) + 0F;   // ease along the arc
            float u = leaving ? e : 1 - e;                                                       // 0 at the port, 1 at the iris
            net.minecraft.world.phys.Vec3 a = port.lerp(bow, u), b = bow.lerp(iris, u), p = a.lerp(b, u);
            float size = 0.6F * (1 - 0.8F * u * u);                                            // swallowed by the iris
            float t = be.getLevel().getGameTime() + pt;
            ms.pushPose();
            ms.translate(p.x, p.y, p.z);
            ms.mulPose(Axis.YP.rotationDegrees(t * 14F));
            ms.scale(size, size, size);
            Minecraft.getInstance().getItemRenderer().renderStatic(st, ItemDisplayContext.GROUND, glow(LightTexture.FULL_BRIGHT), net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                    ms, buf, be.getLevel(), 0);
            ms.popPose();
            var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
            var vc = buf.getBuffer(RenderType.lightning());
            org.joml.Matrix4f m = ms.last().pose();
            float spark = 0.12F + 0.22F * u;                                                     // brighter as it reaches the iris
            SocketLinkFx.flare(vc, m, p, cam.getLeftVector(), cam.getUpVector(), spark, 0x2F8CFF, 0.85F);
            float k2 = Math.max(0, u - 0.08F);
            net.minecraft.world.phys.Vec3 q = port.lerp(bow, k2).lerp(bow.lerp(iris, k2), k2);
            net.minecraft.world.phys.Vec3 camLocal = cam.getPosition().subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(be.getBlockPos()));
            SocketLinkFx.ribbon(vc, m, camLocal, q, p, 0.05F, 0x2F8CFF, 0.6F);                   // short trail
        }
    }

    public static final class Socket extends SafeBlockEntityRenderer<StoneSocketBlockEntity> {
        /** Claw closure per socket, 0 open .. 1 closed, eased each frame. */
        private static final Map<StoneSocketBlockEntity, float[]> CLOSE = new WeakHashMap<>();

        public Socket(BlockEntityRendererProvider.Context c) {}
        @Override
        protected void renderSafe(StoneSocketBlockEntity be, float pt, PoseStack ms, MultiBufferSource buf, int light, int overlay) {
            if (be.getLevel() == null) return;
            float t = be.getLevel().getGameTime() + pt;
            boolean seated = !be.stone().isEmpty();
            float[] c = CLOSE.computeIfAbsent(be, k -> new float[]{seated ? 1 : 0});
            c[0] += ((seated ? 1 : 0) - c[0]) * 0.12F;
            float k = c[0] * c[0] * (3 - 2 * c[0]);
            // four claws hinged at the cradle rim: open leaning out, closed gripping the stone
            float tilt = (-38 + 30 * k) * DEG;
            for (int i = 0; i < 4; i++) {
                CachedBuffers.partial(SpacePartials.CLAW, be.getBlockState())
                        .center().rotateY(i * 90 * DEG).uncenter()
                        .translate(8 / 16F, 9 / 16F, 3.5F / 16F).rotateX(tilt).translate(-8 / 16F, -9 / 16F, -3.5F / 16F)
                        .light(light).renderInto(ms, buf.getBuffer(RenderType.solid()));
            }
            if (!seated) return;
            // orbit ring and the stone itself, both glowing
            CachedBuffers.partial(SpacePartials.RING, be.getBlockState())
                    .translate(0.5, 12.25 / 16F, 0.5).rotateY(t * 2.5F * DEG).rotateX(18 * DEG).scale(0.4F + 0.6F * k).translate(-0.5, -12.25 / 16F, -0.5)
                    .light(glow(light)).renderInto(ms, buf.getBuffer(RenderType.translucent()));
            ms.pushPose();
            ms.translate(0.5, 0.95 + Math.sin(t / 14.0) * 0.03, 0.5);
            ms.mulPose(Axis.YP.rotationDegrees(t * 2.2F));
            ms.scale(0.75F, 0.75F, 0.75F);
            Minecraft.getInstance().getItemRenderer().renderStatic(be.stone(), ItemDisplayContext.GROUND, glow(light), overlay, ms, buf, be.getLevel(), 0);
            ms.popPose();
        }
    }

    private SpaceRenderers() {}
}
