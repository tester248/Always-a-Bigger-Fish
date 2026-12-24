package cc.cassian.bigger_fish.fabric.network;

import cc.cassian.bigger_fish.BiggerFishMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Version check performed during the configuration phase. Clients must be
 * running the same version of the mod as the server; mismatched clients are
 * disconnected before they join the world.
 */
public final class VersionHandshake {
	private VersionHandshake() {
	}

	public static String getVersion() {
		return FabricLoader.getInstance().getModContainer(BiggerFishMod.MOD_ID)
				.map(container -> container.getMetadata().getVersion().getFriendlyString())
				.orElse("unknown");
	}

	public static Component missingOrOutdatedMessage() {
		return Component.literal("This server requires There's Always a Bigger Fish " + getVersion() + ". Your version is missing or outdated - please update the mod.");
	}

	public static Component mismatchMessage(String clientVersion) {
		return Component.literal("There's Always a Bigger Fish version mismatch. Server: " + getVersion() + ", Client: " + clientVersion + ". Please update the mod.");
	}

	public static void init() {
		PayloadTypeRegistry.clientboundConfiguration().register(VersionRequestPayload.TYPE, VersionRequestPayload.STREAM_CODEC);
		PayloadTypeRegistry.serverboundConfiguration().register(VersionResponsePayload.TYPE, VersionResponsePayload.STREAM_CODEC);
	}

	public static void registerServerHandlers() {
		ServerConfigurationNetworking.registerGlobalReceiver(VersionResponsePayload.TYPE, (payload, context) -> {
			if (!getVersion().equals(payload.version())) {
				context.packetListener().disconnect(mismatchMessage(payload.version()));
			}
		});
		ServerConfigurationConnectionEvents.CONFIGURE.register((listener, server) -> {
			if (ServerConfigurationNetworking.canSend(listener, VersionRequestPayload.TYPE)) {
				ServerConfigurationNetworking.send(listener, new VersionRequestPayload(getVersion()));
			} else {
				listener.disconnect(missingOrOutdatedMessage());
			}
		});
	}

	public record VersionRequestPayload(String version) implements CustomPacketPayload {
		public static final Type<VersionRequestPayload> TYPE = new Type<>(BiggerFishMod.of("version_request"));
		public static final StreamCodec<FriendlyByteBuf, VersionRequestPayload> STREAM_CODEC =
				StreamCodec.composite(ByteBufCodecs.STRING_UTF8, VersionRequestPayload::version, VersionRequestPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public record VersionResponsePayload(String version) implements CustomPacketPayload {
		public static final Type<VersionResponsePayload> TYPE = new Type<>(BiggerFishMod.of("version_response"));
		public static final StreamCodec<FriendlyByteBuf, VersionResponsePayload> STREAM_CODEC =
				StreamCodec.composite(ByteBufCodecs.STRING_UTF8, VersionResponsePayload::version, VersionResponsePayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
