package com.custom.apocalypseloot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Global Loot Modifier для всех сундуков структур (ванильных и модовых).
 * Добавляет до 2 модовых предметов в обычные сундуки и до 3 — в редкие/опасные структуры.
 */
public class StructureLootModifier extends LootModifier {
    public static final Codec<StructureLootModifier> CODEC = RecordCodecBuilder.create(
            inst -> codecStart(inst).apply(inst, StructureLootModifier::new)
    );

    private static final Set<String> STRUCTURE_MOD_NAMESPACES = Set.of(
            "big_lost_city",
            "ras",
            "underground_villages",
            "undergroundvillages",
            "midgard",
            "takesapillage",
            "adastradungeons"
    );

    private static final String[] CHEST_PATH_KEYWORDS = {
            "chest", "loot", "barrel", "crate", "supply", "stash", "storage",
            "house", "building", "room", "dungeon", "tower", "bunker", "city",
            "village", "ruin", "camp", "outpost", "mansion", "fortress", "temple",
            "shipwreck", "mineshaft", "treasure", "vault", "armory", "police",
            "military", "hospital", "shop", "store", "market", "warehouse",
            "basement", "attic", "office", "apartment", "shelter", "cabin",
            "shack", "tent", "crypt", "tomb", "castle", "barracks", "fort", "keep"
    };

    private static final String[] HIGH_TIER_KEYWORDS = {
            "dungeon", "stronghold", "bastion", "end_city", "mansion", "outpost",
            "fortress", "ancient_city", "buried_treasure", "treasure", "military",
            "bunker", "vault", "armory", "police", "tower", "castle", "barracks",
            "boss", "midgard", "takesapillage", "astradungeon", "keep", "fort",
            "crypt", "tomb", "hospital", "lab"
    };

    private enum LootCategory {
        TACZ_AMMO,
        FARMERS_DELIGHT,
        THIRST,
        TRYDEAS_MELEE,
        COPPER_GEAR,
        TACZ_ATTACHMENT,
        AD_ASTRA,
        TACZ_GUN,
        BACKPACK
    }

    public StructureLootModifier(LootItemCondition[] conditionsIn) {
        super(conditionsIn);
    }

    @Override
    protected @NotNull ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        ResourceLocation tableId = context.getQueriedLootTableId();
        if (tableId == null || !isTargetStructureChest(tableId)) {
            return generatedLoot;
        }

        boolean highTier = isHighTierChest(tableId);
        List<ItemStack> extras = rollExtraLoot(context.getRandom(), highTier);
        for (ItemStack stack : extras) {
            if (!stack.isEmpty()) {
                generatedLoot.add(stack);
            }
        }
        return generatedLoot;
    }

    public static List<ItemStack> rollExtraLoot(RandomSource random, boolean highTier) {
        List<ItemStack> result = new ArrayList<>();
        int maxExtraStacks = highTier ? 3 : 2;

        LootCategory[] categories = LootCategory.values();
        // Перемешиваем порядок категорий, чтобы лимит maxExtraStacks не давал преимущество только верхним
        for (int i = categories.length - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            LootCategory tmp = categories[i];
            categories[i] = categories[j];
            categories[j] = tmp;
        }

        for (LootCategory category : categories) {
            if (result.size() >= maxExtraStacks) {
                break;
            }
            float chance = getCategoryChance(category, highTier);
            if (random.nextFloat() >= chance) {
                continue;
            }

            ItemStack rolled = rollCategoryItem(category, random, highTier);
            if (!rolled.isEmpty()) {
                result.add(rolled);
            }
        }
        return result;
    }

    private static float getCategoryChance(LootCategory category, boolean highTier) {
        return switch (category) {
            case TACZ_AMMO -> highTier ? 0.50F : 0.35F;
            case FARMERS_DELIGHT -> 0.30F;
            case THIRST -> highTier ? 0.22F : 0.20F;
            case TRYDEAS_MELEE -> highTier ? 0.18F : 0.12F;
            case COPPER_GEAR -> 0.12F;
            case TACZ_ATTACHMENT -> highTier ? 0.18F : 0.10F;
            case AD_ASTRA -> highTier ? 0.12F : 0.07F;
            case TACZ_GUN -> highTier ? 0.08F : 0.035F;
            case BACKPACK -> highTier ? 0.06F : 0.03F;
        };
    }

    private static ItemStack rollCategoryItem(LootCategory category, RandomSource random, boolean highTier) {
        return switch (category) {
            case TACZ_AMMO -> TaczLootBridge.rollRandomAmmo(random, highTier);
            case FARMERS_DELIGHT -> ModLootPools.rollFarmersDelight(random);
            case THIRST -> ModLootPools.rollThirstItem(random);
            case TRYDEAS_MELEE -> ModLootPools.rollTrydeasMelee(random);
            case COPPER_GEAR -> ModLootPools.rollCopperGear(random);
            case TACZ_ATTACHMENT -> TaczLootBridge.rollRandomAttachment(random);
            case AD_ASTRA -> ModLootPools.rollAdAstraMaterial(random);
            case TACZ_GUN -> TaczLootBridge.rollRandomGun(random, highTier);
            case BACKPACK -> ModLootPools.rollBackpackLoot(random);
        };
    }

    private static boolean isTargetStructureChest(ResourceLocation tableId) {
        String ns = tableId.getNamespace().toLowerCase(Locale.ROOT);
        String path = tableId.getPath().toLowerCase(Locale.ROOT);

        // Строго исключаем дроп с мобов, блоков, рыбалку, археологию, подарки и стартовый бонусный сундук
        if (path.startsWith("entities/")
                || path.startsWith("blocks/")
                || path.startsWith("gameplay/")
                || path.startsWith("archaeology/")
                || path.startsWith("shearing/")
                || path.startsWith("pots/")
                || path.startsWith("dispensers/")
                || path.contains("spawn_bonus_chest")
                || path.contains("bonus_chest")
                || path.contains("fishing")
                || path.contains("barter")
                || path.contains("hero_of_the_village")) {
            return false;
        }

        // Ванильные и модовые сундуки со стандартным префиксом chests/
        if (path.startsWith("chests/")) {
            return true;
        }

        // Таблицы из структурных модов вашей сборки
        if (STRUCTURE_MOD_NAMESPACES.contains(ns)) {
            return true;
        }

        // Прочие модовые структуры по ключевым словам
        for (String kw : CHEST_PATH_KEYWORDS) {
            if (path.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isHighTierChest(ResourceLocation tableId) {
        String full = (tableId.getNamespace() + ":" + tableId.getPath()).toLowerCase(Locale.ROOT);
        for (String kw : HIGH_TIER_KEYWORDS) {
            if (full.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
