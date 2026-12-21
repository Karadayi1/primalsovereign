package me.karadayi.primalsovereign.command;

import com.mojang.brigadier.CommandDispatcher;
import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.world.AcroArenaBuilder;
import me.karadayi.primalsovereign.world.CyclopsArenaBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Registers /primalsovereign commands, including instant Acrocanthosaurus boss arena generation.
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ModCommands {
    private ModCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal(Primalsovereign.MODID)
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("arena")
                                .executes(ctx -> generateArena(ctx.getSource(), true))
                                .then(Commands.literal("empty")
                                        .executes(ctx -> generateArena(ctx.getSource(), false))))
                        .then(Commands.literal("cyclops_arena")
                                .executes(ctx -> generateCyclopsArena(ctx.getSource())))
        );
    }

    private static int generateCyclopsArena(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        Direction lookDir = Direction.SOUTH;
        BlockPos origin = BlockPos.containing(source.getPosition());

        if (source.getEntity() instanceof ServerPlayer player) {
            lookDir = player.getDirection();
            origin = player.blockPosition();
        }

        // Place arena center ahead so the player stands right outside the gatehouse looking inside
        BlockPos center = origin.relative(lookDir, CyclopsArenaBuilder.ARENA_RADIUS);
        Direction entranceDir = lookDir.getOpposite();

        CyclopsArenaBuilder.buildArena(level, center, entranceDir);

        source.sendSuccess(
                () -> Component.translatable("command.primalsovereign.cyclops_arena.built", center.getX(), center.getY(), center.getZ()),
                true
        );
        return 1;
    }

    private static int generateArena(CommandSourceStack source, boolean spawnBoss) {
        ServerLevel level = source.getLevel();
        Direction lookDir = Direction.SOUTH;
        BlockPos origin = BlockPos.containing(source.getPosition());

        if (source.getEntity() instanceof ServerPlayer player) {
            lookDir = player.getDirection();
            origin = player.blockPosition();
        }

        // Place arena center 26 blocks ahead so the player stands right at the entrance
        BlockPos center = origin.relative(lookDir, AcroArenaBuilder.ARENA_RADIUS);
        Direction entranceDir = lookDir.getOpposite();

        AcroArenaBuilder.buildArena(level, center, entranceDir, spawnBoss);

        String translationKey = spawnBoss
                ? "command.primalsovereign.arena.built"
                : "command.primalsovereign.arena.built_empty";
        source.sendSuccess(
                () -> Component.translatable(translationKey, center.getX(), center.getY(), center.getZ()),
                true
        );
        return 1;
    }
}
