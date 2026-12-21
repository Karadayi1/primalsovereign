package me.karadayi.primalsovereign;

import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.config.ModConfigEvent;

/**
 * Common configuration for Primal Sovereign.
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class Config {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.DoubleValue ACRO_MAX_HEALTH;
    public static final ForgeConfigSpec.DoubleValue ACRO_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.DoubleValue CYCLOPS_MAX_HEALTH;
    public static final ForgeConfigSpec.DoubleValue CYCLOPS_DAMAGE_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue ENABLE_MULTIPLAYER_SCALING;
    public static final ForgeConfigSpec.DoubleValue MULTIPLAYER_HEALTH_BONUS_PER_PLAYER;

    public static final ForgeConfigSpec.BooleanValue ENABLE_BOSS_CINEMATICS;
    public static final ForgeConfigSpec.BooleanValue ENABLE_TERRAIN_CRACKING;
    public static final ForgeConfigSpec.BooleanValue ENABLE_TERRITORY_MOB_SUPPRESSION;

    static {
        BUILDER.push("acrocanthosaurus");

        ACRO_MAX_HEALTH = BUILDER
                .comment("Base maximum health of the Acrocanthosaurus boss (default: 960.0).")
                .defineInRange("maxHealth", 960.0D, 100.0D, 10000.0D);

        ACRO_DAMAGE_MULTIPLIER = BUILDER
                .comment("Global multiplier applied to all Acrocanthosaurus melee, AoE, crushing-floor, and boulder damage.")
                .defineInRange("damageMultiplier", 1.0D, 0.1D, 5.0D);

        ENABLE_MULTIPLAYER_SCALING = BUILDER
                .comment("Whether the Acrocanthosaurus scales its max health based on nearby survival/adventure players when combat begins.")
                .define("enableMultiplayerScaling", true);

        MULTIPLAYER_HEALTH_BONUS_PER_PLAYER = BUILDER
                .comment("Additional HP fraction added per extra player nearby when multiplayer scaling is enabled (0.45 = +45% per extra player).")
                .defineInRange("multiplayerHealthBonusPerPlayer", 0.45D, 0.0D, 2.0D);

        BUILDER.pop();

        BUILDER.push("cyclops_utahraptor");

        CYCLOPS_MAX_HEALTH = BUILDER
                .comment("Base maximum health of the Cyclops Utahraptor boss (default: 620.0).")
                .defineInRange("maxHealth", 620.0D, 100.0D, 10000.0D);

        CYCLOPS_DAMAGE_MULTIPLIER = BUILDER
                .comment("Global multiplier applied to all Cyclops Utahraptor melee, pounce, and combo damage.")
                .defineInRange("damageMultiplier", 1.0D, 0.1D, 5.0D);

        BUILDER.pop();

        BUILDER.push("visuals_and_world");

        ENABLE_BOSS_CINEMATICS = BUILDER
                .comment("Plays camera cutscenes for Acrocanthosaurus and Cyclops Utahraptor intros and Phase 2 transitions.")
                .define("enableBossCinematics", true);

        ENABLE_TERRAIN_CRACKING = BUILDER
                .comment("Temporarily cracks ground blocks and spawns rising shockwave blocks during heavy boss impacts.")
                .define("enableTerrainCracking", true);

        ENABLE_TERRITORY_MOB_SUPPRESSION = BUILDER
                .comment("Prevents natural hostile/passive mob spawns within 92 blocks of an alive Acrocanthosaurus or Cyclops Utahraptor.")
                .define("enableTerritoryMobSuppression", true);

        BUILDER.pop();
    }

    static final ForgeConfigSpec SPEC = BUILDER.build();

    public static double acroMaxHealth = 960.0D;
    public static double acroDamageMultiplier = 1.0D;
    public static double cyclopsMaxHealth = 620.0D;
    public static double cyclopsDamageMultiplier = 1.0D;
    public static boolean enableMultiplayerScaling = true;
    public static double multiplayerHealthBonusPerPlayer = 0.45D;

    public static boolean enableBossCinematics = true;
    public static boolean enableTerrainCracking = true;
    public static boolean enableTerritoryMobSuppression = true;

    @SubscribeEvent
    static void onLoad(final ModConfigEvent event) {
        if (event.getConfig().getSpec() != SPEC) {
            return;
        }
        acroMaxHealth = ACRO_MAX_HEALTH.get();
        acroDamageMultiplier = ACRO_DAMAGE_MULTIPLIER.get();
        cyclopsMaxHealth = CYCLOPS_MAX_HEALTH.get();
        cyclopsDamageMultiplier = CYCLOPS_DAMAGE_MULTIPLIER.get();
        enableMultiplayerScaling = ENABLE_MULTIPLAYER_SCALING.get();
        multiplayerHealthBonusPerPlayer = MULTIPLAYER_HEALTH_BONUS_PER_PLAYER.get();
        enableBossCinematics = ENABLE_BOSS_CINEMATICS.get();
        enableTerrainCracking = ENABLE_TERRAIN_CRACKING.get();
        enableTerritoryMobSuppression = ENABLE_TERRITORY_MOB_SUPPRESSION.get();
    }
}
