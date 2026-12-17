package com.ksorgh.yblknpc.script.api;

import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.action.ActionContext;
import com.ksorgh.yblknpc.config.ServerConfig;
import com.ksorgh.yblknpc.data.BehaviorData;
import com.ksorgh.yblknpc.data.FactionData;
import com.ksorgh.yblknpc.data.GlobalVariables;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.entity.NpcSpeech;
import com.ksorgh.yblknpc.faction.FactionManager;
import com.ksorgh.yblknpc.faction.Reputation;
import com.ksorgh.yblknpc.quest.QuestService;
import com.ksorgh.yblknpc.script.ScriptEventType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The scripting API implemented over the game objects. */
public final class ScriptApiImpl {
    private ScriptApiImpl() {
    }

    public static ScriptApi.Environment environment(ActionContext context, ScriptEventType type) {
        NpcEntity npc = context.npc();
        ScriptApi.Player player = context.player() != null ? new PlayerImpl(context.player()) : null;
        return new ScriptApi.Environment(npc != null ? new NpcImpl(npc) : null, player, new WorldImpl(context.level()),
                new EventImpl(type, context));
    }

    public record NpcImpl(NpcEntity npc) implements ScriptApi.Npc {
        @Override
        public String getName() {
            return npc.getName().getString();
        }

        @Override
        public UUID getUuid() {
            return npc.getUUID();
        }

        @Override
        public double getX() {
            return npc.getX();
        }

        @Override
        public double getY() {
            return npc.getY();
        }

        @Override
        public double getZ() {
            return npc.getZ();
        }

        @Override
        public float getHealth() {
            return npc.getHealth();
        }

        @Override
        public float getMaxHealth() {
            return npc.getMaxHealth();
        }

        @Override
        public void setHealth(float health) {
            npc.setHealth(health);
        }

        @Override
        public boolean isAlive() {
            return npc.isAlive();
        }

        @Override
        public String getFaction() {
            return npc.factionId();
        }

        @Override
        public void setFaction(String faction) {
            if (npc.getServer() != null && FactionManager.get(npc.getServer()).get(faction) != null) {
                FactionData data = npc.factionData().copy();
                data.faction = faction;
                npc.setFactionData(data);
            }
        }

        @Override
        public void say(String text) {
            NpcSpeech.say(npc, Component.literal(text));
        }

        @Override
        public void walkTo(double x, double y, double z) {
            npc.pathRequests().walkFromScript(new net.minecraft.world.phys.Vec3(x, y, z));
        }

        @Override
        public void startPath() {
            BehaviorData behavior = npc.behavior().copy();
            behavior.movement = BehaviorData.Movement.PATH;
            npc.setBehavior(behavior);
        }

        @Override
        public void attack(@Nullable ScriptApi.Player player) {
            npc.setTarget(player instanceof PlayerImpl impl ? impl.player() : null);
        }
    }

    public record PlayerImpl(ServerPlayer player) implements ScriptApi.Player {
        @Override
        public String getName() {
            return player.getGameProfile().getName();
        }

        @Override
        public UUID getUuid() {
            return player.getUUID();
        }

        @Override
        public double getX() {
            return player.getX();
        }

        @Override
        public double getY() {
            return player.getY();
        }

        @Override
        public double getZ() {
            return player.getZ();
        }

        @Nullable
        private static Item item(String id) {
            ResourceLocation key = ResourceLocation.tryParse(id);
            return key != null && BuiltInRegistries.ITEM.containsKey(key) ? BuiltInRegistries.ITEM.get(key) : null;
        }

        @Override
        public int countItem(String itemId) {
            Item item = item(itemId);
            return item == null ? 0 : player.getInventory().countItem(item);
        }

        @Override
        public void giveItem(String text) {
            ItemStack stack;
            try {
                stack = text.trim().startsWith("{") ? com.ksorgh.yblknpc.platform.StackData.load(TagParser.parseTag(text)) : new ItemStack(item(text));
            } catch (Exception e) {
                return;
            }
            if (!stack.isEmpty() && !player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
        }

        @Override
        public int takeItem(String itemId, int count) {
            Item item = item(itemId);
            if (item == null) {
                return 0;
            }
            return player.getInventory().clearOrCountMatchingItems(stack -> stack.is(item), count, player.inventoryMenu.getCraftSlots());
        }

        @Override
        public int getReputation(String faction) {
            return Reputation.get(player, faction);
        }

        @Override
        public void addReputation(String faction, int amount) {
            Reputation.add(player, faction, amount);
        }

        @Override
        public boolean hasFlag(String flag) {
            return PlayerNpcData.get(player).hasFlag(flag);
        }

        @Override
        public void setFlag(String flag, boolean value) {
            PlayerNpcData.get(player).setFlag(flag, value);
        }

        @Override
        public double getVariable(String name) {
            return PlayerNpcData.get(player).variable(name);
        }

        @Override
        public void setVariable(String name, double value) {
            PlayerNpcData.get(player).setVariable(name, value);
        }

        @Override
        public long getMoney() {
            return PlayerNpcData.get(player).money();
        }

        @Override
        public void setMoney(long money) {
            PlayerNpcData.get(player).setMoney(money);
        }

        @Override
        public void message(String text) {
            player.sendSystemMessage(Component.literal(text));
        }

        @Override
        public void teleport(double x, double y, double z) {
            player.teleportTo(x, y, z);
        }

        @Override
        public String getQuestState(String quest) {
            return QuestService.state(player, quest).id();
        }
    }

    public record WorldImpl(ServerLevel level) implements ScriptApi.World {
        @Override
        public long getTime() {
            return level.getDayTime();
        }

        @Override
        public boolean isDay() {
            return level.isDay();
        }

        @Override
        public double getGlobal(String name) {
            return GlobalVariables.get(level.getServer()).get(name);
        }

        @Override
        public void setGlobal(String name, double value) {
            GlobalVariables.get(level.getServer()).set(name, value);
        }

        @Override
        public void runCommand(String command) {
            String text = command.startsWith("/") ? command.substring(1) : command;
            level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack()
                    .withPermission(ServerConfig.COMMAND_PERMISSION_LEVEL.get()).withSuppressedOutput(), text);
        }

        @Override
        public List<ScriptApi.Player> getPlayersNear(double x, double y, double z, double radius) {
            List<ScriptApi.Player> result = new ArrayList<>();
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(x, y, z) <= radius * radius) {
                    result.add(new PlayerImpl(player));
                }
            }
            return result;
        }
    }

    public record EventImpl(ScriptEventType type, ActionContext context) implements ScriptApi.Event {
        @Override
        public ScriptEventType getType() {
            return type;
        }

        @Override
        @Nullable
        public String getValue(String key) {
            return context.value(key);
        }

        @Override
        public void cancel() {
            context.cancel();
        }

        @Override
        public boolean isCancelled() {
            return context.isCancelled();
        }
    }
}
