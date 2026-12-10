package com.infinitystones.tensura.compat.create.client;

import com.infinitystones.tensura.compat.create.reality.GenesisGroveItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** While a Genesis Grove is held: a red outline around every inventory picked as its output (Create arm style). */
public final class GroveTargetOutline {
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        var held = mc.player.getMainHandItem();
        if (!(held.getItem() instanceof GenesisGroveItem)) held = mc.player.getOffhandItem();
        java.util.List<net.minecraft.core.BlockPos> targets;
        float alpha;
        if (held.getItem() instanceof GenesisGroveItem) { targets = GenesisGroveItem.targets(held); alpha = 1F; }
        else if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && mc.level.getBlockEntity(hit.getBlockPos())
                instanceof com.infinitystones.tensura.compat.create.reality.GenesisGroveBlockEntity g) { targets = g.targets(); alpha = 0.55F; }  // looking at a grove: its outputs, faint
        else return;
        if (targets.isEmpty()) return;
        var cam = e.getCamera().getPosition();
        var ms = e.getPoseStack();
        var buf = mc.renderBuffers().bufferSource();
        var vc = buf.getBuffer(RenderType.lines());
        float pulse = 0.75F + 0.25F * (float) Math.sin((mc.level.getGameTime() + e.getPartialTick().getGameTimeDeltaPartialTick(true)) * 0.2);
        ms.pushPose();
        ms.translate(-cam.x, -cam.y, -cam.z);
        for (var p : targets) LevelRenderer.renderLineBox(ms, vc, new AABB(p).inflate(0.004), 0.89F * pulse, 0.17F, 0.23F, alpha);
        ms.popPose();
        buf.endBatch(RenderType.lines());
    }

    private GroveTargetOutline() {}
}
