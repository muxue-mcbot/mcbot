package com.mcbot.servercontrol;

import com.mojang.serialization.JsonOps;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Version shim for MC 1.20.1: an item's data (NBT before 1.20.5) read into what the shared code compares and prints
 * ({@link ItemData}), so receipts and guards look the same on every version (see {@link Version}). NBT keys are named
 * by the 1.21 data component they became; data no component is known for is 1.21's minecraft:custom_data.
 */
final class VersionItems {
    private VersionItems() {}

    /** The stack carries no data beyond what its item has by default (a new tool's {Damage:0} is a default). */
    static boolean noExtraData(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null || tag.isEmpty() || tag.size() == 1 && tag.contains("Damage", Tag.TAG_ANY_NUMERIC) && tag.getInt("Damage") == 0;
    }

    /** The potion in a bottle or tipped arrow, null when none (water and awkward potions are potions too). */
    static ResourceLocation potion(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains("Potion", Tag.TAG_STRING)) return null;
        Potion potion = PotionUtils.getPotion(stack);
        return potion == Potions.EMPTY ? null : BuiltInRegistries.POTION.getKey(potion);
    }

    /** Effects added to the stack beyond its potion's own. */
    static boolean customPotionEffects(ItemStack stack) { return !PotionUtils.getCustomEffects(stack).isEmpty(); }

    /** Whether the server knows a potion of this id. */
    static boolean potionExists(ResourceLocation id) { return BuiltInRegistries.POTION.getOptional(id).isPresent(); }

    /** One bottle (or splash, lingering) of this known potion. */
    static ItemStack potionStack(Item item, ResourceLocation potion) {
        return PotionUtils.setPotion(new ItemStack(item), BuiltInRegistries.POTION.getOptional(potion).orElseThrow());
    }

    /** A water bottle. */
    static ItemStack waterBottle() { return PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER); }

    /** Enchantments on the stack, in the stack's order. */
    static List<ItemData.Enchant> enchantments(ItemStack stack) { return list(stack.getEnchantmentTags()); }

    /** Enchantments stored in an enchanted book. */
    static List<ItemData.Enchant> storedEnchantments(ItemStack stack) { return list(EnchantedBookItem.getEnchantments(stack)); }

    private static List<ItemData.Enchant> list(ListTag enchantments) {
        if (enchantments.isEmpty()) return List.of();
        List<ItemData.Enchant> list = new ArrayList<>();
        for (int i = 0; i < enchantments.size(); i++) {
            CompoundTag entry = enchantments.getCompound(i);
            ResourceLocation id = EnchantmentHelper.getEnchantmentId(entry);
            list.add(new ItemData.Enchant(id == null ? "?" : id.toString(), EnchantmentHelper.getEnchantmentLevel(entry)));
        }
        return list;
    }

    /** The levels of the stack's enchantments added up, curses (binding, vanishing) left out. */
    static int nonCurseLevels(ItemStack stack) {
        int levels = 0;
        for (var entry : EnchantmentHelper.deserializeEnchantments(stack.getEnchantmentTags()).entrySet())
            if (!entry.getKey().isCurse()) levels += entry.getValue();
        return levels;
    }

    /** Worn, it cannot be taken off again (curse of binding). */
    static boolean binding(ItemStack stack) { return EnchantmentHelper.hasBindingCurse(stack); }

    /** Adds silk touch I to the stack (a test tool for what a block drops). */
    static void enchantSilkTouch(ItemStack stack, RegistryAccess registries) { stack.enchant(Enchantments.SILK_TOUCH, 1); }

    /** The enchantment an enchanting table's clue number stands for, "?" when it stands for none. */
    static String enchantmentByNumber(RegistryAccess registries, int number) {
        Enchantment enchantment = BuiltInRegistries.ENCHANTMENT.byId(number);
        ResourceLocation id = enchantment == null ? null : BuiltInRegistries.ENCHANTMENT.getKey(enchantment);
        return id == null ? "?" : id.toString();
    }

    /** Damage taken as the stack records it, 0 when it records none. */
    static int damage(ItemStack stack) { CompoundTag tag = stack.getTag(); return tag == null ? 0 : tag.getInt("Damage"); }

    /** Renamed (anvil or command). */
    static boolean customName(ItemStack stack) { return stack.hasCustomHoverName(); }

    /** What anvil work has added to the next repair's cost, 0 when none. */
    static int repairCost(ItemStack stack) { return stack.getBaseRepairCost(); }

    /**
     * The data the stack carries beyond its item's defaults that is not of these kinds, each named by the id of the
     * 1.21 component it became. Empty when there is none.
     */
    static List<String> otherData(ItemStack stack, Set<ItemData.Kind> named) {
        List<String> other = new ArrayList<>();
        CompoundTag tag = stack.getTag();
        if (tag == null) return other;
        for (String key : tag.getAllKeys()) {
            if (key.equals("Damage") && tag.getInt("Damage") == 0) continue;
            if ((key.equals("display") || key.equals("BlockEntityTag")) && tag.get(key) instanceof CompoundTag inner)
                for (String part : inner.getAllKeys()) other(key + "." + part, named, other);
            else other(key, named, other);
        }
        return other;
    }

    private static void other(String path, Set<ItemData.Kind> named, List<String> other) {
        ItemData.Kind kind = kind(path);
        if (kind != null && named.contains(kind)) return;
        String id = COMPONENTS.getOrDefault(path, path.startsWith("BlockEntityTag.") ? "minecraft:block_entity_data" : "minecraft:custom_data");
        if (!other.contains(id)) other.add(id);
    }

    /** The kind the shared code names for an NBT key (inner keys as "display.Name"), or null. */
    private static ItemData.Kind kind(String path) {
        return switch (path) {
            case "Potion", "CustomPotionEffects", "CustomPotionColor" -> ItemData.Kind.POTION;
            case "Enchantments" -> ItemData.Kind.ENCHANTMENTS;
            case "StoredEnchantments" -> ItemData.Kind.STORED_ENCHANTMENTS;
            case "Damage" -> ItemData.Kind.DAMAGE;
            case "display.Name" -> ItemData.Kind.CUSTOM_NAME;
            case "display.Lore" -> ItemData.Kind.LORE;
            case "RepairCost" -> ItemData.Kind.REPAIR_COST;
            case "BlockEntityTag.Patterns" -> ItemData.Kind.BANNER_PATTERNS;
            case "BlockEntityTag.Base" -> ItemData.Kind.BASE_COLOR;
            default -> null;
        };
    }

    /**
     * Vanilla NBT keys (inner keys as "display.Name") and the 1.21 data component each became. Anything else on a stack
     * is a mod's data, which 1.21 keeps in minecraft:custom_data.
     */
    private static final Map<String, String> COMPONENTS = Map.ofEntries(
        Map.entry("Potion", "minecraft:potion_contents"), Map.entry("CustomPotionEffects", "minecraft:potion_contents"),
        Map.entry("CustomPotionColor", "minecraft:potion_contents"), Map.entry("Enchantments", "minecraft:enchantments"),
        Map.entry("StoredEnchantments", "minecraft:stored_enchantments"), Map.entry("Damage", "minecraft:damage"),
        Map.entry("RepairCost", "minecraft:repair_cost"), Map.entry("display.Name", "minecraft:custom_name"),
        Map.entry("display.Lore", "minecraft:lore"), Map.entry("display.color", "minecraft:dyed_color"),
        Map.entry("display.MapColor", "minecraft:map_color"), Map.entry("BlockEntityTag.Patterns", "minecraft:banner_patterns"),
        Map.entry("BlockEntityTag.Base", "minecraft:base_color"), Map.entry("BlockEntityTag", "minecraft:block_entity_data"),
        Map.entry("Unbreakable", "minecraft:unbreakable"),
        Map.entry("HideFlags", "minecraft:hide_additional_tooltip"), Map.entry("CustomModelData", "minecraft:custom_model_data"),
        Map.entry("AttributeModifiers", "minecraft:attribute_modifiers"), Map.entry("CanDestroy", "minecraft:can_break"),
        Map.entry("CanPlaceOn", "minecraft:can_place_on"), Map.entry("EntityTag", "minecraft:entity_data"),
        Map.entry("BucketVariantTag", "minecraft:bucket_entity_data"), Map.entry("BlockStateTag", "minecraft:block_state"),
        Map.entry("Trim", "minecraft:trim"), Map.entry("SkullOwner", "minecraft:profile"), Map.entry("Fireworks", "minecraft:fireworks"),
        Map.entry("Explosion", "minecraft:firework_explosion"), Map.entry("Items", "minecraft:bundle_contents"),
        Map.entry("ChargedProjectiles", "minecraft:charged_projectiles"), Map.entry("Charged", "minecraft:charged_projectiles"),
        Map.entry("map", "minecraft:map_id"), Map.entry("Decorations", "minecraft:map_decorations"),
        Map.entry("map_scale_direction", "minecraft:map_post_processing"), Map.entry("map_to_lock", "minecraft:map_post_processing"),
        Map.entry("LodestonePos", "minecraft:lodestone_tracker"), Map.entry("LodestoneDimension", "minecraft:lodestone_tracker"),
        Map.entry("LodestoneTracked", "minecraft:lodestone_tracker"), Map.entry("Effects", "minecraft:suspicious_stew_effects"),
        Map.entry("instrument", "minecraft:instrument"), Map.entry("Recipes", "minecraft:recipes"),
        Map.entry("DebugProperty", "minecraft:debug_stick_state"), Map.entry("pages", "minecraft:written_book_content"),
        Map.entry("title", "minecraft:written_book_content"), Map.entry("author", "minecraft:written_book_content"),
        Map.entry("generation", "minecraft:written_book_content"), Map.entry("resolved", "minecraft:written_book_content"),
        Map.entry("filtered_title", "minecraft:written_book_content"), Map.entry("filtered_pages", "minecraft:written_book_content"));

    /** Armour points and toughness the stack adds worn in this slot: {armour, toughness}, flat additions only. */
    static double[] armourPoints(ItemStack stack, EquipmentSlot slot) {
        double[] sums = {0, 0};
        stack.getAttributeModifiers(slot).forEach((attribute, modifier) -> {
            if (modifier.getOperation() != AttributeModifier.Operation.ADDITION) return;
            if (attribute == Attributes.ARMOR) sums[0] += modifier.getAmount();
            else if (attribute == Attributes.ARMOR_TOUGHNESS) sums[1] += modifier.getAmount();
        });
        return sums;
    }

    /**
     * What eating the stack does for this eater (Forge lets the stack decide), or null when it is not food. 1.20.1 keeps
     * the saturation modifier (points = nutrition x modifier x 2, as 1.21 stores it) and no leftover item: a stew's bowl
     * comes from its BowlFoodItem class.
     */
    static FoodSafety.Food food(ItemStack stack, LivingEntity eater) {
        FoodProperties food = stack.getFoodProperties(eater);
        if (food == null) return null;
        int nutrition = food.getNutrition();
        Optional<ItemStack> left = stack.getItem() instanceof BowlFoodItem ? Optional.of(new ItemStack(Items.BOWL)) : Optional.empty();
        return new FoodSafety.Food(nutrition, nutrition * food.getSaturationModifier() * 2.0F, stack.getUseDuration(), !food.getEffects().isEmpty(), food.canAlwaysEat(), left);
    }

    /**
     * Whether an item of this exact class eats as plain Item food: Item, a plantable crop (ItemNameBlockItem) eaten from
     * the hand, or the enchanted golden apple, whose EnchantedGoldenAppleItem only adds the glint (1.21 makes it a plain
     * Item). Stews' BowlFoodItem stays out: its bowl swap has not been tried in game.
     */
    static boolean plainFood(Class<?> kind) {
        return kind == Item.class || kind == ItemNameBlockItem.class || kind == EnchantedGoldenAppleItem.class;
    }

    /** The id of data on the stack that is never saved, or null when there is none (1.20.1 saves all of a stack's NBT). */
    static String transientData(ItemStack stack) { return null; }

    /**
     * All of the stack's data as NBT keyed by component id in the 1.21 shape ("minecraft:damage": 3,
     * "minecraft:enchantments": {levels: {...}}, ...), empty when it cannot be written. This is the "components" of
     * the wire protocol (docs/server_body_protocol.md): client-runtime reads these keys, so every version gives them.
     * Damage, enchantments, stored enchantments, name, lore, repair cost and potion are translated; a mod's own data goes
     * to minecraft:custom_data as 1.21 keeps it. Other vanilla data (and custom potion effects) has no translation here,
     * so the stack is refused rather than given in another shape.
     */
    static Optional<Tag> encodeData(ItemStack stack, HolderLookup.Provider registries) {
        CompoundTag out = new CompoundTag(), custom = new CompoundTag();
        // 1.21 lists an item's default components too: every tool has a damage, every potion its contents.
        if (stack.isDamageableItem()) out.putInt("minecraft:damage", 0);
        CompoundTag potion = stack.getItem() instanceof PotionItem || stack.getItem() instanceof TippedArrowItem ? new CompoundTag() : null;
        CompoundTag tag = stack.getTag();
        if (tag != null) for (String key : tag.getAllKeys()) {
            Tag value = tag.get(key);
            switch (key) {
                case "Damage", "RepairCost" -> {
                    if (!(value instanceof NumericTag number)) return Optional.empty();
                    out.putInt(COMPONENTS.get(key), number.getAsInt());
                }
                case "Enchantments", "StoredEnchantments" -> {
                    CompoundTag levels = levels(value);
                    if (levels == null) return Optional.empty();
                    CompoundTag enchantments = new CompoundTag();
                    enchantments.put("levels", levels);
                    out.put(COMPONENTS.get(key), enchantments);
                }
                case "display" -> {
                    if (!(value instanceof CompoundTag display)) return Optional.empty();
                    for (String part : display.getAllKeys()) {
                        Tag text = switch (part) {
                            case "Name" -> display.get(part) instanceof StringTag json ? component(json.getAsString()) : null;
                            case "Lore" -> lore(display.get(part));
                            default -> null;
                        };
                        if (text == null) return Optional.empty();
                        out.put(COMPONENTS.get("display." + part), text);
                    }
                }
                case "Potion", "CustomPotionColor" -> {
                    if (potion == null) potion = new CompoundTag();
                    if (key.equals("CustomPotionColor")) {
                        if (!(value instanceof NumericTag color)) return Optional.empty();
                        potion.putInt("custom_color", color.getAsInt());
                    } else {
                        ResourceLocation id = value instanceof StringTag name ? ResourceLocation.tryParse(name.getAsString()) : null;
                        if (id == null) return Optional.empty();
                        if (!id.equals(BuiltInRegistries.POTION.getKey(Potions.EMPTY))) potion.putString("potion", id.toString());
                    }
                }
                default -> {
                    if (COMPONENTS.containsKey(key)) return Optional.empty();
                    custom.put(key, value.copy());
                }
            }
        }
        if (potion != null) out.put("minecraft:potion_contents", potion);
        if (!custom.isEmpty()) out.put("minecraft:custom_data", custom);
        return Optional.of(out);
    }

    /** An enchantment list as 1.21's {id: level} map, or null when an entry is malformed. */
    private static CompoundTag levels(Tag value) {
        if (!(value instanceof ListTag list) || !list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND) return null;
        CompoundTag levels = new CompoundTag();
        for (int i = 0; i < list.size(); i++) {
            ResourceLocation id = EnchantmentHelper.getEnchantmentId(list.getCompound(i));
            if (id == null) return null;
            levels.putInt(id.toString(), EnchantmentHelper.getEnchantmentLevel(list.getCompound(i)));
        }
        return levels;
    }

    /** Lore lines as 1.21 writes them, or null when a line cannot be read or the lines would not form one NBT list. */
    private static Tag lore(Tag value) {
        if (!(value instanceof ListTag lines) || !lines.isEmpty() && lines.getElementType() != Tag.TAG_STRING) return null;
        ListTag out = new ListTag();
        for (int i = 0; i < lines.size(); i++) {
            Tag line = component(lines.getString(i));
            if (line == null || !out.isEmpty() && out.getElementType() != line.getId()) return null;
            out.add(line);
        }
        return out;
    }

    /** A JSON text component as 1.21 writes it in NBT: a plain text as its string, anything else as a compound; null when unreadable. */
    private static Tag component(String json) {
        try {
            Component text = Component.Serializer.fromJson(json);
            if (text == null) return null;
            if (text.getStyle().isEmpty() && text.getSiblings().isEmpty() && text.getContents() instanceof net.minecraft.network.chat.contents.LiteralContents literal)
                return StringTag.valueOf(literal.text());
            return JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE, Component.Serializer.toJsonTree(text));
        } catch (RuntimeException unreadable) {
            return null;
        }
    }

    /** How many of this item one stack holds by default. */
    static int maxStackSize(Item item) { return item.getMaxStackSize(); }
}
