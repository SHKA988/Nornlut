package com.custom.apocalypseloot;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Рефлексивный мост к TaCZ 1.2.0-hotfix2 для генерации патронов, обвесов и оружия в сундуках.
 * Не требует JAR-файла TaCZ при сборке на GitHub.
 */
public final class TaczLootBridge {
    private static boolean initialized = false;
    private static boolean available = false;

    private static Method mGetAllCommonGunIndex;
    private static Method mGetCommonGunIndex;
    private static Method mGetCommonAmmoIndex;
    private static Method mGetAllCommonAttachmentIndex;

    private static Method mGunBuilderCreate;
    private static Method mGunBuilderSetId;
    private static Method mGunBuilderSetCount;
    private static Method mGunBuilderSetAmmoCount;
    private static Method mGunBuilderSetFireMode;
    private static Method mGunBuilderSetAmmoInBarrel;
    private static Method mGunBuilderBuild;

    private static Method mAmmoBuilderCreate;
    private static Method mAmmoBuilderSetId;
    private static Method mAmmoBuilderSetCount;
    private static Method mAmmoBuilderBuild;

    private static Method mAttachBuilderCreate;
    private static Method mAttachBuilderSetId;
    private static Method mAttachBuilderSetCount;
    private static Method mAttachBuilderBuild;

    private static Method mIndexGetType;
    private static Method mIndexGetGunData;
    private static Method mIndexGetBulletData;
    private static Method mAmmoIndexGetStackSize;

    private static Method mGunDataGetAmmoId;
    private static Method mGunDataGetAmmoAmount;
    private static Method mGunDataGetBolt;
    private static Method mGunDataGetFireModeSet;
    private static Method mGunDataGetReloadData;

    private static Method mReloadDataGetType;
    private static Method mBulletDataGetExplosionData;
    private static Method mExplosionDataIsExplode;

    private static List<ResourceLocation> ammoPool = null;
    private static List<ResourceLocation> attachmentPool = null;
    private static List<ResourceLocation> lightGunPool = null; // pistol, smg, shotgun
    private static List<ResourceLocation> highGunPool = null;  // pistol, smg, shotgun, rifle

    private TaczLootBridge() {}

    public static synchronized boolean isAvailable() {
        if (initialized) {
            return available;
        }
        initialized = true;
        if (!ModList.get().isLoaded("tacz")) {
            available = false;
            return false;
        }
        try {
            Class<?> timelessApi = Class.forName("com.tacz.guns.api.TimelessAPI");
            mGetAllCommonGunIndex = timelessApi.getMethod("getAllCommonGunIndex");
            mGetCommonGunIndex = timelessApi.getMethod("getCommonGunIndex", ResourceLocation.class);
            mGetCommonAmmoIndex = timelessApi.getMethod("getCommonAmmoIndex", ResourceLocation.class);
            mGetAllCommonAttachmentIndex = timelessApi.getMethod("getAllCommonAttachmentIndex");

            Class<?> fireModeCls = Class.forName("com.tacz.guns.api.item.gun.FireMode");
            Class<?> gunBuilder = Class.forName("com.tacz.guns.api.item.builder.GunItemBuilder");
            mGunBuilderCreate = gunBuilder.getMethod("create");
            mGunBuilderSetId = gunBuilder.getMethod("setId", ResourceLocation.class);
            mGunBuilderSetCount = gunBuilder.getMethod("setCount", int.class);
            mGunBuilderSetAmmoCount = gunBuilder.getMethod("setAmmoCount", int.class);
            mGunBuilderSetFireMode = gunBuilder.getMethod("setFireMode", fireModeCls);
            mGunBuilderSetAmmoInBarrel = gunBuilder.getMethod("setAmmoInBarrel", boolean.class);
            mGunBuilderBuild = gunBuilder.getMethod("build");

            Class<?> ammoBuilder = Class.forName("com.tacz.guns.api.item.builder.AmmoItemBuilder");
            mAmmoBuilderCreate = ammoBuilder.getMethod("create");
            mAmmoBuilderSetId = ammoBuilder.getMethod("setId", ResourceLocation.class);
            mAmmoBuilderSetCount = ammoBuilder.getMethod("setCount", int.class);
            mAmmoBuilderBuild = ammoBuilder.getMethod("build");

            Class<?> attachBuilder = Class.forName("com.tacz.guns.api.item.builder.AttachmentItemBuilder");
            mAttachBuilderCreate = attachBuilder.getMethod("create");
            mAttachBuilderSetId = attachBuilder.getMethod("setId", ResourceLocation.class);
            mAttachBuilderSetCount = attachBuilder.getMethod("setCount", int.class);
            mAttachBuilderBuild = attachBuilder.getMethod("build");

            Class<?> commonGunIndex = Class.forName("com.tacz.guns.resource.index.CommonGunIndex");
            mIndexGetType = commonGunIndex.getMethod("getType");
            mIndexGetGunData = commonGunIndex.getMethod("getGunData");
            mIndexGetBulletData = commonGunIndex.getMethod("getBulletData");

            Class<?> commonAmmoIndex = Class.forName("com.tacz.guns.resource.index.CommonAmmoIndex");
            mAmmoIndexGetStackSize = commonAmmoIndex.getMethod("getStackSize");

            Class<?> gunData = Class.forName("com.tacz.guns.resource.pojo.data.gun.GunData");
            mGunDataGetAmmoId = gunData.getMethod("getAmmoId");
            mGunDataGetAmmoAmount = gunData.getMethod("getAmmoAmount");
            mGunDataGetBolt = gunData.getMethod("getBolt");
            mGunDataGetFireModeSet = gunData.getMethod("getFireModeSet");
            mGunDataGetReloadData = gunData.getMethod("getReloadData");

            Class<?> reloadData = Class.forName("com.tacz.guns.resource.pojo.data.gun.GunReloadData");
            mReloadDataGetType = reloadData.getMethod("getType");

            Class<?> bulletData = Class.forName("com.tacz.guns.resource.pojo.data.gun.BulletData");
            mBulletDataGetExplosionData = bulletData.getMethod("getExplosionData");

            Class<?> explosionData = Class.forName("com.tacz.guns.resource.pojo.data.gun.ExplosionData");
            mExplosionDataIsExplode = explosionData.getMethod("isExplode");

            available = true;
            ApocalypseLootMod.LOGGER.info("TaCZ API hooked for Apocalypse Structure Loot.");
        } catch (Throwable t) {
            available = false;
            ApocalypseLootMod.LOGGER.error("Failed to hook TaCZ API", t);
        }
        return available;
    }

