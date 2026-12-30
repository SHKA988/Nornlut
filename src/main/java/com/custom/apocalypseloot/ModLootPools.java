package com.custom.apocalypseloot;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TieredItem;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Динамически сканирует реестр предметов всех установленных модов из вашей сборки
 * и собирает сбалансированные пулы лута без привязки к жёстким ID.
 */
public final class ModLootPools {
    private static boolean scanned = false;

    private static final List<Item> TRYDEAS_MELEE = new ArrayList<>();
    private static final List<Item> FD_FOOD = new ArrayList<>();
    private static final List<Item> FD_SUPPLIES = new ArrayList<>();
    private static final List<Item> THIRST_ITEMS = new ArrayList<>();
    private static final List<Item> COPPER_GEAR = new ArrayList<>();
    private static final List<Item> BACKPACK_LOOT = new ArrayList<>();
    private static final List<Item> AD_ASTRA_MATERIALS = new ArrayList<>();

    private static final Set<String> ALLOWED_AD_ASTRA_PATHS = Set.of(
            "steel_ingot",
            "steel_plate",
            "steel_nugget",
            "iron_plate",
            "iron_rod",
            "wrench",
            "hammer"
    );

    private static final Set<String> ALLOWED_BACKPACK_PATHS = Set.of(
            "backpack",
            "copper_backpack",
            "pickup_upgrade",
            "feeding_upgrade",
            "compacting_upgrade",
            "filter_upgrade",
            "magnet_upgrade",
            "refill_upgrade",
            "tank_upgrade",
            "stack_upgrade_starter_tier",
            "stack_upgrade_tier_1"
    );

    private static final Set<String> ALLOWED_FD_SUPPLIES = Set.of(
            "rope",
            "canvas",
            "straw",
            "flint_knife",
            "iron_knife"
    );

    private ModLootPools() {}

    public static synchronized void ensureScanned() {
        if (scanned) return;
        scanned = true;

        for (Map.Entry<ResourceKey<Item>, Item> entry : ForgeRegistries.ITEMS.getEntries()) {
            ResourceLocation id = entry.getKey().location();
            Item item = entry.getValue();
            if (item == null || item instanceof SpawnEggItem) continue;

            String ns = id.getNamespace().toLowerCase(Locale.ROOT);
            String path = id.getPath().toLowerCase(Locale.ROOT);

            // 1. Trydeas Meleez — холодное оружие ближнего боя
            if (ns.contains("trydea") || ns.contains("meleez")) {
                if (isSafeMeleeWeapon(item, path)) {
                    TRYDEAS_MELEE.add(item);
                }
                continue;
            }

            // 2. Farmer's Delight — готовая еда и базовые припасы
            if ("farmersdelight".equals(ns)) {
                if (ALLOWED_FD_SUPPLIES.contains(path)) {
                    FD_SUPPLIES.add(item);
                } else if (item.isEdible() && !(item instanceof BlockItem) && isGoodFoodPath(path)) {
                    FD_FOOD.add(item);
                }
                continue;
            }

            // 3. Thirst Was Reclaimed — фляги, фильтры, чистая вода
            if (ns.contains("thirst")) {
                if (!(item instanceof BlockItem) && !(item instanceof BucketItem) && isSafeThirstPath(path)) {
                    THIRST_ITEMS.add(item);
                }
                continue;
            }

            // 4. Everything Copper — медные инструменты и медная броня
            if (ns.contains("everythingcopper")) {
                if ((item instanceof TieredItem || item instanceof ArmorItem)
                        && !path.contains("netherite")
                        && !path.contains("diamond")) {
                    COPPER_GEAR.add(item);
                }
                continue;
            }

            // 5. Sophisticated Backpacks — только базовый рюкзак и базовые улучшения
            if ("sophisticatedbackpacks".equals(ns)) {
                if (ALLOWED_BACKPACK_PATHS.contains(path)) {
                    BACKPACK_LOOT.add(item);
                }
                continue;
            }

            // 6. Ad Astra — только сталь, пластины и базовые инструменты (никаких ракет и скафандров)
            if ("ad_astra".equals(ns)) {
                if (ALLOWED_AD_ASTRA_PATHS.contains(path)) {
                    AD_ASTRA_MATERIALS.add(item);
                }
            }
        }

        ApocalypseLootMod.LOGGER.info("Scanned modded loot pools: {}", getDiagnosticsSummary());
    }

