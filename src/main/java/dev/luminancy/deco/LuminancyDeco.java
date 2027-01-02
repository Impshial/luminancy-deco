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
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.MissingMappingsEvent;

@Mod(LuminancyDeco.ID)
public final class LuminancyDeco {
    public static final String ID = Architecture.ID;
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final Map<String, RegistryObject<Block>> CATALOG = new LinkedHashMap<>();
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, ID);
    static final RegistryObject<BlockEntityType<FurnitureEntity>> FURNITURE = ENTITIES.register("furniture", () ->
            BlockEntityType.Builder.of(FurnitureEntity::new, java.util.Arrays.stream(Furnishing.values())
                    .filter(Furnishing::dynamic).map(LuminancyDeco::block).toArray(Block[]::new)).build(null));
    static final RegistryObject<MenuType<StorageMenu>> STORAGE = MENUS.register("storage", () ->
            IForgeMenuType.create((id, inventory, data) -> new StorageMenu(id, inventory, data.readEnum(Furnishing.class))));

    static Block block(Furnishing piece) { return CATALOG.get(piece.id()).get(); }

    public LuminancyDeco(FMLJavaModLoadingContext context) {
        for (Style style : Architecture.STYLES) {
            for (Form form : Form.values()) {
                String name = style.id(form);
                var block = BLOCKS.register(name, () -> create(style, form));
                CATALOG.put(name, block);
                ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
            }
        }
        for (var piece : Furnishing.values()) {
            var block = BLOCKS.register(piece.id(), () -> FurnitureBlock.create(piece));
            CATALOG.put(piece.id(), block);
            ITEMS.register(piece.id(), () -> piece == Furnishing.FLOATING_CANDLE
                    ? new FloatingCandleItem(block.get()) : new BlockItem(block.get(), new Item.Properties()));
        }
        for (Stone stone : Architecture.DYED)
            ITEMS.register(stone.dyeId(), () -> new Item(new Item.Properties()));
        TABS.register(ID, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup." + ID))
                .withTabsBefore(ResourceLocation.fromNamespaceAndPath(Luminancy.MOD_ID, Luminancy.MOD_ID))
                .icon(() -> new ItemStack(CATALOG.get("gilded_luminite_pillar_base").get()))
                .displayItems((parameters, output) -> ITEMS.getEntries().forEach(item -> output.accept(item.get())))
                .build());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(LuminancyDeco::removedFurniture);
        var bus = context.getModEventBus();
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() ->
                CraftingHelper.register(EmptyFurnitureIngredient.ID, EmptyFurnitureIngredient.SERIALIZER)));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        TABS.register(bus);
        var mod = context.getContainer().getModInfo();
        var parent = ModList.get().getModContainerById(Luminancy.MOD_ID).orElseThrow().getModInfo();
        LogUtils.getLogger().info("Loaded {} {} with {} {}", mod.getDisplayName(), mod.getVersion(),
                parent.getDisplayName(), parent.getVersion());
    }

    // Retire only the two Crystal Ball mappings from 0.3.0. Keep Forge's handling of unrelated missing IDs.
    private static void removedFurniture(MissingMappingsEvent event) {
        for (var entry : event.getMappings(Registries.BLOCK, ID))
            if (entry.getKey().getPath().equals("crystal_ball")) entry.warn();
        for (var entry : event.getMappings(Registries.ITEM, ID))
            if (entry.getKey().getPath().equals("crystal_ball")) entry.warn();
    }

    static MapColor mapColor(Stone stone) {
        return switch (stone) {
            case LUMINITE -> MapColor.COLOR_PURPLE;
            case ALABASTITE -> MapColor.QUARTZ;
            case TENEBRIS -> MapColor.TERRACOTTA_PURPLE;
            case LYSIUM -> MapColor.TERRACOTTA_MAGENTA;
            case VELSLATE -> MapColor.COLOR_BLACK;
            case CORSLATE -> MapColor.COLOR_GREEN;
        };
    }

    private static Block create(Style style, Form form) {
        Properties stone = Properties.copy(Blocks.STONE_BRICKS).mapColor(mapColor(style.stone()));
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
