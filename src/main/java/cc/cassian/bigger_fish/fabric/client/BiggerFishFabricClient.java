package cc.cassian.bigger_fish.fabric.client;

//? if fabric {
import cc.cassian.bigger_fish.client.BiggerFishModClient;
import cc.cassian.bigger_fish.client.renderer.FishContainerRenderer;
import cc.cassian.bigger_fish.client.renderer.GrapplingHookRenderer;
import cc.cassian.bigger_fish.fabric.network.VersionHandshake;
import cc.cassian.bigger_fish.registry.BiggerFishBlockEntityTypes;
import cc.cassian.bigger_fish.registry.BiggerFishComponentTypes;
import cc.cassian.bigger_fish.registry.BiggerFishEntityTypes;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.fabricmc.fabric.api.item.v1.ItemComponentTooltipProviderRegistry;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;

public final class BiggerFishFabricClient implements ClientModInitializer {
//    public static final LayeredDraw.Layer LAYER = new MinigameLayer();

    @Override
    public void onInitializeClient() {

        // This entrypoint is suitable for setting up client-specific logic, such as rendering.
//        HudLayerRegistrationCallback.EVENT.register(layeredDrawerWrapper -> {
//            layeredDrawerWrapper.addLayer(IdentifiedLayer.of(BiggerFishMod.of("minigame"), LAYER));
//        });

        EntityRenderers.register(BiggerFishEntityTypes.LEECH, ThrownItemRenderer::new);
        EntityRenderers.register(BiggerFishEntityTypes.GRAPPLING_HOOK, GrapplingHookRenderer::new);
        BlockEntityRenderers.register(BiggerFishBlockEntityTypes.FISH_TRAP_BLOCK_ENTITY, FishContainerRenderer::new);
        ItemTooltipCallback.EVENT.register(BiggerFishModClient::addTooltips);
        ClientTooltipComponentCallback.EVENT.register(BiggerFishModClient::getClientBaitedRodTooltip);
        ClientConfigurationNetworking.registerGlobalReceiver(VersionHandshake.VersionRequestPayload.TYPE, (payload, context) ->
                ClientConfigurationNetworking.send(new VersionHandshake.VersionResponsePayload(VersionHandshake.getVersion())));
    }
}
//?}