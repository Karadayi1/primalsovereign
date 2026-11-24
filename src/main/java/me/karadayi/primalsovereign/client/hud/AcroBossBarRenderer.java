package me.karadayi.primalsovereign.client.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.entity.AcrocanthosaurusEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * Renders the custom prehistoric bone & skull pixel-art boss health bar for {@link AcrocanthosaurusEntity},
 * dynamically shifting from Phase 1 (amber skull eye, weathered crimson) to Phase 2 (cracked bone, crimson eye, fury fill).
 */
@Mod.EventBusSubscriber(modid = Primalsovereign.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class AcroBossBarRenderer {
    private static final ResourceLocation BOSSBAR_TEX =
            new ResourceLocation(Primalsovereign.MODID, "textures/gui/acro_bossbar.png");
    private static final int TEX_W = 256;
    private static final int TEX_H = 160;
    private static final int FRAME_W = 248;
    private static final int FRAME_H = 34;
    private static final int TROUGH_X = 19;
    private static final int TROUGH_Y = 9;
    private static final int FILL_W = 210;
    private static final int FILL_H = 15;

    private AcroBossBarRenderer() {
    }

    @SubscribeEvent
    public static void onRenderBossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        LerpingBossEvent bossEvent = event.getBossEvent();
        String barName = bossEvent.getName().getString();

        List<AcrocanthosaurusEntity> nearby = mc.level.getEntitiesOfClass(
                AcrocanthosaurusEntity.class,
                mc.player.getBoundingBox().inflate(96.0D),
                AcrocanthosaurusEntity::isAlive
        );
        if (nearby.isEmpty()) {
            return;
        }

        AcrocanthosaurusEntity matched = null;
        for (AcrocanthosaurusEntity boss : nearby) {
            if (boss.getDisplayName().getString().equals(barName)) {
                matched = boss;
                break;
            }
        }
        if (matched == null && !barName.toLowerCase().contains("acrocanthosaurus")) {
            return;
        }

        event.setCanceled(true);
        event.setIncrement(46);

        boolean phase2 = (matched != null && matched.isPhase2())
                || bossEvent.getColor() == BossEvent.BossBarColor.PURPLE;

        GuiGraphics gui = event.getGuiGraphics();
        int screenW = event.getWindow().getGuiScaledWidth();
        int barX = (screenW - FRAME_W) / 2;
        int titleY = event.getY();
        int barY = titleY + 8;

        // 1. Dark recessed empty health trough behind the fill
        gui.fill(barX + TROUGH_X, barY + TROUGH_Y, barX + TROUGH_X + FILL_W, barY + TROUGH_Y + FILL_H, 0xFF141414);

        RenderSystem.enableBlend();
        // 2. Scaled organic health fill (Phase 1 forest green / Phase 2 fiery red-orange)
        float progress = Mth.clamp(bossEvent.getProgress(), 0.0F, 1.0F);
        int currentFillW = Math.round(FILL_W * progress);
        if (currentFillW > 0) {
            int fillV = phase2 ? 96 : 76;
            gui.blit(BOSSBAR_TEX, barX + TROUGH_X, barY + TROUGH_Y, 0, fillV, currentFillW, FILL_H, TEX_W, TEX_H);
        }

        // 3. Traced fossil bone & vine frame overlay ON TOP so vines/thorns overlap the health fill cleanly
        int frameV = phase2 ? 38 : 0;
        gui.blit(BOSSBAR_TEX, barX, barY, 0, frameV, FRAME_W, FRAME_H, TEX_W, TEX_H);
        RenderSystem.disableBlend();

        // 4. Centered boss title directly above the bone bar
        Font font = mc.font;
        Component displayTitle = Component.translatable(
                phase2 ? "bossbar.primalsovereign.acrocanthosaurus.phase2" : "bossbar.primalsovereign.acrocanthosaurus"
        );
        int titleColor = phase2 ? 0xFFFF5238 : 0xFFEAD9A8;
        int titleW = font.width(displayTitle);
        gui.drawString(font, displayTitle, (screenW - titleW) / 2, titleY, titleColor, true);
    }
}
