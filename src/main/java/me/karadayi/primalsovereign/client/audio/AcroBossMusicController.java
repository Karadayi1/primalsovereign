package me.karadayi.primalsovereign.client.audio;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.AcrocanthosaurusEntity;
import me.karadayi.primalsovereign.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Dynamic client-side boss music controller for {@link AcrocanthosaurusEntity}.
 * <ul>
 *     <li>Mutes vanilla ambient music while an awake Acrocanthosaurus is within range.</li>
 *     <li>Plays Phase 1 theme during Phase 1 combat with smooth fade-in.</li>
 *     <li>Dramatically fades out during Phase 2's eye-shift stance ({@code pose_intimidante})
 *     and launches the Phase 2 theme as soon as {@code rugido_2} / Phase 2 begins.</li>
 *     <li>Smoothly fades out when the boss dies or the player leaves the arena.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class AcroBossMusicController {
    private static final double MUSIC_START_RADIUS = 72.0D;
    private static final double MUSIC_KEEP_RADIUS = 88.0D;

    private static BossMusicTrack currentTrack = null;
    private static int currentPhase = 0; // 0 = none, 1 = phase 1, 2 = phase 2

    private AcroBossMusicController() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) {
            if (mc.level == null && currentTrack != null) {
                currentTrack.stopImmediately();
                currentTrack = null;
                currentPhase = 0;
            }
            return;
        }

        double searchRadius = (currentPhase != 0) ? MUSIC_KEEP_RADIUS : MUSIC_START_RADIUS;
        AABB box = mc.player.getBoundingBox().inflate(searchRadius);
        List<AcrocanthosaurusEntity> bosses = mc.level.getEntitiesOfClass(
                AcrocanthosaurusEntity.class,
                box,
                b -> b.isAlive() && !b.isSleeping()
        );

        if (bosses.isEmpty()) {
            fadeOutCurrent();
            return;
        }

        // Pick closest active Acrocanthosaurus
        AcrocanthosaurusEntity boss = bosses.get(0);
        double bestDistSq = mc.player.distanceToSqr(boss);
        for (int i = 1; i < bosses.size(); i++) {
            double dSq = mc.player.distanceToSqr(bosses.get(i));
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                boss = bosses.get(i);
            }
        }

        // Suppress vanilla background music while fighting the boss
        mc.getMusicManager().stopPlaying();

        String action = boss.getCurrentAction();
        // Dramatic silence beat during Phase 2 eye-shift close-up before Phase 2 music explodes on rugido_2
        if ("pose_intimidante".equals(action)) {
            fadeOutCurrentFast();
            return;
        }

        int desiredPhase = boss.isPhase2() ? 2 : 1;

        if (currentTrack != null && (currentTrack.isStopped() || !mc.getSoundManager().isActive(currentTrack))) {
            currentTrack = null;
            currentPhase = 0;
        }

        if (currentPhase != desiredPhase) {
            if (currentTrack != null) {
                currentTrack.fadeOut(0.08F);
            }
            SoundEvent sound = (desiredPhase == 2)
                    ? ModSounds.MUSIC_ACRO_PHASE2.get()
                    : ModSounds.MUSIC_ACRO_PHASE1.get();
            currentTrack = new BossMusicTrack(sound, desiredPhase == 2 ? 0.08F : 0.035F);
            currentPhase = desiredPhase;
            mc.getSoundManager().play(currentTrack);
        }
    }

    private static void fadeOutCurrent() {
        if (currentTrack != null) {
            currentTrack.fadeOut(0.025F);
            currentTrack = null;
        }
        currentPhase = 0;
    }

    private static void fadeOutCurrentFast() {
        if (currentTrack != null) {
            currentTrack.fadeOut(0.08F);
            currentTrack = null;
        }
        currentPhase = 0;
    }

    private static final class BossMusicTrack extends AbstractTickableSoundInstance {
        private final float fadeInRate;
        private float fadeOutRate = 0.0F;
        private boolean fadingOut = false;

        BossMusicTrack(SoundEvent sound, float fadeInRate) {
            super(sound, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.fadeInRate = fadeInRate;
            this.looping = true;
            this.delay = 0;
            this.volume = 0.02F;
            this.pitch = 1.0F;
            this.attenuation = Attenuation.NONE;
            this.relative = true;
        }

        void fadeOut(float rate) {
            this.fadingOut = true;
            this.fadeOutRate = Math.max(this.fadeOutRate, rate);
        }

        void stopImmediately() {
            this.stop();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (this.fadingOut) {
                this.volume -= this.fadeOutRate;
                if (this.volume <= 0.01F) {
                    this.volume = 0.0F;
                    this.stop();
                }
            } else if (this.volume < 1.0F) {
                this.volume = Math.min(1.0F, this.volume + this.fadeInRate);
            }
        }
    }
}
