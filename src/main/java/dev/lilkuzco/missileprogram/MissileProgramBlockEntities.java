package dev.lilkuzco.missileprogram;

import dev.lilkuzco.missileprogram.material.CentrifugeBlockEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.Set;

public final class MissileProgramBlockEntities {

    public static final BlockEntityType<CentrifugeBlockEntity> CENTRIFUGE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, MissileProgram.id("centrifuge"),
            new BlockEntityType<>(CentrifugeBlockEntity::new,
                    Set.of(MissileProgramBlocks.CENTRIFUGE)));

    static void register() {
        // Class-load only.
    }

    private MissileProgramBlockEntities() {}
}
