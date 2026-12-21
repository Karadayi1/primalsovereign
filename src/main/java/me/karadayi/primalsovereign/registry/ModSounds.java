package me.karadayi.primalsovereign.registry;

import me.karadayi.primalsovereign.Primalsovereign;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Primalsovereign.MODID);

    public static final RegistryObject<SoundEvent> ACRO_STEP = register("acro_step");
    public static final RegistryObject<SoundEvent> ACRO_BITE = register("acro_bite");
    public static final RegistryObject<SoundEvent> ACRO_LUNGE_BITE = register("acro_lunge_bite");
    public static final RegistryObject<SoundEvent> ACRO_TAIL_WHIP = register("acro_tail_whip");
    public static final RegistryObject<SoundEvent> ACRO_SLAM = register("acro_slam");
    public static final RegistryObject<SoundEvent> ACRO_ROAR = register("acro_roar");
    public static final RegistryObject<SoundEvent> ACRO_ROAR_THREAT = register("acro_roar_threat");
    public static final RegistryObject<SoundEvent> ACRO_INTIMIDATE = register("acro_intimidate");
    public static final RegistryObject<SoundEvent> ACRO_ROAR_PHASE2 = register("acro_roar_phase2");
    public static final RegistryObject<SoundEvent> ACRO_AMBIENT = register("acro_ambient");
    public static final RegistryObject<SoundEvent> ACRO_ATTACK_GROWL = register("acro_attack_growl");
    public static final RegistryObject<SoundEvent> ACRO_HURT = register("acro_hurt");
    public static final RegistryObject<SoundEvent> ACRO_STUN = register("acro_stun");
    public static final RegistryObject<SoundEvent> ACRO_DEATH = register("acro_death");

    public static final RegistryObject<SoundEvent> CYCLOPS_ROAR = register("cyclops_roar");
    public static final RegistryObject<SoundEvent> CYCLOPS_ROAR_PERCH = register("cyclops_roar_perch");
    public static final RegistryObject<SoundEvent> CYCLOPS_ROAR_CHALLENGE = register("cyclops_roar_challenge");
    public static final RegistryObject<SoundEvent> CYCLOPS_PACK_CALL = register("cyclops_pack_call");
    public static final RegistryObject<SoundEvent> CYCLOPS_AMBIENT = register("cyclops_ambient");
    public static final RegistryObject<SoundEvent> CYCLOPS_HURT = register("cyclops_hurt");
    public static final RegistryObject<SoundEvent> CYCLOPS_DEATH = register("cyclops_death");
    public static final RegistryObject<SoundEvent> CYCLOPS_CLAW_SLASH = register("cyclops_claw_slash");
    public static final RegistryObject<SoundEvent> CYCLOPS_BITE = register("cyclops_bite");
    public static final RegistryObject<SoundEvent> CYCLOPS_KICK = register("cyclops_kick");
    public static final RegistryObject<SoundEvent> CYCLOPS_TAIL_WHIP = register("cyclops_tail_whip");
    public static final RegistryObject<SoundEvent> CYCLOPS_STEP = register("cyclops_step");

    public static final RegistryObject<SoundEvent> MUSIC_ACRO_PHASE1 = register("music_acro_phase1");
    public static final RegistryObject<SoundEvent> MUSIC_ACRO_PHASE2 = register("music_acro_phase2");

    public static final RegistryObject<SoundEvent> MUSIC_CYCLOPS_PHASE1 = register("music_cyclops_phase1");
    public static final RegistryObject<SoundEvent> MUSIC_CYCLOPS_PHASE2 = register("music_cyclops_phase2");

    private ModSounds() {
    }

    private static RegistryObject<SoundEvent> register(String name) {
        ResourceLocation id = new ResourceLocation(Primalsovereign.MODID, name);
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }

    public static void register(IEventBus eventBus) {
        SOUND_EVENTS.register(eventBus);
    }
}
