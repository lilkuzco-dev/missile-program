package dev.lilkuzco.missileprogram;

import dev.lilkuzco.missileprogram.material.CentrifugeMenu;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

public final class MissileProgramMenus {

    public static final MenuType<CentrifugeMenu> CENTRIFUGE = Registry.register(
            BuiltInRegistries.MENU, MissileProgram.id("centrifuge").toString(),
            new MenuType<>(CentrifugeMenu::new, FeatureFlags.VANILLA_SET));

    static void register() {
        // Class-load only.
    }

    private MissileProgramMenus() {}
}
