package com.ksorgh.yblknpc.client.gui.screen;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.ksorgh.yblknpc.client.ClientFactions;
import com.ksorgh.yblknpc.client.gui.ui.Theme;
import com.ksorgh.yblknpc.client.gui.ui.UiButton;
import com.ksorgh.yblknpc.client.gui.ui.UiItemIcon;
import com.ksorgh.yblknpc.client.gui.ui.UiLabel;
import com.ksorgh.yblknpc.client.gui.ui.UiPanel;
import com.ksorgh.yblknpc.client.gui.ui.UiScreen;
import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.economy.Currency;
import com.ksorgh.yblknpc.network.NbtTransfer;
import com.ksorgh.yblknpc.role.RoleService;
import com.ksorgh.yblknpc.util.Lang;

/** Hiring a follower, and giving orders to one you hired. */
public class FollowerScreen extends UiScreen {
    private CompoundTag state;
    private long receivedAt;
    private boolean squad;

    public FollowerScreen(CompoundTag state) {
        super(Component.literal(state.getString("Name")), null);
        update(state);
    }

    public void update(CompoundTag state) {
        this.state = state;
        this.receivedAt = Util.getMillis();
        if (minecraft != null) {
            rebuild();
        }
    }

    private void send(String action) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Npc", state.getInt("Npc"));
        tag.putString("Action", action);
        tag.putBoolean("Squad",squad);tag.putInt("Target",state.getInt("Target"));var point=NbtUtil.getPos(state,"Point");NbtUtil.putPos(tag,"Point",point);
        NbtTransfer.sendToServer(RoleService.CHANNEL_FOLLOWER_ACTION, tag);
    }

    @Override
    protected void build() {
        int w = Math.min(340, width - 20);
        int h = state.getString("State").equals("mine")?Math.min(height-16,248):168;
        int px = (width - w) / 2;
        int py = (height - h) / 2;
        UiPanel panel = ui.root().add(new UiPanel().title(Lang.gui("role.follower.title", state.getString("Name"))));
        panel.setBounds(px, py, w, h);
        int x = px + 10;
        int y = panel.contentTop() + 4;
        int inner = w - 20;
        String mode = state.getString("State");
        ItemStack item = NbtUtil.getItem(state, "HireItem");
        long price = state.getLong("HirePrice");
        int minutes = state.getInt("HireMinutes");

        if (mode.equals("taken")) {
            panel.add(new UiLabel(Lang.gui("role.follower.taken", state.getString("Owner"))).color(Theme.TEXT_DIM).wrap())
                    .setBounds(x, y, inner, 24);
            panel.add(new UiButton(Lang.gui("common.done"), this::onClose)).setBounds(x, py + h - Theme.CONTROL_HEIGHT - 10, inner, Theme.CONTROL_HEIGHT);
            return;
        }
        if (mode.equals("free")) {
            UiLabel offer = new UiLabel(Lang.gui("role.follower.offer")).color(Theme.TEXT).wrap();
            offer.setBounds(x, y, inner, 10);
            offer.setBounds(x, y, inner, offer.wrappedHeight());
            panel.add(offer);
            y += offer.getHeight() + 6;
            y = cost(panel, x, y, inner, item, price);
            panel.add(new UiLabel(minutes > 0 ? Lang.gui("role.follower.duration", minutes) : Lang.gui("role.follower.forever"))
                    .color(Theme.TEXT_DIM)).setBounds(x, y, inner, 10);
            y += 14;
            panel.add(new UiLabel(Lang.gui("trade.money", Currency.format(ClientFactions.balance()))).color(Theme.WARNING)).setBounds(x, y, inner, 10);
            int bw = (inner - 4) / 2;
            int by = py + h - Theme.CONTROL_HEIGHT - 10;
            panel.add(new UiButton(Lang.gui("common.cancel"), this::onClose).style(UiButton.Style.GHOST)).setBounds(x, by, bw, Theme.CONTROL_HEIGHT);
            panel.add(new UiButton(Lang.gui("role.follower.hire"), () -> send("hire")).style(UiButton.Style.PRIMARY))
                    .setEnabled(canAfford(item, price)).setBounds(x + bw + 4, by, inner - bw - 4, Theme.CONTROL_HEIGHT);
            return;
        }

        var body=panel.add(new com.ksorgh.yblknpc.client.gui.ui.UiScrollPanel());body.setBounds(x-2,y-2,inner+4,py+h-38-y);
        var form=new com.ksorgh.yblknpc.client.gui.ui.UiForm(body,"companion",x,y,inner);
        var roster=NbtUtil.getCompounds(state,"Followers",64);
        form.dropdown("selected",()->roster,row->Component.literal(row.getString("Name")+" #"+row.getInt("Id")),()->roster.stream().filter(row->row.getInt("Id")==state.getInt("Npc")).findFirst().orElse(null),row->{var request=new CompoundTag();request.putInt("Npc",row.getInt("Id"));request.putInt("Target",state.getInt("Target"));NbtUtil.putPos(request,"Point",NbtUtil.getPos(state,"Point"));NbtTransfer.sendToServer(com.ksorgh.yblknpc.role.NpcSquads.CHANNEL_MENU,request);});
        form.toggle("squad",()->squad,value->squad=value);y=form.y()+3;
        String order = state.getString("Order");
        body.add(new UiLabel(this::remainingText).color(Theme.TEXT_DIM)).setBounds(x, y, inner, 10);
        y += 16;
        int third = (inner - 8) / 3;
        orderButton(body, "follow", order, x, y, third);
        orderButton(body, "stay", order, x + third + 4, y, third);
        orderButton(body, "guard", order, x + (third + 4) * 2, y, inner - (third + 4) * 2);
        y += Theme.CONTROL_HEIGHT + 4;
        orderButton(body,"attack",order,x,y,third);orderButton(body,"home",order,x+third+4,y,third);orderButton(body,"leader",order,x+(third+4)*2,y,inner-(third+4)*2);y+=Theme.CONTROL_HEIGHT+4;
        body.add(new UiLabel(Lang.gui("role.follower.order." + order + ".hint")).color(Theme.TEXT_MUTED).wrap()).setBounds(x, y, inner, 20);
        y += 24;
        if (minutes > 0 && state.getLong("Remaining") >= 0) {
            y = cost(body, x, y, inner, item, price);
            body.add(new UiButton(Lang.gui("role.follower.extend", minutes), () -> send("extend")))
                    .setEnabled(canAfford(item, price)).setBounds(x, y, inner, Theme.CONTROL_HEIGHT);
        }
        panel.add(new UiButton(Lang.gui("common.done"),this::onClose)).setBounds(x,py+h-Theme.CONTROL_HEIGHT-10,(inner-4)/2,Theme.CONTROL_HEIGHT);
        panel.add(new UiButton(Lang.gui("role.follower.dismiss"), () -> {
            send("dismiss");
            onClose();
        }).style(UiButton.Style.DANGER)).setBounds(x+(inner+4)/2, py + h - Theme.CONTROL_HEIGHT - 10, (inner-4)/2, Theme.CONTROL_HEIGHT);
    }

    private void orderButton(com.ksorgh.yblknpc.client.gui.ui.UiContainer panel, String order, String current, int x, int y, int width) {
        panel.add(new UiButton(Lang.gui("role.follower.order." + order), () -> send(order)).style(UiButton.Style.SECONDARY)
                .selected(() -> order.equals(current))).setBounds(x, y, width, Theme.CONTROL_HEIGHT);
    }

    private int cost(com.ksorgh.yblknpc.client.gui.ui.UiContainer panel, int x, int y, int width, ItemStack item, long price) {
        int cx = x;
        if (!item.isEmpty()) {
            panel.add(new UiItemIcon(item)).setBounds(cx, y - 2, 18, 18);
            cx += 22;
        }
        Component text = price > 0 ? Lang.gui("role.price", Currency.format(price)) : item.isEmpty() ? Lang.gui("role.free") : Component.empty();
        panel.add(new UiLabel(text).color(Theme.WARNING)).setBounds(cx, y + 3, width - (cx - x), 10);
        return y + 22;
    }

    private Component remainingText() {
        long remaining = state.getLong("Remaining");
        if (remaining < 0) {
            return Lang.gui("role.follower.employed_forever");
        }
        long left = Math.max(0, remaining - (Util.getMillis() - receivedAt) / 1000L);
        return Lang.gui("role.follower.employed", String.format("%d:%02d:%02d", left / 3600, left / 60 % 60, left % 60));
    }

    private static boolean canAfford(ItemStack item, long price) {
        if (ClientFactions.balance() < price) {
            return false;
        }
        if (item.isEmpty() || Minecraft.getInstance().player == null) {
            return true;
        }
        int count = 0;
        for (ItemStack stack : Minecraft.getInstance().player.getInventory().items) {
            if (ItemStack.isSameItem(stack, item)) {
                count += stack.getCount();
            }
        }
        for (ItemStack stack : Minecraft.getInstance().player.getInventory().offhand) {
            if (ItemStack.isSameItem(stack, item)) {
                count += stack.getCount();
            }
        }
        return count >= item.getCount();
    }
}
