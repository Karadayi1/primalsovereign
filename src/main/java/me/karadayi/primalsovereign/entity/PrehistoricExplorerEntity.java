package me.karadayi.primalsovereign.entity;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.InteractGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.Structure;
import mod.azure.azurelib.animation.dispatch.command.AzCommand;
import mod.azure.azurelib.animation.play_behavior.AzPlayBehaviors;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jetbrains.annotations.Nullable;

/**
 * Village-resident Prehistoric Explorer NPC who sells Explorer Maps leading directly
 * to Apex Boss arenas (starting with {@code primalsovereign:acro_arena}) along with
 * expedition supplies.
 */
public class PrehistoricExplorerEntity extends AbstractVillager {
    public static final TagKey<Structure> ACRO_ARENA_MAP_TAG =
            TagKey.create(Registries.STRUCTURE, new ResourceLocation(Primalsovereign.MODID, "on_acro_explorer_maps"));
    public static final TagKey<Structure> CYCLOPS_ARENA_MAP_TAG =
            TagKey.create(Registries.STRUCTURE, new ResourceLocation(Primalsovereign.MODID, "on_cyclops_explorer_maps"));

    private static final AzCommand CMD_IDLE = AzCommand.create("movement", "idle", AzPlayBehaviors.LOOP);
    private static final AzCommand CMD_WALK = AzCommand.create("movement", "walk", AzPlayBehaviors.LOOP);

    private boolean hasSyncedInitialAnim = false;
    private boolean wasMovingForAnim = false;

