package dev.luminancy.deco;

import com.mojang.logging.LogUtils;
import dev.luminancy.Luminancy;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(LuminancyDeco.ID)
public final class LuminancyDeco {
    public static final String ID = "luminancy_deco";

    public LuminancyDeco(FMLJavaModLoadingContext context) {
        var mod = context.getContainer().getModInfo();
        var parent = ModList.get().getModContainerById(Luminancy.MOD_ID).orElseThrow().getModInfo();
        LogUtils.getLogger().info("Loaded {} {} with {} {}", mod.getDisplayName(), mod.getVersion(),
                parent.getDisplayName(), parent.getVersion());
    }
}
