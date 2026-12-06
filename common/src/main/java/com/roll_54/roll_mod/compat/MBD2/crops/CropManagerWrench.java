package com.roll_54.roll_mod.compat.MBD2.crops;

import com.lowdragmc.mbd2.api.machine.IMachine;
import com.lowdragmc.mbd2.common.machine.MBDMachine;
import com.roll_54.roll_mod.RollMod;
import com.roll_54.roll_mod.compat.MBD2.machine.RollMBD2Machines;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A wrench on a Crop Manager works as on an MI machine, on the side MI's zones pick: sneaking, it makes that side the
 * output (pushed out there while the title bar's auto-extract button is on); otherwise it turns the machine's front
 * to it.
 */
@EventBusSubscriber(modid = RollMod.MODID)
public final class CropManagerWrench {

    static final TagKey<Item> WRENCHES =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "tools/wrench"));

    private CropManagerWrench() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!event.getItemStack().is(WRENCHES)) return;
        BlockEntity blockEntity = event.getLevel().getBlockEntity(event.getPos());
        if (blockEntity == null) return;
        MBDMachine machine = IMachine.ofMachine(blockEntity)
                .filter(MBDMachine.class::isInstance).map(MBDMachine.class::cast).orElse(null);
        if (machine == null || !RollMBD2Machines.isCropManager(machine.getDefinition().id())) return;
        // Both sides, so the client does not open the screen either.
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getLevel().isClientSide()) return;
        // MI's zones: the middle of a face picks that face, an edge the face next to it (CropManagerWrenchOverlay).
        Direction face = aztech.modern_industrialization.machines.MachineOverlay.findHitSide(event.getHitVec());
        if (face == null) return;
        if (event.getEntity().isShiftKeyDown()) {
            // As MI: sneaking, the wrench sets the output side.
            for (var trait : machine.getAdditionalTraits()) {
                if (trait instanceof CropHarvesterTrait harvester) {
                    harvester.setIoSide(face);
                    event.getEntity().displayClientMessage(Component.translatable("msg.roll_mod.crop_manager.io_side",
                            Component.translatable("direction.roll_mod." + face.getName())).withStyle(ChatFormatting.GREEN), true);
                    return;
                }
            }
        } else if (face.getAxis().isHorizontal() && machine.isFacingValid(face)) {
            // As MI: otherwise it turns the machine's front to that side (sideways only — the Crop Manager scans the
            // ground behind it).
            machine.setFrontFacing(face);
        }
    }
}
