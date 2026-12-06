package com.roll_54.roll_mod_client;

import com.roll_54.roll_mod.compat.argicraft.CrossBreedOdds;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import com.agricraft.agricraft.client.gui.MagnifyingGlassOverlay;
import com.perigrine3.createcybernetics.api.CyberwareSlot;
import com.perigrine3.createcybernetics.common.capabilities.ModAttachments;
import com.perigrine3.createcybernetics.common.capabilities.PlayerCyberwareData;
import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod_client.blocks.entity.render.ModuleInstallationTableRenderer;
import com.roll_54.roll_mod_client.config.RecipeViewerConfig;
import com.roll_54.roll_mod_client.blocks.entity.render.PedestalBlockEntityRenderer;
import com.roll_54.roll_mod_client.blocks.entity.render.RocketControllerBlockEntityRenderer;
import com.roll_54.roll_mod_client.blocks.entity.render.model.rocket.normal.NormalRocketModel;
import com.roll_54.roll_mod_client.blocks.entity.render.model.rocket.small.SmallRocketModel;
import com.roll_54.roll_mod_client.blocks.entity.render.model.rocket.tiny.TinyRocketModel;
import com.roll_54.roll_mod_client.client.gecko.ClownHatRenderer;
import com.roll_54.roll_mod_client.client.gecko.block.HueriStatueRenderer;
import com.roll_54.roll_mod_client.client.gecko.GeckoArmorRenderer;
import com.roll_54.roll_mod_client.client.gecko.HazmatHelmetRenderer;
import com.roll_54.roll_mod_client.client.gecko.MultiProtectingGraviChestPlateRenderer;
import com.roll_54.roll_mod_client.client.screen.HudRender;
import com.roll_54.roll_mod_client.client.skin.CyberwareSkinLayer;
import com.roll_54.roll_mod_client.compat.fusion.FusionCompatClient;
import com.roll_54.roll_mod_client.gui.screen.GrowthChamberScreen;
import com.roll_54.roll_mod_client.gui.screen.PedestalScreen;
import com.roll_54.roll_mod_client.gui.screen.ResearchWorkbenchScreen;
import com.roll_54.roll_mod_client.gui.screen.RocketControllerScreen;
import com.roll_54.roll_mod.items.armor.geckolib.GeoArmorRendererRegistry;
import com.roll_54.roll_mod_client.client.skin.item.HelmetSkinRenderers;
import com.roll_54.roll_mod.registry.BlockEntites;
import com.roll_54.roll_mod.registry.BlockRegistry;
import com.roll_54.roll_mod.registry.ItemRegistry;
import com.roll_54.roll_mod_client.registry.KeyMappingRegistry;
import com.roll_54.roll_mod.registry.MenuTypes;
import com.roll_54.roll_mod_client.util.RMMItemProperties;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;

import java.util.List;
import java.util.function.Supplier;

@Mod(value = RollModClient.MODID, dist = Dist.CLIENT)
public final class RollModClient {
    public static final String MODID = "roll_mod_client";

