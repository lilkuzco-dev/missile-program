package dev.lilkuzco.missileprogram;

import dev.lilkuzco.missileprogram.launcher.LauncherBlockEntity;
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

    public static final BlockEntityType<LauncherBlockEntity> LAUNCHER = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, MissileProgram.id("launcher"),
            new BlockEntityType<>(LauncherBlockEntity::new,
                    Set.of(MissileProgramBlocks.LAUNCH_PAD, MissileProgramBlocks.MISSILE_SILO)));

    static void register() {
        // Class-load only.
    }

    private MissileProgramBlockEntities() {}
}
