package com.infinitystones.tensura.compat.create.space;

import com.infinitystones.tensura.compat.create.CreateMachineBlockEntities;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/** Space Vault standing up (a silo): grows up to 3x3 wide and 3x its width tall; joins only with other vertical ones. */
public class SpaceVaultVerticalBlock extends SpaceVaultBlock {
    public SpaceVaultVerticalBlock(Properties p) { super(p); }

    @Override
    public BlockEntityType<? extends ItemVaultBlockEntity> getBlockEntityType() {
        return CreateMachineBlockEntities.SPACE_VAULT_VERTICAL.get();
    }
}