    private static synchronized void ensurePoolsBuilt() {
        if (!isAvailable()) return;
        if (ammoPool != null && !ammoPool.isEmpty()) return;

        Set<ResourceLocation> ammos = new LinkedHashSet<>();
        List<ResourceLocation> lightGuns = new ArrayList<>();
        List<ResourceLocation> highGuns = new ArrayList<>();
        List<ResourceLocation> attachments = new ArrayList<>();

        try {
            @SuppressWarnings("unchecked")
            Set<Map.Entry<ResourceLocation, Object>> gunEntries =
                    (Set<Map.Entry<ResourceLocation, Object>>) mGetAllCommonGunIndex.invoke(null);

            for (Map.Entry<ResourceLocation, Object> entry : gunEntries) {
                ResourceLocation id = entry.getKey();
                Object index = entry.getValue();
                String type = String.valueOf(mIndexGetType.invoke(index)).toLowerCase(Locale.ROOT);
                Object gunData = mIndexGetGunData.invoke(index);
                Object bulletData = mIndexGetBulletData.invoke(index);
                if (gunData == null || bulletData == null) continue;

                // Исключаем гранатомёты и взрывные стволы
                if ("rpg".equals(type)) continue;
                Object explosionData = mBulletDataGetExplosionData.invoke(bulletData);
                if (explosionData != null && (boolean) mExplosionDataIsExplode.invoke(explosionData)) continue;

                // Исключаем пулемёты с питанием напрямую из инвентаря (minigun)
                Object reloadData = mGunDataGetReloadData.invoke(gunData);
                if (reloadData != null) {
                    Object feedType = mReloadDataGetType.invoke(reloadData);
                    if (feedType != null && "INVENTORY".equals(feedType.toString())) continue;
                }

                // Собираем кинетические калибры патронов
                ResourceLocation ammoId = (ResourceLocation) mGunDataGetAmmoId.invoke(gunData);
                if (ammoId != null) {
                    String apath = ammoId.getPath().toLowerCase(Locale.ROOT);
                    if (!apath.contains("rpg") && !apath.contains("40mm") && !apath.contains("rocket")) {
                        ammos.add(ammoId);
                    }
                }

                if ("pistol".equals(type) || "smg".equals(type) || "shotgun".equals(type)) {
                    lightGuns.add(id);
                    highGuns.add(id);
                } else if ("rifle".equals(type)) {
                    highGuns.add(id);
                }
            }

            @SuppressWarnings("unchecked")
            Set<Map.Entry<ResourceLocation, Object>> attachEntries =
                    (Set<Map.Entry<ResourceLocation, Object>>) mGetAllCommonAttachmentIndex.invoke(null);

            for (Map.Entry<ResourceLocation, Object> entry : attachEntries) {
                ResourceLocation id = entry.getKey();
                String path = id.getPath().toLowerCase(Locale.ROOT);
                // Исключаем встроенные (oem_) и взрывные модификаторы патронов
                if (path.startsWith("oem_")
                        || path.contains("ammo_mod_he")
                        || path.contains("virtual")
                        || path.contains("empty")) {
                    continue;
                }
                attachments.add(id);
            }
        } catch (Throwable t) {
            ApocalypseLootMod.LOGGER.error("Failed to build TaCZ loot pools", t);
        }

        if (!ammos.isEmpty()) {
            ammoPool = new ArrayList<>(ammos);
            lightGunPool = lightGuns;
            highGunPool = highGuns;
            attachmentPool = attachments;
        }
    }

