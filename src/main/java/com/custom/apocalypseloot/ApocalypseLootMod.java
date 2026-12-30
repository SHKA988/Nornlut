package com.custom.apocalypseloot;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;

import java.util.List;

@Mod(ApocalypseLootMod.MOD_ID)
public class ApocalypseLootMod {
    public static final String MOD_ID = "apocalypseloot";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MOD_ID);

    public static final RegistryObject<Codec<StructureLootModifier>> STRUCTURE_LOOT =
            LOOT_MODIFIERS.register("structure_loot", () -> StructureLootModifier.CODEC);

    public ApocalypseLootMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        LOOT_MODIFIERS.register(modBus);

        MinecraftForge.EVENT_BUS.register(this);
        LOGGER.info("Apocalypse Structure Loot v1.0.0 initialized.");
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("apocloot")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("info").executes(ctx -> {
                            String summary = ModLootPools.getDiagnosticsSummary();
                            ctx.getSource().sendSuccess(() -> Component.literal(summary), false);
                            return 1;
                        }))
                        .then(Commands.literal("test")
                                .then(Commands.literal("normal").executes(ctx -> runLootTest(ctx.getSource(), false)))
                                .then(Commands.literal("high").executes(ctx -> runLootTest(ctx.getSource(), true)))
                                .executes(ctx -> runLootTest(ctx.getSource(), false))
                        )
        );
    }

    private int runLootTest(net.minecraft.commands.CommandSourceStack source, boolean highTier) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("Команда доступна только игроку."));
            return 0;
        }
        List<ItemStack> rolled = StructureLootModifier.rollExtraLoot(player.getRandom(), highTier);
        if (rolled.isEmpty()) {
            source.sendSuccess(
                    () -> Component.literal("Тест сундука (" + (highTier ? "редкий" : "обычный") + "): доп. модовый лут не выпал (попробуйте ещё раз)."),
                    false
            );
            return 1;
        }
        StringBuilder names = new StringBuilder();
        for (ItemStack stack : rolled) {
            if (!names.isEmpty()) names.append(", ");
            names.append(stack.getHoverName().getString()).append(" x").append(stack.getCount());
            if (!player.getInventory().add(stack.copy())) {
                player.drop(stack.copy(), false);
            }
        }
        source.sendSuccess(
                () -> Component.literal("Тест сундука (" + (highTier ? "редкий" : "обычный") + "): " + names),
                false
        );
        return rolled.size();
    }
}
