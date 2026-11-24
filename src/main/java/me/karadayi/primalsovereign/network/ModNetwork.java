package me.karadayi.primalsovereign.network;

import me.karadayi.primalsovereign.Primalsovereign;
import me.karadayi.primalsovereign.client.cinematic.BossIntroClientController;
import me.karadayi.primalsovereign.client.cinematic.ShieldSlamAnimTracker;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/**
 * Network channel for Primal Sovereign server-to-client cinematic and combat events.
 */
public final class ModNetwork {
    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(Primalsovereign.MODID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int nextPacketId = 0;

    private ModNetwork() {
    }

    public static void register() {
        CHANNEL.messageBuilder(BossIntroPacket.class, nextPacketId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BossIntroPacket::encode)
                .decoder(BossIntroPacket::decode)
                .consumerMainThread(BossIntroPacket::handle)
                .add();
        CHANNEL.messageBuilder(CameraShakePacket.class, nextPacketId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CameraShakePacket::encode)
                .decoder(CameraShakePacket::decode)
                .consumerMainThread(CameraShakePacket::handle)
                .add();
        CHANNEL.messageBuilder(BossPhase2Packet.class, nextPacketId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(BossPhase2Packet::encode)
                .decoder(BossPhase2Packet::decode)
                .consumerMainThread(BossPhase2Packet::handle)
                .add();
        CHANNEL.messageBuilder(ShieldSlamPacket.class, nextPacketId++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ShieldSlamPacket::encode)
                .decoder(ShieldSlamPacket::decode)
                .consumerMainThread(ShieldSlamPacket::handle)
                .add();
    }

    public static void sendShieldSlam(ServerLevel level, int playerEntityId, Vec3 origin) {
        AABB box = new AABB(
                origin.x - 48.0D, origin.y - 48.0D, origin.z - 48.0D,
                origin.x + 48.0D, origin.y + 48.0D, origin.z + 48.0D
        );
        for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new ShieldSlamPacket(playerEntityId));
        }
    }

    public static void sendBossIntro(ServerPlayer player, int bossEntityId, int durationTicks) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new BossIntroPacket(bossEntityId, durationTicks));
    }

    public static void sendBossPhase2(ServerPlayer player, int bossEntityId, int durationTicks) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new BossPhase2Packet(bossEntityId, durationTicks));
    }

    public static void sendCameraShake(ServerLevel level, Vec3 origin, double maxRadius, float baseIntensity, int durationTicks) {
        if (maxRadius <= 0.0D || baseIntensity <= 0.0F) {
            return;
        }
        AABB box = new AABB(
                origin.x - maxRadius, origin.y - maxRadius, origin.z - maxRadius,
                origin.x + maxRadius, origin.y + maxRadius, origin.z + maxRadius
        );
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            double dist = Math.sqrt(player.distanceToSqr(origin));
            if (dist >= maxRadius) {
                continue;
            }
            float falloff = (float) (1.0D - (dist / maxRadius));
            float scaled = baseIntensity * falloff * falloff;
            if (scaled > 0.02F) {
                CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new CameraShakePacket(scaled, durationTicks));
            }
        }
    }

    public record CameraShakePacket(float intensity, int durationTicks) {
        public static void encode(CameraShakePacket msg, FriendlyByteBuf buf) {
            buf.writeFloat(msg.intensity);
            buf.writeVarInt(msg.durationTicks);
        }

        public static CameraShakePacket decode(FriendlyByteBuf buf) {
            return new CameraShakePacket(buf.readFloat(), buf.readVarInt());
        }

        public static void handle(CameraShakePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    BossIntroClientController.addCombatShake(msg.intensity, msg.durationTicks)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record BossIntroPacket(int bossEntityId, int durationTicks) {
        public static void encode(BossIntroPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.bossEntityId);
            buf.writeVarInt(msg.durationTicks);
        }

        public static BossIntroPacket decode(FriendlyByteBuf buf) {
            return new BossIntroPacket(buf.readVarInt(), buf.readVarInt());
        }

        public static void handle(BossIntroPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    BossIntroClientController.startIntro(msg.bossEntityId, msg.durationTicks)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record BossPhase2Packet(int bossEntityId, int durationTicks) {
        public static void encode(BossPhase2Packet msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.bossEntityId);
            buf.writeVarInt(msg.durationTicks);
        }

        public static BossPhase2Packet decode(FriendlyByteBuf buf) {
            return new BossPhase2Packet(buf.readVarInt(), buf.readVarInt());
        }

        public static void handle(BossPhase2Packet msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    BossIntroClientController.startPhase2(msg.bossEntityId, msg.durationTicks)
            ));
            ctx.setPacketHandled(true);
        }
    }

    public record ShieldSlamPacket(int playerEntityId) {
        public static void encode(ShieldSlamPacket msg, FriendlyByteBuf buf) {
            buf.writeVarInt(msg.playerEntityId);
        }

        public static ShieldSlamPacket decode(FriendlyByteBuf buf) {
            return new ShieldSlamPacket(buf.readVarInt());
        }

        public static void handle(ShieldSlamPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
            NetworkEvent.Context ctx = ctxSupplier.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    ShieldSlamAnimTracker.trigger(msg.playerEntityId)
            ));
            ctx.setPacketHandled(true);
        }
    }
}
