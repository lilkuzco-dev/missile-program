package dev.lilkuzco.missileprogram;

import dev.lilkuzco.missileprogram.launcher.LauncherMenu;
import dev.lilkuzco.missileprogram.launcher.MissileProgramNet;
import dev.lilkuzco.missileprogram.material.CentrifugeMenu;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

public final class MissileProgramMenus {

    public static final MenuType<CentrifugeMenu> CENTRIFUGE = Registry.register(
            BuiltInRegistries.MENU, MissileProgram.id("centrifuge").toString(),
            new MenuType<>(CentrifugeMenu::new, FeatureFlags.VANILLA_SET));

    public static final MenuType<LauncherMenu> LAUNCHER = Registry.register(
            BuiltInRegistries.MENU, MissileProgram.id("launcher").toString(),
            new MenuType<>(LauncherMenu::new, FeatureFlags.VANILLA_SET));

    static void register() {
        MissileProgramNet.registerCommon();
    }

    private MissileProgramMenus() {}
}
