package dev.luminancy.deco;

import com.mojang.logging.LogUtils;
import dev.luminancy.Luminancy;
import dev.luminancy.deco.Architecture.*;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(LuminancyDeco.ID)
public final class LuminancyDeco {
    public static final String ID = Architecture.ID;
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final Map<String, RegistryObject<Block>> CATALOG = new LinkedHashMap<>();

    public LuminancyDeco(FMLJavaModLoadingContext context) {
        for (Style style : Architecture.STYLES) {
            for (Form form : Form.values()) {
                String name = style.id(form);
                var block = BLOCKS.register(name, () -> create(style, form));
                CATALOG.put(name, block);
                ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
            }
        }
        TABS.register(ID, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + ID))
                .withTabsBefore(ResourceLocation.fromNamespaceAndPath(Luminancy.MOD_ID, Luminancy.MOD_ID))
                .icon(() -> new ItemStack(CATALOG.get("gilded_luminite_pillar_base").get()))
                .displayItems((parameters, output) -> CATALOG.values().forEach(block -> output.accept(block.get())))
                .build());
        var bus = context.getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TABS.register(bus);
        var mod = context.getContainer().getModInfo();
        var parent = ModList.get().getModContainerById(Luminancy.MOD_ID).orElseThrow().getModInfo();
        LogUtils.getLogger().info("Loaded {} {} with {} {}", mod.getDisplayName(), mod.getVersion(),
                parent.getDisplayName(), parent.getVersion());
    }

    private static Block create(Style style, Form form) {
        Properties stone = Properties.copy(Blocks.STONE_BRICKS)
                .mapColor(style.stone() == Stone.LUMINITE ? MapColor.COLOR_PURPLE : MapColor.QUARTZ);
        return switch (form.kind) {
            case FULL, TILE -> new Block(stone);
            case SLAB -> new SlabBlock(stone);
            case STAIRS -> new StairBlock(() -> CATALOG.get(style.id(form.family())).get().defaultBlockState(), stone);
            case WALL -> new WallBlock(stone);
            case COLUMN -> new ProfileBlock(stone, Architecture.column(form));
            case TRIM -> new TrimBlock(stone);
        };
    }
}