    public static ItemStack rollRandomAmmo(RandomSource random, boolean highTier) {
        ensurePoolsBuilt();
        if (ammoPool == null || ammoPool.isEmpty()) return ItemStack.EMPTY;

        ResourceLocation ammoId = ammoPool.get(random.nextInt(ammoPool.size()));
        int stackSize = getAmmoStackSize(ammoId);

        int count;
        if (stackSize >= 50) {
            count = (highTier ? 10 : 6) + random.nextInt(highTier ? 11 : 13); // 6-18 (normal) / 10-20 (high)
        } else if (stackSize >= 36) {
            count = (highTier ? 6 : 4) + random.nextInt(highTier ? 9 : 9);   // 4-12 (normal) / 6-14 (high)
        } else {
            count = (highTier ? 4 : 3) + random.nextInt(highTier ? 5 : 4);   // 3-6 (normal) / 4-8 (high)
        }
        count = Math.min(count, stackSize);

        try {
            Object builder = mAmmoBuilderCreate.invoke(null);
            mAmmoBuilderSetId.invoke(builder, ammoId);
            mAmmoBuilderSetCount.invoke(builder, count);
            return (ItemStack) mAmmoBuilderBuild.invoke(builder);
        } catch (Throwable t) {
            return ItemStack.EMPTY;
        }
    }

    public static ItemStack rollRandomAttachment(RandomSource random) {
        ensurePoolsBuilt();
        if (attachmentPool == null || attachmentPool.isEmpty()) return ItemStack.EMPTY;

        ResourceLocation id = attachmentPool.get(random.nextInt(attachmentPool.size()));
        try {
            Object builder = mAttachBuilderCreate.invoke(null);
            mAttachBuilderSetId.invoke(builder, id);
            mAttachBuilderSetCount.invoke(builder, 1);
            return (ItemStack) mAttachBuilderBuild.invoke(builder);
        } catch (Throwable t) {
            return ItemStack.EMPTY;
        }
    }

    public static ItemStack rollRandomGun(RandomSource random, boolean highTier) {
        ensurePoolsBuilt();
        List<ResourceLocation> pool = highTier ? highGunPool : lightGunPool;
        if (pool == null || pool.isEmpty()) return ItemStack.EMPTY;

        ResourceLocation gunId = pool.get(random.nextInt(pool.size()));
        try {
            Optional<?> opt = (Optional<?>) mGetCommonGunIndex.invoke(null, gunId);
            if (opt.isEmpty()) return ItemStack.EMPTY;

            Object gunData = mIndexGetGunData.invoke(opt.get());
            int maxAmmo = Math.max(1, (int) mGunDataGetAmmoAmount.invoke(gunData));
            // Найденное в сундуке оружие заряжено частично (20%-65% магазина)
            int partialAmmo = Math.max(1, Math.round(maxAmmo * (0.20F + random.nextFloat() * 0.45F)));

            List<?> modes = (List<?>) mGunDataGetFireModeSet.invoke(gunData);
            Object mode = (modes != null && !modes.isEmpty()) ? modes.get(0) : null;
            Object bolt = mGunDataGetBolt.invoke(gunData);
            boolean needsBarrel = bolt != null && !"OPEN_BOLT".equals(bolt.toString());

            Object builder = mGunBuilderCreate.invoke(null);
            mGunBuilderSetId.invoke(builder, gunId);
            mGunBuilderSetCount.invoke(builder, 1);
            mGunBuilderSetAmmoCount.invoke(builder, partialAmmo);
            if (mode != null) {
                mGunBuilderSetFireMode.invoke(builder, mode);
            }
            mGunBuilderSetAmmoInBarrel.invoke(builder, needsBarrel);
            return (ItemStack) mGunBuilderBuild.invoke(builder);
        } catch (Throwable t) {
            return ItemStack.EMPTY;
        }
    }

    private static int getAmmoStackSize(ResourceLocation ammoId) {
        try {
            Optional<?> opt = (Optional<?>) mGetCommonAmmoIndex.invoke(null, ammoId);
            if (opt.isPresent()) {
                return Math.max(1, (int) mAmmoIndexGetStackSize.invoke(opt.get()));
            }
        } catch (Throwable ignored) {}
        return 60;
    }

    public static String getStats() {
        ensurePoolsBuilt();
        int a = ammoPool == null ? 0 : ammoPool.size();
        int att = attachmentPool == null ? 0 : attachmentPool.size();
        int lg = lightGunPool == null ? 0 : lightGunPool.size();
        int hg = highGunPool == null ? 0 : highGunPool.size();
        return "TaCZ(патроны=" + a + ", обвесы=" + att + ", стволы=" + lg + "/" + hg + ")";
    }
}