    private static boolean isSafeMeleeWeapon(Item item, String path) {
        if (item instanceof BlockItem) return false;
        if (path.contains("icon") || path.contains("debug") || path.contains("creative") || path.contains("logo")) {
            return false;
        }
        if (item instanceof SwordItem || item instanceof AxeItem || item instanceof TieredItem || item instanceof DiggerItem) {
            return true;
        }
        return new ItemStack(item).getMaxStackSize() == 1;
    }

    private static boolean isGoodFoodPath(String path) {
        return !path.contains("raw")
                && !path.contains("dog_food")
                && !path.contains("horse_feed")
                && !path.contains("rotten")
                && !path.contains("minced")
                && !path.contains("dough")
                && !path.contains("wheat");
    }

    private static boolean isSafeThirstPath(String path) {
        if (path.contains("dirty") || path.contains("impure") || path.contains("creative") || path.contains("icon")) {
            return false;
        }
        return path.contains("canteen")
                || path.contains("filter")
                || path.contains("water")
                || path.contains("purif")
                || path.contains("flask")
                || path.contains("bottle")
                || path.contains("terracotta");
    }

    public static ItemStack rollTrydeasMelee(RandomSource random) {
        ensureScanned();
        if (TRYDEAS_MELEE.isEmpty()) return ItemStack.EMPTY;
        return new ItemStack(TRYDEAS_MELEE.get(random.nextInt(TRYDEAS_MELEE.size())), 1);
    }

    public static ItemStack rollFarmersDelight(RandomSource random) {
        ensureScanned();
        boolean rollSupply = !FD_SUPPLIES.isEmpty() && (FD_FOOD.isEmpty() || random.nextFloat() < 0.22F);
        if (rollSupply) {
            Item item = FD_SUPPLIES.get(random.nextInt(FD_SUPPLIES.size()));
            int maxStack = new ItemStack(item).getMaxStackSize();
            int count = maxStack == 1 ? 1 : (1 + random.nextInt(Math.min(3, maxStack)));
            return new ItemStack(item, count);
        }
        if (FD_FOOD.isEmpty()) return ItemStack.EMPTY;
        Item food = FD_FOOD.get(random.nextInt(FD_FOOD.size()));
        int maxStack = new ItemStack(food).getMaxStackSize();
        int count = maxStack < 16 ? 1 : (1 + random.nextInt(3)); // 1-3 для обычной еды, 1 для тарелок/супов
        return new ItemStack(food, Math.min(count, maxStack));
    }

    public static ItemStack rollThirstItem(RandomSource random) {
        ensureScanned();
        if (THIRST_ITEMS.isEmpty()) return ItemStack.EMPTY;
        return new ItemStack(THIRST_ITEMS.get(random.nextInt(THIRST_ITEMS.size())), 1);
    }

    public static ItemStack rollCopperGear(RandomSource random) {
        ensureScanned();
        if (COPPER_GEAR.isEmpty()) return ItemStack.EMPTY;
        return new ItemStack(COPPER_GEAR.get(random.nextInt(COPPER_GEAR.size())), 1);
    }

    public static ItemStack rollBackpackLoot(RandomSource random) {
        ensureScanned();
        if (BACKPACK_LOOT.isEmpty()) return ItemStack.EMPTY;
        return new ItemStack(BACKPACK_LOOT.get(random.nextInt(BACKPACK_LOOT.size())), 1);
    }

    public static ItemStack rollAdAstraMaterial(RandomSource random) {
        ensureScanned();
        if (AD_ASTRA_MATERIALS.isEmpty()) return ItemStack.EMPTY;
        Item item = AD_ASTRA_MATERIALS.get(random.nextInt(AD_ASTRA_MATERIALS.size()));
        int maxStack = new ItemStack(item).getMaxStackSize();
        int count = maxStack == 1 ? 1 : (1 + random.nextInt(3)); // 1-3 слитка/пластины или 1 инструмент
        return new ItemStack(item, Math.min(count, maxStack));
    }

    public static String getDiagnosticsSummary() {
        ensureScanned();
        return TaczLootBridge.getStats()
                + " | Meleez=" + TRYDEAS_MELEE.size()
                + " | FD=" + (FD_FOOD.size() + FD_SUPPLIES.size())
                + " | Thirst=" + THIRST_ITEMS.size()
                + " | Copper=" + COPPER_GEAR.size()
                + " | Backpacks=" + BACKPACK_LOOT.size()
                + " | AdAstra=" + AD_ASTRA_MATERIALS.size();
    }
}
