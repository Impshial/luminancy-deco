package dev.luminancy.deco;

import dev.luminancy.Luminancy;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.forgespi.language.IModInfo;

@GameTestHolder(LuminancyDeco.ID)
@PrefixGameTestTemplate(false)
public final class DependencyGameTests {
    @GameTest(template = "empty")
    public static void loadsWithLuminancy(GameTestHelper helper) {
        var mods = ModList.get();
        var deco = mods.getModContainerById(LuminancyDeco.ID).orElseThrow().getModInfo();
        var parent = mods.getModContainerById(Luminancy.MOD_ID).orElseThrow().getModInfo();
        var dependency = deco.getDependencies().stream()
                .filter(dep -> dep.getModId().equals(parent.getModId())).findFirst().orElseThrow();

        helper.assertTrue(dependency.isMandatory(), "Luminancy must be required");
        helper.assertTrue(dependency.getSide() == IModInfo.DependencySide.BOTH, "Luminancy must load on both sides");
        helper.assertTrue(dependency.getOrdering() == IModInfo.Ordering.AFTER, "Deco must load after Luminancy");
        helper.assertTrue(dependency.getVersionRange().containsVersion(parent.getVersion()), "Incompatible parent version");
        helper.assertTrue(Luminancy.LUMITE_DUST.isPresent() && Luminancy.OXIDIZED_COPPER_INGOT.isPresent(),
                "The required Luminancy ingredients are missing");
        helper.assertTrue(Luminancy.SOUL_VESSEL.isPresent(), "Missing Luminancy Soul Vessel");
        helper.assertTrue(deco.getDependencies().stream().noneMatch(dep -> dep.getModId().equals("luminancy_automatons")
                && dep.isMandatory()), "Luminancy Automatons must remain optional");
        helper.succeed();
    }
}
