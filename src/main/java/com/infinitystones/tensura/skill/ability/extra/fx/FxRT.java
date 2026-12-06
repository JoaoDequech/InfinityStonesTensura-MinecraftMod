package com.infinitystones.tensura.skill.ability.extra.fx;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;

/**
 * Additive glow for world effects. Same look as {@link RenderType#lightning()} but drawn to the main target: in the
 * pack (Sodium + Iris + Veil) geometry sent to the weather target from AFTER_PARTICLES never reached the screen.
 */
public final class FxRT extends RenderType {
    public static final RenderType GLOW = create("infinity_fx_glow", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1 << 18,
            false, true, CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(LIGHTNING_TRANSPARENCY)
                    .setWriteMaskState(COLOR_WRITE)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));

    /** Plain alpha-blended pass under the glow: additive alone vanishes on bright daylight floors. */
    public static final RenderType CORE = create("infinity_fx_core", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1 << 18,
            false, true, CompositeState.builder()
                    .setShaderState(POSITION_COLOR_SHADER)
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(COLOR_WRITE)
                    .setCullState(NO_CULL)
                    .createCompositeState(false));

    private FxRT(String n, VertexFormat f, VertexFormat.Mode m, int s, boolean a, boolean b, Runnable r1, Runnable r2) {
        super(n, f, m, s, a, b, r1, r2);
    }
}
