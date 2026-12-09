package com.infinitystones.tensura.compat.create.space;

import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.INamedIconOptions;
import com.simibubi.create.foundation.gui.AllIcons;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

/** What a Fold Ring lets through (scroll on its back face, like Create's own option slots). */
public enum PassMode implements INamedIconOptions {
    ALL(AllIcons.I_ACTIVE), ITEMS(AllIcons.I_TOOLBOX), NO_PLAYERS(AllIcons.I_PASSIVE), PLAYERS(AllIcons.I_RMB);

    private final AllIcons icon;
    PassMode(AllIcons icon) { this.icon = icon; }

    public boolean allows(Entity e) {
        return switch (this) {
            case ALL -> true;
            case ITEMS -> e instanceof ItemEntity;
            case NO_PLAYERS -> !(e instanceof Player);
            case PLAYERS -> e instanceof Player;
        };
    }

    @Override public AllIcons getIcon() { return icon; }
    @Override public String getTranslationKey() { return "infinity.fold.mode." + name().toLowerCase(java.util.Locale.ROOT); }
}
