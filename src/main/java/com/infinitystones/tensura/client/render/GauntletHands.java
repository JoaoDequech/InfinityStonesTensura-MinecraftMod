package com.infinitystones.tensura.client.render;

import com.infinitystones.tensura.InfinityStones;
import com.infinitystones.tensura.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * First person: a gauntlet worn in an accessory slot shows small and low in the empty off-hand corner, so you see it
 * (sockets, cast flashes) without it covering the screen. Held gauntlets use their normal first-person item view.
 */
@EventBusSubscriber(modid = InfinityStones.MOD_ID, value = Dist.CLIENT)
public final class GauntletHands {
    private static ItemStack shown = ItemStack.EMPTY;

    @SubscribeEvent
    public static void hand(RenderHandEvent e) {
        if (e.getHand() != InteractionHand.OFF_HAND || !e.getItemStack().isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || p.isInvisible() || p.getMainHandItem().is(ModItems.INFINITY_GAUNTLET.get())) return;
        if (!com.infinitystones.tensura.skill.CuriosCompat.has(p, s -> s.is(ModItems.INFINITY_GAUNTLET.get()))) return;
        if (shown.isEmpty()) shown = new ItemStack(ModItems.INFINITY_GAUNTLET.get());
        boolean right = p.getMainArm().getOpposite() == HumanoidArm.RIGHT;
        float side = right ? 1F : -1F;
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        // the vanilla off-hand spot, pushed further down and out, then shrunk (the user asked for small, not screen-filling)
        float swing = e.getSwingProgress(), lift = (float) Math.sin(swing * Math.PI) * 0.05F;
        pose.translate(side * 0.66F, -0.70F + lift - e.getEquipProgress() * 0.6F, -0.86F);
        pose.mulPose(Axis.YP.rotationDegrees(side * 8F));
        pose.scale(0.62F, 0.62F, 0.62F);
        mc.getItemRenderer().renderStatic(p, shown, right ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
                !right, pose, e.getMultiBufferSource(), p.level(), e.getPackedLight(), OverlayTexture.NO_OVERLAY, p.getId());
        pose.popPose();
    }

    private GauntletHands() {}
}
