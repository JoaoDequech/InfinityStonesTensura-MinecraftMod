package com.infinitystones.tensura.mixin.port;

import com.infinitystones.tensura.client.render.BodyPoseClient;
import com.infinitystones.tensura.client.render.GauntletPose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * First person: the hand on screen follows the power's body pose (BodyPoses) and the Snap raise, inside the hand's own
 * push/pop so nothing leaks into the other hand. Only the casting arm moves (the gauntlet arm, else the main arm).
 */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandMixin {
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER))
    private void infinity$pose(AbstractClientPlayer p, float pt, float pitch, InteractionHand hand, float swing, ItemStack stack, float equip,
                               PoseStack ps, MultiBufferSource buf, int light, CallbackInfo ci) {
        var g = com.infinitystones.tensura.registry.ModItems.INFINITY_GAUNTLET.get();
        boolean gauntletOff = !p.getMainHandItem().is(g) && (p.getOffhandItem().is(g) || com.infinitystones.tensura.skill.CuriosCompat.has(p, s -> s.is(g)));
        InteractionHand casting = gauntletOff ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        if (hand != casting) return;
        HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? p.getMainArm() : p.getMainArm().getOpposite();
        float s = arm == HumanoidArm.RIGHT ? 1 : -1;
        float raise = GauntletPose.raise(p);
        if (raise > 0) { // the Snap: fist lifted high in front of the face
            ps.translate(-s * 0.12F * raise, 0.32F * raise, -0.08F * raise);
            ps.mulPose(Axis.ZP.rotationDegrees(s * 12F * raise));
            return;
        }
        int id = p.getId();
        int kind = BodyPoseClient.kind(id);
        float w = BodyPoseClient.weight(id);
        if (kind == 0 || w <= 0) return;
        float t = BodyPoseClient.age(id);
        switch (kind) {
            case 1 -> { // AIM: hand up to the crosshair, trembling while channelling
                float tr = BodyPoseClient.length(id) < 0 ? Mth.sin(t * 40F) * 0.006F : 0;
                ps.translate(-s * 0.12F * w + tr, 0.16F * w + tr, -0.2F * w);
                ps.mulPose(Axis.XP.rotationDegrees(14F * w));
            }
            case 2 -> { // SKY: arm thrown up, out of the bottom of the screen
                ps.translate(-s * 0.05F * w, 0.55F * w, 0.05F * w);
                ps.mulPose(Axis.XP.rotationDegrees(40F * w));
            }
            case 3 -> { // SLAM: up over the head, then down hard
                float len = Math.max(0.5F, BodyPoseClient.length(id)), k = t / len;
                float y = k < 0.35F ? 0.55F * (k / 0.35F) : k < 0.5F ? Mth.lerp((k - 0.35F) / 0.15F, 0.55F, -0.3F) : -0.3F;
                ps.translate(0, y * w, -0.1F * w);
            }
            case 4 -> ps.translate(-s * 0.26F * w, 0.04F * w, 0.06F * w); // SELF: hand drawn in to the chest
            case 5 -> { // PUSH
                float k = Mth.clamp(t / 0.22F, 0, 1), thrust = 1 - (1 - k) * (1 - k);
                ps.translate(-s * 0.1F * w, 0.08F * w, -0.38F * thrust * w);
            }
            case 6 -> ps.translate(-s * 0.2F * w, (0.1F + Mth.sin(t * 2.6F) * 0.02F) * w, -0.12F * w); // CONJURE
            default -> { }
        }
    }
}
