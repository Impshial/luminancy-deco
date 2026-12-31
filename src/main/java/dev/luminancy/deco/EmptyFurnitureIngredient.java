package dev.luminancy.deco;

import com.google.gson.*;
import java.util.stream.Stream;
import net.minecraft.nbt.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.crafting.*;
import net.minecraftforge.registries.ForgeRegistries;

/** Furniture scatters its inventory on break. Also check externally packed stacks at match time. */
final class EmptyFurnitureIngredient extends AbstractIngredient {
    static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Architecture.ID, "empty_furniture");
    private final Item item;

    private EmptyFurnitureIngredient(Item item) {
        super(Stream.of(new Ingredient.ItemValue(new ItemStack(item))));
        this.item = item;
    }

    static final IIngredientSerializer<EmptyFurnitureIngredient> SERIALIZER = new IIngredientSerializer<>() {
        public EmptyFurnitureIngredient parse(JsonObject json) {
            var id = ResourceLocation.parse(json.get("item").getAsString());
            var item = ForgeRegistries.ITEMS.getValue(id);
            if (item == null || item == Items.AIR) throw new JsonSyntaxException("Unknown furniture " + id);
            return new EmptyFurnitureIngredient(item);
        }
        public EmptyFurnitureIngredient parse(FriendlyByteBuf buf) {
            return new EmptyFurnitureIngredient(buf.readItem().getItem());
        }
        public void write(FriendlyByteBuf buf, EmptyFurnitureIngredient value) { buf.writeItem(new ItemStack(value.item)); }
    };

    @Override public boolean test(ItemStack stack) {
        if (stack == null || !stack.is(item)) return false;
        var root = stack.getTag();
        if (root != null) {
            if (!emptyItems(root)) return false;
            if (root.contains("BlockEntityTag")) {
                if (!(root.get("BlockEntityTag") instanceof CompoundTag data) || !emptyItems(data)) return false;
                if (data.contains("id") && !data.getString("id").equals(Architecture.ID + ":furniture")) return false;
                if (data.contains("ForgeCaps") && (!(data.get("ForgeCaps") instanceof CompoundTag caps) || !caps.isEmpty()))
                    return false;
            }
        }
        try {
            var handler = stack.getCapability(ForgeCapabilities.ITEM_HANDLER);
            if (handler.isPresent()) {
                var slots = handler.orElseThrow(IllegalStateException::new);
                for (int i = 0; i < slots.getSlots(); i++) if (!slots.getStackInSlot(i).isEmpty()) return false;
            }
            return true;
        } catch (RuntimeException unreadable) {
            return false;
        }
    }

    private static boolean emptyItems(CompoundTag data) {
        // ContainerHelper stores no entries for empty slots. Any entry, even a malformed one, is unsafe.
        return !data.contains("LootTable") && !data.contains("Inventory")
                && (!data.contains("Items") || data.get("Items") instanceof ListTag list && list.isEmpty());
    }

    @Override public boolean isSimple() { return false; }
    @Override public IIngredientSerializer<?> getSerializer() { return SERIALIZER; }
    @Override public JsonElement toJson() {
        var json = new JsonObject();
        json.addProperty("type", ID.toString());
        json.addProperty("item", ForgeRegistries.ITEMS.getKey(item).toString());
        return json;
    }
}
