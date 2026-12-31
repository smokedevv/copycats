package com.copycatsplus.copycats.network;

import com.copycatsplus.copycats.foundation.copycat.multistate.IMultiStateCopycatBlock;
import com.copycatsplus.copycats.foundation.copycat.multistate.IMultiStateCopycatBlockEntity;
import com.copycatsplus.copycats.utility.InteractionUtils;
import io.netty.buffer.ByteBuf;
import net.createmod.catnip.codecs.stream.CatnipStreamCodecBuilders;
import net.createmod.catnip.codecs.stream.CatnipStreamCodecs;
import net.createmod.catnip.net.base.ServerboundPacketPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Fill every part of a multi-state copycat with the given material.
 * The consumed item must be empty.
 * <p>
 * Every part except the specified one will be filled. The specified part will be filled by the server-bound
 * item use packet (or by this packet as well if the player only held a single item in Survival).
 */
public record FillCopycatPacket(BlockPos pos, BlockState material, String property) implements ServerboundPacketPayload {

    public static final StreamCodec<ByteBuf, FillCopycatPacket> STREAM_CODEC = StreamCodec.composite(
            CatnipStreamCodecs.NULLABLE_BLOCK_POS, FillCopycatPacket::pos,
            CatnipStreamCodecs.BLOCK_STATE, FillCopycatPacket::material,
            CatnipStreamCodecBuilders.nullable(ByteBufCodecs.stringUtf8(256)), FillCopycatPacket::property,
            FillCopycatPacket::new
    );

    @Override
    public void handle(ServerPlayer sender) {
        if (pos == null || property == null || material == null) return;
        if (sender.isSpectator() || !sender.mayBuild()) return;
        Level level = sender.level();
        if (!level.isLoaded(pos) || !level.mayInteract(sender, pos)) return;

        AttributeInstance reachAttr = InteractionUtils.getPlayerReach(sender);
        double maxReach = (reachAttr != null ? reachAttr.getValue() : 4.5) + 1.5;
        if (sender.distanceToSqr(Vec3.atCenterOf(pos)) > maxReach * maxReach) return;

        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof IMultiStateCopycatBlock copycatBlock)) return;
        if (!copycatBlock.storageProperties().contains(property) || !copycatBlock.partExists(state, property)) return;

        IMultiStateCopycatBlockEntity copycatBE = copycatBlock.getCopycatBlockEntity(level, pos);
        if (copycatBE == null) return;

        // Locate a held stack matching the requested material block, or check if the block is already consumed on this BE.
        InteractionHand matchedHand = null;
        ItemStack heldStack = ItemStack.EMPTY;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = sender.getItemInHand(hand);
            if (stack.getItem() instanceof BlockItem bi && bi.getBlock() == material.getBlock()) {
                matchedHand = hand;
                heldStack = stack;
                break;
            }
        }
        ItemStack existingConsumed = copycatBE.getMaterialItemStorage().getAllConsumedItems().stream()
                .filter(s -> s.getItem() instanceof BlockItem bi && bi.getBlock() == material.getBlock())
                .findFirst()
                .orElse(ItemStack.EMPTY);
        boolean freeToApply = !existingConsumed.isEmpty();

        if (heldStack.isEmpty() && !freeToApply) return;
        ItemStack sourceStack = !heldStack.isEmpty() ? heldStack : existingConsumed;

        // Collect all empty existing parts (other than the clicked property) that legitimately accept this material.
        List<String> otherEmptyParts = new ArrayList<>();
        for (String prop : copycatBlock.storageProperties()) {
            if (prop.equals(property)) continue;
            if (!copycatBlock.partExists(state, prop)) continue;
            if (copycatBE.getMaterialItemStorage().hasCustomMaterial(prop)) continue;
            BlockState accepted = copycatBlock.getAcceptedBlockState(prop, level, pos, sourceStack, null);
            if (accepted != null && accepted.getBlock() == material.getBlock()) {
                otherEmptyParts.add(prop);
            }
        }

        boolean clickedPartEmpty = !copycatBE.getMaterialItemStorage().hasCustomMaterial(property);
        BlockState clickedAccepted = clickedPartEmpty
                ? copycatBlock.getAcceptedBlockState(property, level, pos, sourceStack, null)
                : null;
        boolean clickedPartAccepts = clickedAccepted != null && clickedAccepted.getBlock() == material.getBlock();

        if (!freeToApply && !sender.isCreative()) {
            if (heldStack.isEmpty()) return;
            if (heldStack.getCount() == 1) {
                // Consume the single item here and fill all eligible empty parts including the clicked property,
                // so the follow-up UseItemOn packet sees an empty hand and does not cycle or double-consume.
                if (otherEmptyParts.isEmpty() && !clickedPartAccepts) return;
                String consumedProp = clickedPartAccepts ? property : otherEmptyParts.get(0);
                if (clickedPartAccepts) {
                    copycatBE.setMaterial(property, material);
                }
                for (String prop : otherEmptyParts) {
                    copycatBE.setMaterial(prop, material);
                }
                copycatBE.setConsumedItem(consumedProp, heldStack);
                heldStack.shrink(1);
                if (heldStack.isEmpty() && matchedHand != null) {
                    sender.setItemInHand(matchedHand, ItemStack.EMPTY);
                }
                level.playSound(null, pos, material.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1, .75f);
            } else {
                // Player holds 2+ items: fill other parts and consume 1 item on the first filled part;
                // the follow-up UseItemOn packet will then see freeToApply == true for the clicked property.
                if (otherEmptyParts.isEmpty()) return;
                for (String prop : otherEmptyParts) {
                    copycatBE.setMaterial(prop, material);
                }
                copycatBE.setConsumedItem(otherEmptyParts.get(0), heldStack);
                heldStack.shrink(1);
            }
        } else {
            // Creative or already paid for on this block entity: fill eligible other parts; UseItemOn handles the clicked part.
            for (String prop : otherEmptyParts) {
                copycatBE.setMaterial(prop, material);
            }
        }
    }

    @Override
    public PacketTypeProvider getTypeProvider() {
        return CCPackets.FILL_COPYCAT;
    }
}