    public RollModClient(ModContainer container) {
        IEventBus eventBus = container.getEventBus();
        eventBus.addListener(this::onClientSetup);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, RecipeViewerConfig.SPEC);
        FusionCompatClient.init();
        RollMod.LOGGER.info("[{}] init complete.", MODID);
    }

    @SuppressWarnings("deprecation")
    private void onClientSetup(final FMLClientSetupEvent event) {
        RollMod.LOGGER.info("[{}] client setup", MODID);
        // Prospected ores on Xaero's World Map and Minimap, when either is installed.
        com.roll_54.roll_mod_client.compat.xaero.XaeroProspectCompat.init();

        ItemBlockRenderTypes.setRenderLayer(BlockRegistry.LATEX_DANDELION.get(), RenderType.cutout());
        ItemBlockRenderTypes.setRenderLayer(BlockRegistry.SULFUR_BERRY_BLOCK.get(), RenderType.cutout());
        ItemBlockRenderTypes.setRenderLayer(BlockRegistry.ROLL_PLUSH.get(), RenderType.cutout());
        ItemBlockRenderTypes.setRenderLayer(BlockRegistry.LEDOK_PLUSH.get(), RenderType.cutout());
        ItemBlockRenderTypes.setRenderLayer(BlockRegistry.LORP_OOO_PLUSH.get(), RenderType.cutout());
        ItemBlockRenderTypes.setRenderLayer(BlockRegistry.YAN_PLUSH.get(), RenderType.cutout());
        ItemBlockRenderTypes.setRenderLayer(BlockRegistry.LAURELIN_PLUSH.get(), RenderType.cutout());
        ItemBlockRenderTypes.setRenderLayer(BlockRegistry.EVORA_PLUSH.get(), RenderType.cutout());
        ItemBlockRenderTypes.setRenderLayer(BlockRegistry.KIBER_KABACHOK_PLUSH.get(), RenderType.cutout());
        ItemBlockRenderTypes.setRenderLayer(BlockRegistry.DENCHEE_PLUSH.get(), RenderType.cutout());
        ItemBlockRenderTypes.setRenderLayer(BlockRegistry.TENWOC__PLUSH.get(), RenderType.cutout());
        ItemBlockRenderTypes.setRenderLayer(BlockRegistry.ROCKET_CONTROLLER_BLOCK.get(), RenderType.cutout());
        ItemBlockRenderTypes.setRenderLayer(BlockRegistry.NETHERITE_FRAME.get(), RenderType.cutout());
        ItemBlockRenderTypes.setRenderLayer(BlockRegistry.HUERI_PLUSH.get(), RenderType.cutout());

        event.enqueueWork(RMMItemProperties::addCustomProperties);
        event.enqueueWork(RollModClient::registerArmorRenderers);

        // для кропсів (їбать як складно до мене дійшов цей код...)
        event.enqueueWork(() -> {
            MagnifyingGlassOverlay.addAllowingPredicate(RollModClient::hasCropAnalyzer);
            // Cross-stick breeding odds are the implant's own extra; the plain magnifying glass doesn't show them.
            CrossBreedOdds.setViewer(() -> {
                Player player = Minecraft.getInstance().player;
                return player != null && hasCropAnalyzer(player);
            });
        });


    }

    private static boolean hasCropAnalyzer(Player player) {
        PlayerCyberwareData data = player.getData(ModAttachments.CYBERWARE);
        return data != null
                && (data.hasSpecificItem(ItemRegistry.CROP_ANALYZER_LENSE.get(), CyberwareSlot.EYES)
                || data.hasSpecificItem(ItemRegistry.CROP_ANALYZER_MODULE.get(), CyberwareSlot.EYES));
    }

    /**
     * Wires the four armour pieces that have a GeckoLib model of their own to their renderers.
     *
     * <p>Cosmetic skins are deliberately absent here. They used to be applied inside each provider,
     * which meant a skin could only ever appear on an item the mod itself had registered — and
     * GeckoLib only consults a provider for a {@code GeoItem} in the first place, so a vanilla helmet
     * never reached it. {@code GeoArmorSkinMixin} now applies skins for every helmet in the game at
     * GeckoLib's own call site, which is both broader and one place instead of N.
     */
    private static void registerArmorRenderers() {
        registerArmor(ItemRegistry.EXAMPLE_ARMOR_HELMET.get(), GeckoArmorRenderer::new);
        registerArmor(ItemRegistry.CLOWN_HAT.get(), ClownHatRenderer::new);
        registerArmor(ItemRegistry.HAZMAT_HELMET.get(), HazmatHelmetRenderer::new);
        registerArmor(ItemRegistry.MULTI_PROTECTING_GRAVI_CHESTPLATE.get(), MultiProtectingGraviChestPlateRenderer::new);
    }

    private static void registerArmor(Item item, Supplier<? extends HumanoidModel<?>> rendererFactory) {
        GeoArmorRendererRegistry.register(item, consumer -> consumer.accept(new GeoRenderProvider() {
            private HumanoidModel<?> renderer;

            @Override
            public <T extends LivingEntity> HumanoidModel<?> getGeoArmorRenderer(@Nullable T livingEntity, ItemStack itemStack, @Nullable EquipmentSlot equipmentSlot, @Nullable HumanoidModel<T> original) {
                if (this.renderer == null) {
                    this.renderer = rendererFactory.get();
                }
                return this.renderer;
            }
        }));
    }

    @EventBusSubscriber(modid = RollModClient.MODID, value = Dist.CLIENT)
    public static class ClientModEvents {
        @SubscribeEvent
        public static void registerBER(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(BlockEntites.PEDESTAL_BE.get(), PedestalBlockEntityRenderer::new);
            event.registerBlockEntityRenderer(BlockEntites.MODULE_INSTALLATION_TABLE_BE.get(),
                    ModuleInstallationTableRenderer::new);
            event.registerBlockEntityRenderer(BlockEntites.ROCKET_CONTROLLER_BE.get(), RocketControllerBlockEntityRenderer::new);
            event.registerBlockEntityRenderer(BlockEntites.HUERI_STATUE_BE.get(), HueriStatueRenderer::new);

            // MI machines registered under roll_mod through Tesseract. MI only registers renderers for
            // its own machines, and without MultiblockMachineBER a controller shows no hologram of its
            // shape when a wrench is held. Same mapping Extended Industrialization uses for its own.
            for (var holder : com.roll_54.roll_mod.compat.mi.RMMIRegistries.BLOCKS.getEntries()) {
                if (!(holder.get() instanceof aztech.modern_industrialization.machines.MachineBlock machine)) continue;
                var blockEntity = machine.getBlockEntityInstance();
                @SuppressWarnings({"unchecked", "rawtypes"})
                net.minecraft.world.level.block.entity.BlockEntityType<net.minecraft.world.level.block.entity.BlockEntity> type =
                        (net.minecraft.world.level.block.entity.BlockEntityType) blockEntity.getType();
                if (blockEntity instanceof aztech.modern_industrialization.machines.multiblocks.MultiblockMachineBlockEntity) {
                    event.registerBlockEntityRenderer(type, ctx -> (net.minecraft.client.renderer.blockentity.BlockEntityRenderer)
                            new aztech.modern_industrialization.client.machines.multiblocks.MultiblockMachineBER(ctx));
                } else {
                    event.registerBlockEntityRenderer(type, ctx -> (net.minecraft.client.renderer.blockentity.BlockEntityRenderer)
                            new aztech.modern_industrialization.client.machines.MachineBlockEntityRenderer(ctx));
                }
            }
        }

        @SubscribeEvent
        public static void registerClientExtensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
            event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                private net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer renderer;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (renderer == null) {
                        renderer = new com.roll_54.roll_mod_client.client.gecko.block.ModuleInstallationTableItemRenderer();
                    }
                    return renderer;
                }
            }, com.roll_54.roll_mod.registry.BlockRegistry.MODULE_INSTALLATION_TABLE.get().asItem());

            event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
                private net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer renderer;

                @Override
                public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                    if (renderer == null) {
                        renderer = new com.roll_54.roll_mod_client.client.gecko.block.HueriStatueItemRenderer();
                    }
                    return renderer;
                }
            }, com.roll_54.roll_mod.registry.BlockRegistry.HUERI_STATUE.get().asItem());

            for (com.roll_54.roll_mod.registry.FluidRegistry.RollFluid fluid : com.roll_54.roll_mod.registry.FluidRegistry.all()) {
                net.minecraft.resources.ResourceLocation still = fluid.stillTextureId();
                net.minecraft.resources.ResourceLocation flowing = fluid.flowingTextureId();
                int tint = fluid.tintColor();
                event.registerFluidType(new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions() {
                    @Override
                    public net.minecraft.resources.ResourceLocation getStillTexture() {
                        return still;
                    }

                    @Override
                    public net.minecraft.resources.ResourceLocation getFlowingTexture() {
                        return flowing;
                    }

                    @Override
                    public int getTintColor() {
                        return tint;
                    }
                }, fluid.type().get());
            }
        }

        /** Tinted fluids' dynamic buckets only show their colour with the container tint handler. */
        @SubscribeEvent
        public static void registerItemColors(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item event) {
            for (com.roll_54.roll_mod.registry.FluidRegistry.RollFluid fluid : com.roll_54.roll_mod.registry.FluidRegistry.all()) {
                if (fluid.isTinted()) {
                    event.register(new net.neoforged.neoforge.client.model.DynamicFluidContainerModel.Colors(), fluid.bucket().get());
                }
            }
        }

        @SubscribeEvent
        public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(TinyRocketModel.LAYER_LOCATION, TinyRocketModel::createBodyLayer);
            event.registerLayerDefinition(SmallRocketModel.LAYER_LOCATION, SmallRocketModel::createBodyLayer);
            event.registerLayerDefinition(NormalRocketModel.LAYER_LOCATION, NormalRocketModel::createBodyLayer);
        }

        @SubscribeEvent
        public static void addPlayerLayers(EntityRenderersEvent.AddLayers event) {
            // Fires whenever the EntityModelSet is rebuilt, which is exactly when a cached skin
            // renderer's baked ModelParts go stale — GeoArmorRenderer bakes PLAYER_INNER_ARMOR in its
            // constructor, so a renderer cached across a resource reload would draw against the
            // previous model set.
            HelmetSkinRenderers.clear();

            for (PlayerSkin.Model skinModel : List.of(PlayerSkin.Model.WIDE, PlayerSkin.Model.SLIM)) {
                if (event.getSkin(skinModel) instanceof PlayerRenderer playerRenderer) {
                    playerRenderer.addLayer(new CyberwareSkinLayer(playerRenderer));
                    playerRenderer.addLayer(new com.roll_54.roll_mod_client.client.skin.SculkSkinLayer(playerRenderer));
                }
            }
        }

        @SubscribeEvent
        public static void registerScreens(RegisterMenuScreensEvent event) {
            event.register(MenuTypes.PEDESTAL_MENU.get(), PedestalScreen::new);
            event.register(MenuTypes.GROWTH_CHAMBER_MENU.get(), GrowthChamberScreen::new);
            event.register(MenuTypes.RESEARCH_WORKBENCH_MENU.get(), ResearchWorkbenchScreen::new);
            event.register(MenuTypes.ROCKET_CONTROLLER_MENU.get(), RocketControllerScreen::new);
        }

        @SubscribeEvent
        public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
            event.register(KeyMappingRegistry.CHESTPLATE_TOGGLE_ONE.get());
            event.register(KeyMappingRegistry.CHESTPLATE_TOGGLE_TWO.get());
            event.register(KeyMappingRegistry.CHESTPLATE_TOGGLE_THREE.get());
            event.register(KeyMappingRegistry.HUB.get());
            event.register(KeyMappingRegistry.DRILL_CONFIG.get());
            event.register(KeyMappingRegistry.PROSPECT_MAP_TOGGLE.get());
        }

        @SubscribeEvent
        public static void registerGuiOverlays(RegisterGuiLayersEvent event) {
            event.registerAbove(VanillaGuiLayers.SELECTED_ITEM_NAME, RollMod.id("activation_status_of_gc"), HudRender::onRenderHud);
        }
    }
}