    public PrehistoricExplorerEntity(EntityType<? extends AbstractVillager> entityType, Level level) {
        super(entityType, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 24.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.5D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Zombie.class, 8.0F, 0.5D, 0.5D));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Evoker.class, 12.0F, 0.5D, 0.5D));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Vindicator.class, 8.0F, 0.5D, 0.5D));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Pillager.class, 15.0F, 0.5D, 0.5D));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Ravager.class, 12.0F, 0.55D, 0.6D));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, AcrocanthosaurusEntity.class, 24.0F, 0.6D, 0.65D));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, CyclopsUtahraptorEntity.class, 24.0F, 0.6D, 0.65D));
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, UtahraptorMinionEntity.class, 16.0F, 0.6D, 0.65D));
        this.goalSelector.addGoal(2, new LookAtTradingPlayerGoal(this));
        this.goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.35D));
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.35D));
        this.goalSelector.addGoal(9, new InteractGoal(this, Player.class, 3.0F, 1.0F));
        this.goalSelector.addGoal(10, new LookAtPlayerGoal(this, Mob.class, 8.0F));
    }

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(ModItems.PREHISTORIC_EXPLORER_SPAWN_EGG.get())) {
            return InteractionResult.PASS;
        }
        if (this.isAlive() && !this.isTrading() && !this.isBaby()) {
            if (!this.level().isClientSide) {
                if (this.getOffers().isEmpty()) {
                    return InteractionResult.sidedSuccess(false);
                }
                this.setTradingPlayer(player);
                this.openTradingScreen(player, this.getDisplayName(), 1);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    @Override
    protected void updateTrades() {
        MerchantOffers offers = this.getOffers();

        // 1. Primary Trade: Acrocanthosaurus Tracker Map pointing directly to the nearest arena
        if (this.level() instanceof ServerLevel serverLevel) {
            ItemStack acroMap = createAcroTrackerMap(serverLevel, this.blockPosition());
            if (!acroMap.isEmpty()) {
                offers.add(new MerchantOffer(
                        new ItemStack(Items.EMERALD, 10),
                        new ItemStack(Items.COMPASS, 1),
                        acroMap,
                        4,
                        12,
                        0.05F
                ));
            }
            ItemStack cyclopsMap = createCyclopsTrackerMap(serverLevel, this.blockPosition());
            if (!cyclopsMap.isEmpty()) {
                offers.add(new MerchantOffer(
                        new ItemStack(Items.EMERALD, 10),
                        new ItemStack(Items.COMPASS, 1),
                        cyclopsMap,
                        4,
                        12,
                        0.05F
                ));
            }
        }

        // 2. Expedition Supplies & Hunting Prep
        offers.add(new MerchantOffer(
                new ItemStack(Items.EMERALD, 4),
                new ItemStack(Items.COMPASS, 1),
                6,
                4,
                0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemStack(Items.EMERALD, 2),
                new ItemStack(Items.MAP, 1),
                8,
                2,
                0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemStack(Items.EMERALD, 3),
                new ItemStack(Items.COOKED_BEEF, 5),
                8,
                3,
                0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemStack(Items.EMERALD, 6),
                new ItemStack(Items.SHIELD, 1),
                4,
                5,
                0.05F
        ));

        // 3. Field Trophies -> Emeralds
        offers.add(new MerchantOffer(
                new ItemStack(Items.BONE, 12),
                new ItemStack(Items.EMERALD, 1),
                12,
                2,
                0.05F
        ));
        offers.add(new MerchantOffer(
                new ItemStack(Items.LEATHER, 6),
                new ItemStack(Items.EMERALD, 1),
                12,
                2,
                0.05F
        ));
    }

    private static ItemStack createAcroTrackerMap(ServerLevel serverLevel, BlockPos origin) {
        BlockPos targetPos = serverLevel.findNearestMapStructure(ACRO_ARENA_MAP_TAG, origin, 200, true);
        if (targetPos == null) {
            targetPos = serverLevel.findNearestMapStructure(ACRO_ARENA_MAP_TAG, origin, 250, false);
        }
        if (targetPos == null) {
            return ItemStack.EMPTY;
        }

        ItemStack mapStack = MapItem.create(serverLevel, targetPos.getX(), targetPos.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(serverLevel, mapStack);
        MapItemSavedData.addTargetDecoration(mapStack, targetPos, "+", MapDecoration.Type.RED_X);
        mapStack.setHoverName(Component.translatable("filled_map.primalsovereign.acro_arena"));

        CompoundTag displayTag = mapStack.getOrCreateTagElement("display");
        displayTag.putInt("MapColor", 0x9E2B25);
        mapStack.getOrCreateTag().putString("PrimalSovereignMap", "acro_arena");
        return mapStack;
    }

    private static ItemStack createCyclopsTrackerMap(ServerLevel serverLevel, BlockPos origin) {
        BlockPos targetPos = serverLevel.findNearestMapStructure(CYCLOPS_ARENA_MAP_TAG, origin, 200, true);
        if (targetPos == null) {
            targetPos = serverLevel.findNearestMapStructure(CYCLOPS_ARENA_MAP_TAG, origin, 250, false);
        }
        if (targetPos == null) {
            return ItemStack.EMPTY;
        }

        ItemStack mapStack = MapItem.create(serverLevel, targetPos.getX(), targetPos.getZ(), (byte) 2, true, true);
        MapItem.renderBiomePreviewMap(serverLevel, mapStack);
        MapItemSavedData.addTargetDecoration(mapStack, targetPos, "+", MapDecoration.Type.RED_X);
        mapStack.setHoverName(Component.translatable("filled_map.primalsovereign.cyclops_arena"));

        CompoundTag displayTag = mapStack.getOrCreateTagElement("display");
        displayTag.putInt("MapColor", 0x7A241C);
        mapStack.getOrCreateTag().putString("PrimalSovereignMap", "cyclops_arena");
        return mapStack;
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {
        if (offer.shouldRewardExp()) {
            int xp = 3 + this.random.nextInt(4);
            this.level().addFreshEntity(new ExperienceOrb(
                    this.level(), this.getX(), this.getY() + 0.5D, this.getZ(), xp));
        }
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        return null;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return this.isTrading() ? SoundEvents.VILLAGER_TRADE : SoundEvents.VILLAGER_AMBIENT;
    }

    @Nullable
    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Nullable
    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }

    @Override
    protected SoundEvent getTradeUpdatedSound(boolean isYesSound) {
        return isYesSound ? SoundEvents.VILLAGER_YES : SoundEvents.VILLAGER_NO;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_YES;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) {
            boolean moving = this.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4D;
            if (!this.hasSyncedInitialAnim || moving != this.wasMovingForAnim) {
                this.hasSyncedInitialAnim = true;
                this.wasMovingForAnim = moving;
                (moving ? CMD_WALK : CMD_IDLE).sendForEntity(this);
            }
        }
    }
}
