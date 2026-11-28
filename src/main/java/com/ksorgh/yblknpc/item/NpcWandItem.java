package com.ksorgh.yblknpc.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.entity.NpcEditing;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.registry.ModAttributes;
import com.ksorgh.yblknpc.registry.ModEntities;
import com.ksorgh.yblknpc.util.NpcPermissions;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;

/** Creates NPCs on right-click on a block and inspects them on right-click on an NPC. */
public class NpcWandItem extends Item implements NpcTool {
    private static final String CLIPBOARD="yblk_npc:clipboard";
    @Override public boolean onLeftClickEntity(ItemStack stack,Player player,net.minecraft.world.entity.Entity target){
        if(!(target instanceof NpcEntity npc))return false;
        if(player instanceof ServerPlayer serverPlayer&&NpcPermissions.canEdit(player)){var tag=new net.minecraft.nbt.CompoundTag();tag.put("Data",com.ksorgh.yblknpc.spawn.NpcTemplates.capture(npc));com.ksorgh.yblknpc.data.NbtUtil.putPos(tag,"Origin",npc.blockPosition());player.getPersistentData().put(CLIPBOARD,tag);player.displayClientMessage(com.ksorgh.yblknpc.util.Lang.gui("exports.copied",npc.getName()),true);}return true;
    }
    private static final DecimalFormat NUMBER = new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));

    public NpcWandItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (!NpcPermissions.canEdit(player)) {
            denyPermission(player);
            return InteractionResult.FAIL;
        }

        if(player.isShiftKeyDown()&&player.getPersistentData().contains(CLIPBOARD)){
            var data=player.getPersistentData().getCompound(CLIPBOARD);if(player instanceof ServerPlayer sp&&!NpcPermissions.canSaveCommands(sp,data)){NpcPermissions.denyCommands(sp);return InteractionResult.FAIL;}
            var origin=com.ksorgh.yblknpc.data.NbtUtil.getPos(data,"Origin");var position=context.getClickedPos().relative(context.getClickedFace());
            var copy=com.ksorgh.yblknpc.spawn.NpcTemplates.spawn(level,data.getCompound("Data"),origin==null?BlockPos.ZERO:origin,Vec3.atBottomCenterOf(position),player.getYRot()+180);
            player.displayClientMessage(com.ksorgh.yblknpc.util.Lang.gui(copy==null?"exports.paste_failed":"exports.pasted"),true);return InteractionResult.CONSUME;
        }

        BlockPos clicked = context.getClickedPos();
        // Same placement rule as spawn eggs: inside non-solid blocks (grass, snow layers), otherwise next to the face.
        BlockPos spawnPos = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty()
                ? clicked
                : clicked.relative(context.getClickedFace());

        NpcEntity npc = ModEntities.NPC.get().create(level);
        if (npc == null) {
            spawnFailed(player);
            return InteractionResult.FAIL;
        }

        float yaw = Mth.wrapDegrees(player.getYRot() + 180.0F); // face the player
        npc.moveTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, yaw, 0.0F);
        npc.setYHeadRot(yaw);
        npc.setYBodyRot(yaw);
        ForgeEventFactory.onFinalizeSpawn(npc, level, level.getCurrentDifficultyAt(spawnPos),
                MobSpawnType.SPAWN_EGG, null, null);
        // False when another mod cancelled the spawn (MobSpawnEvent.FinalizeSpawn or EntityJoinLevelEvent).
        if (!level.addFreshEntity(npc)) {
            spawnFailed(player);
            return InteractionResult.FAIL;
        }
        level.gameEvent(player, GameEvent.ENTITY_PLACE, spawnPos);

        player.displayClientMessage(Component.translatable("message.yblk_npc.npc_created", npc.getDisplayName())
                .withStyle(ChatFormatting.GREEN), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof NpcEntity npc)) {
            return InteractionResult.PASS;
        }
        if (player.level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!NpcPermissions.canEdit(player)) {
            denyPermission(player);
            return InteractionResult.FAIL;
        }
        if (player.isShiftKeyDown()) {
            sendInfo(player, npc);
        } else if (player instanceof ServerPlayer serverPlayer) {
            NpcEditing.open(serverPlayer, npc);
        }
        return InteractionResult.CONSUME;
    }

    private static void denyPermission(Player player) {
        player.displayClientMessage(Component.translatable("message.yblk_npc.no_permission")
                .withStyle(ChatFormatting.RED), true);
    }

    private static void spawnFailed(Player player) {
        player.displayClientMessage(Component.translatable("message.yblk_npc.spawn_failed")
                .withStyle(ChatFormatting.RED), true);
    }

    private static void sendInfo(Player player, NpcEntity npc) {
        String uuid = npc.getStringUUID();
        Component uuidLink = Component.literal(uuid).withStyle(style -> style
                .withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, uuid))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("chat.copy.click"))));

        player.sendSystemMessage(Component.translatable("message.yblk_npc.info.header", npc.getDisplayName())
                .withStyle(ChatFormatting.GOLD));
        player.sendSystemMessage(Component.translatable("message.yblk_npc.info.health",
                format(npc.getHealth()), format(npc.getMaxHealth())));
        com.ksorgh.yblknpc.debug.NpcHealthInfo.lines(com.ksorgh.yblknpc.debug.NpcHealthInfo.capture(npc)).forEach(player::sendSystemMessage);
        player.sendSystemMessage(Component.translatable("message.yblk_npc.info.stats",
                format(npc.getAttributeValue(Attributes.ATTACK_DAMAGE)),
                format(npc.getAttributeValue(Attributes.MOVEMENT_SPEED)),
                format(npc.getAttributeValue(Attributes.ARMOR))));
        player.sendSystemMessage(Component.translatable("message.yblk_npc.info.extra_stats",
                format(npc.getAttributeValue(ModAttributes.REGENERATION.get())),
                format(npc.getAttributeValue(ModAttributes.ACCURACY.get()) * 100.0)));
        player.sendSystemMessage(Component.translatable("message.yblk_npc.info.flags",
                yesNo(npc.isInvulnerable()), yesNo(npc.isImmovable())));
        player.sendSystemMessage(Component.translatable("message.yblk_npc.info.name_visibility",
                npc.getNameVisibility().getDisplayName()));
        player.sendSystemMessage(Component.translatable("message.yblk_npc.info.uuid", uuidLink));
    }

    private static String format(double value) {
        return NUMBER.format(value);
    }

    private static Component yesNo(boolean value) {
        return value ? CommonComponents.GUI_YES : CommonComponents.GUI_NO;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.yblk_npc.npc_wand.spawn").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.yblk_npc.npc_wand.edit").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.yblk_npc.npc_wand.inspect").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.yblk_npc.npc_wand.permission").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
