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
    private boolean shipTab;
    private int destinationX, destinationZ, spacing;
    private String formation = "wedge";

    public FollowerScreen(CompoundTag state) {
        super(Component.literal(state.getString("Name")), null);
        update(state);
    }

    public void update(CompoundTag state) {
        var ship = state.getCompound("ShipOrders");
        if (this.state == null || this.state.getInt("Npc") != state.getInt("Npc") || !ship.hasUUID("Ship")
                || !this.state.getCompound("ShipOrders").hasUUID("Ship")
                || !ship.getUUID("Ship").equals(this.state.getCompound("ShipOrders").getUUID("Ship"))) {
            shipTab = ship.getBoolean("Assigned");
            var point = net.minecraft.core.BlockPos.of(ship.getLong(ship.contains("Goal") ? "Goal" : "Chart"));
            if (!ship.contains("Goal") && !ship.contains("Chart") && Minecraft.getInstance().player != null)
                point = Minecraft.getInstance().player.blockPosition();
            destinationX = point.getX();
            destinationZ = point.getZ();
        } else if (ship.contains("Goal") && !state.contains("ShipError")) {
            var point = net.minecraft.core.BlockPos.of(ship.getLong("Goal"));
            destinationX = point.getX();
            destinationZ = point.getZ();
        }
        spacing = ship.getInt("Spacing");
        formation = ship.getString("Formation");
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
        var roster=NbtUtil.getCompounds(state,"Followers",64);
        boolean fleet=roster.stream().anyMatch(row->row.contains("Vessel"));
        int h = state.getString("State").equals("mine")
                ? Math.min(height-16,270+(fleet ? Theme.CONTROL_HEIGHT+6 : 0)) : 168;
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
        form.dropdown("selected",()->roster,row->Component.literal(row.getString("Name")+(row.contains("Vessel") ? " · "+row.getString("Vessel") : " #"+row.getInt("Id"))),()->roster.stream().filter(row->row.getInt("Id")==state.getInt("Npc")).findFirst().orElse(null),row->{var request=new CompoundTag();request.putInt("Npc",row.getInt("Id"));request.putInt("Target",state.getInt("Target"));NbtUtil.putPos(request,"Point",NbtUtil.getPos(state,"Point"));NbtTransfer.sendToServer(com.ksorgh.yblknpc.role.NpcSquads.CHANNEL_MENU,request);});
        if (fleet) {
            var button=new UiButton(Lang.gui("port.fleet"),()->{
                var request=new CompoundTag();
                request.putString("Op","refresh");
                NbtTransfer.sendToServer(com.ksorgh.yblknpc.role.PortOffice.FLEET_CHANNEL,request);
            });
            body.add(button).setBounds(x,form.y()+2,inner,Theme.CONTROL_HEIGHT);
            form=new com.ksorgh.yblknpc.client.gui.ui.UiForm(body,"companion",x,form.y()+Theme.CONTROL_HEIGHT+6,inner);
        }
        if (state.contains("ShipOrders")) {
            y = form.y()+2;
            var ship = state.getCompound("ShipOrders");
            var title = shipTab ? Lang.gui("captain.back") : Lang.gui("captain.open",ship.getString("VesselName"));
            body.add(new UiButton(title, () -> { shipTab = !shipTab; rebuild(); }))
                .setBounds(x,y,inner,Theme.CONTROL_HEIGHT);
            y += Theme.CONTROL_HEIGHT+5;
            if (shipTab) {
                shipControls(body,ship,x,y,inner);
                panel.add(new UiButton(Lang.gui("common.done"),this::onClose))
                    .setBounds(x,py+h-Theme.CONTROL_HEIGHT-10,inner,Theme.CONTROL_HEIGHT);
                return;
            }
            form = new com.ksorgh.yblknpc.client.gui.ui.UiForm(body,"companion",x,y,inner);
        }
        form.toggle("squad",()->squad,value->squad=value);y=form.y()+3;
        if (!state.contains("ShipOrders") && state.contains("ShipError")) {
            body.add(new UiLabel(Lang.gui("captain."+state.getString("ShipError"))).color(Theme.WARNING).wrap())
                .setBounds(x,y,inner,24);
            y += 26;
        }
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

    private void shipOrder(String order) {
        var request = new CompoundTag();
        request.putInt("Npc",state.getInt("Npc"));
        request.putString("Action","ship");
        request.putString("Order",order);
        request.putUUID("Ship",state.getCompound("ShipOrders").getUUID("Ship"));
        var ship=state.getCompound("ShipOrders");
        if (ship.hasUUID("Flagship")) request.putUUID("Flagship",ship.getUUID("Flagship"));
        request.putInt("Spacing",spacing);
        request.putString("Formation",formation);
        request.putInt("X",destinationX);
        request.putInt("Z",destinationZ);
        NbtTransfer.sendToServer(RoleService.CHANNEL_FOLLOWER_ACTION,request);
    }

    private void shipControls(com.ksorgh.yblknpc.client.gui.ui.UiContainer body, CompoundTag ship,
                              int x, int y, int width) {
        var status = Lang.gui("captain."+ship.getString("Status"));
        body.add(new UiLabel(Lang.gui("captain.title",ship.getString("VesselName"),status)).wrap())
            .setBounds(x,y,width,22);
        y += 23;
        if (state.contains("ShipError")) {
            body.add(new UiLabel(Lang.gui("captain."+state.getString("ShipError"))).color(Theme.WARNING).wrap())
                .setBounds(x,y,width,24);
            y += 26;
        }
        int half = (width-4)/2;
        if (ship.getBoolean("Fleets") && ship.getBoolean("Assigned"))
            y = fleetControls(body,ship,x,y,width);
        if (ship.getBoolean("Assigned")) {
            body.add(new UiButton(Lang.gui("captain.escort"),()->shipOrder("escort")))
                .setBounds(x,y,width,Theme.CONTROL_HEIGHT);
            y+=Theme.CONTROL_HEIGHT+5;
            body.add(new UiButton(Lang.gui("captain.stop"),()->shipOrder("stop")))
                .setBounds(x,y,half,Theme.CONTROL_HEIGHT);
            body.add(new UiButton(Lang.gui("captain.take"),()->shipOrder("take")))
                .setBounds(x+half+4,y,half,Theme.CONTROL_HEIGHT);
        } else {
            String order = ship.getBoolean("Aboard") ? "leave" : "board";
            body.add(new UiButton(Lang.gui("captain."+order),()->shipOrder(order)))
                .setBounds(x,y,width,Theme.CONTROL_HEIGHT);
            if (ship.getBoolean("Boarding")) {
                y+=Theme.CONTROL_HEIGHT+5;
                boolean shot=ship.getBoolean("CrewShot");
                if(shot)body.add(new UiButton(Lang.gui("captain.crew_shot"),()->shipOrder("crew_shot")))
                    .setBounds(x,y,half,Theme.CONTROL_HEIGHT);
                body.add(new UiButton(Lang.gui("captain.boarding"),()->shipOrder("boarding")))
                    .setBounds(shot?x+half+4:x,y,shot?half:width,Theme.CONTROL_HEIGHT);
            }
            if (!ship.getBoolean("Delegate")) return;
            if (ship.getBoolean("Fleets")) {
                y += Theme.CONTROL_HEIGHT+5;
                body.add(new UiButton(Lang.gui("fleet.delegate"),()->shipOrder("delegate")))
                    .setBounds(x,y,width,Theme.CONTROL_HEIGHT);
            }
        }
        y += Theme.CONTROL_HEIGHT+5;
        if (ship.contains("Chart")) {
            var point = net.minecraft.core.BlockPos.of(ship.getLong("Chart"));
            body.add(new UiButton(Lang.gui("captain.chart",point.getX(),point.getZ()),()->shipOrder("chart")))
                .setBounds(x,y,width,Theme.CONTROL_HEIGHT);
            y += Theme.CONTROL_HEIGHT+5;
        }
        var coords = new com.ksorgh.yblknpc.client.gui.ui.UiForm(body,"captain",x,y,width);
        coords.integer("x",-29999999,29999999,()->destinationX,value->destinationX=value);
        coords.integer("z",-29999999,29999999,()->destinationZ,value->destinationZ=value);
        body.add(new UiButton(Lang.gui("captain.sail"),()->shipOrder("sail")).style(UiButton.Style.PRIMARY))
            .setBounds(x,coords.y()+3,width,Theme.CONTROL_HEIGHT);
    }

    private int fleetControls(com.ksorgh.yblknpc.client.gui.ui.UiContainer body, CompoundTag ship,
                              int x, int y, int width) {
        int half=(width-4)/2, step=Theme.CONTROL_HEIGHT+4;
        boolean member=ship.getInt("Slot")>0;
        if (!ship.hasUUID("Flagship")) {
            if (member) {
                body.add(new UiButton(Lang.gui("fleet.leave"),()->shipOrder("fleet_leave")))
                    .setBounds(x,y,width,Theme.CONTROL_HEIGHT);
                y+=step;
            } else {
                body.add(new UiLabel(Lang.gui("fleet.hint")).color(Theme.TEXT_DIM).wrap()).setBounds(x,y,width,25);
                y+=26;
            }
            return y;
        }
        if (ship.getBoolean("OtherFleet")) {
            body.add(new UiButton(Lang.gui("fleet.move"),()->shipOrder("fleet_move")))
                .setBounds(x,y,width,Theme.CONTROL_HEIGHT);
            return y+step;
        }
        var header=Lang.gui("fleet.title",ship.getString("FlagName"),ship.getInt("FleetSize"),ship.getInt("EffectiveGap"));
        if (member) header.append(" · №"+ship.getInt("Slot"));
        body.add(new UiLabel(header).color(Theme.TEXT_DIM).wrap()).setBounds(x,y,width,22);
        y+=23;
        String action=member ? "leave" : "join";
        body.add(new UiButton(Lang.gui("fleet."+action),()->shipOrder("fleet_"+action))).setBounds(x,y,half,Theme.CONTROL_HEIGHT);
        body.add(new UiButton(Lang.gui("fleet.all"),()->shipOrder("fleet_all"))).setBounds(x+half+4,y,half,Theme.CONTROL_HEIGHT);
        y+=step;
        if (ship.getInt("FleetSize")==0) return y;
        int i=0;
        for (String shape:java.util.List.of("wedge","pairs","column","line")) {
            body.add(new UiButton(Lang.gui("fleet."+shape),()->{ formation=shape; shipOrder("fleet_shape"); })
                .style(UiButton.Style.SECONDARY).selected(()->shape.equals(formation)))
                .setBounds(x+(i%2)*(half+4),y+(i/2)*step,half,Theme.CONTROL_HEIGHT);
            i++;
        }
        y+=2*step;
        var form = new com.ksorgh.yblknpc.client.gui.ui.UiForm(body,"fleet",x,y,width);
        form.integer("spacing",12,28,()->spacing,value->spacing=value);
        y=form.y()+2;
        body.add(new UiButton(Lang.gui("fleet.apply"),()->shipOrder("fleet_shape"))).setBounds(x,y,half,Theme.CONTROL_HEIGHT);
        boolean paused=ship.getBoolean("Paused");
        body.add(new UiButton(Lang.gui(paused?"fleet.resume":"fleet.pause"),()->shipOrder(paused?"fleet_resume":"fleet_pause")))
            .setBounds(x+half+4,y,half,Theme.CONTROL_HEIGHT);
        y+=step;
        body.add(new UiButton(Lang.gui("fleet.disband"),()->shipOrder("fleet_disband")).style(UiButton.Style.DANGER))
            .setBounds(x,y,width,Theme.CONTROL_HEIGHT);
        return y+step+4;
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
