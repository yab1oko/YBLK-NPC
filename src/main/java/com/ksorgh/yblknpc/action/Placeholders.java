package com.ksorgh.yblknpc.action;

import net.minecraft.server.level.ServerPlayer;
import com.ksorgh.yblknpc.data.GlobalVariables;
import com.ksorgh.yblknpc.data.PlayerNpcData;
import com.ksorgh.yblknpc.economy.Currency;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Replaces placeholders in texts written by map makers: {@code {player}}, {@code {npc}}, {@code {money}},
 * {@code {var:name}} (player variable), {@code {global:name}} and {@code {event:key}}. A literal {@code \n} becomes a
 * line break.
 */
public final class Placeholders {
    private static final Pattern TOKEN = Pattern.compile("\\{(player|npc|money|relation|memory:[^}]+|var:[^}]+|global:[^}]+|event:[^}]+)}");

    private Placeholders() {
    }

    public static String apply(String text, ActionContext context) {
        String withBreaks = text.replace("\\n", "\n");
        Matcher matcher = TOKEN.matcher(withBreaks);
        StringBuilder out = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(out, Matcher.quoteReplacement(resolve(matcher.group(1), context)));
        }
        matcher.appendTail(out);
        return out.toString();
    }

    private static String resolve(String token, ActionContext context) {
        ServerPlayer player = context.player();
        if (token.equals("player")) {
            return player != null ? player.getGameProfile().getName() : "";
        }
        if (token.equals("npc")) {
            return context.npc() != null ? context.npc().getName().getString() : "";
        }
        if (token.equals("money")) {
            return player != null ? String.valueOf(Currency.balance(player)) : "0";
        }
        if(token.equals("relation"))return player!=null&&context.npc()!=null?format(com.ksorgh.yblknpc.entity.NpcPersonality.relation(context.npc(),player)):"0";
        if(token.startsWith("memory:")){var event=com.ksorgh.yblknpc.entity.NpcMemory.Event.parse(token.substring(7));return String.valueOf(player!=null&&context.npc()!=null&&event!=null&&context.npc().behavior().personality.memory&&context.npc().memory().recalls(player.getUUID(),event,context.level().getGameTime(),0));}
        if (token.startsWith("var:")) {
            return player != null ? format(PlayerNpcData.get(player).variable(token.substring(4))) : "0";
        }
        if (token.startsWith("global:")) {
            return format(GlobalVariables.get(context.level().getServer()).get(token.substring(7)));
        }
        String value = context.value(token.substring(6));
        return value != null ? value : "";
    }

    public static String format(double value) {
        return value == Math.rint(value) && Math.abs(value) < 1e15 ? String.valueOf((long) value) : String.valueOf(value);
    }
}
