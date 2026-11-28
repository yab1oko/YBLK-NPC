package com.ksorgh.yblknpc.role;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;
import com.ksorgh.yblknpc.data.NbtUtil;

import java.util.UUID;

/** Who hired a follower, until when, and what it was told to do. */
public final class HireState {
    public enum Order { FOLLOW, STAY, GUARD, ATTACK, RETURN_HOME }

    public final UUID owner;
    public String ownerName;
    /** Real time (epoch millis) the hire ends; 0 = until dismissed. */
    public long until;
    public Order order = Order.FOLLOW;
    public BlockPos post;
    public float postYaw;
    public BlockPos home;
    @Nullable public UUID leader;
    public int formationSlot;

    public HireState(UUID owner, String ownerName, BlockPos post) {
        this.owner = owner;
        this.ownerName = ownerName;
        this.post = post;
        this.home = post;
    }

    public boolean expired() {
        return until > 0 && System.currentTimeMillis() >= until;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Owner", owner);
        tag.putString("OwnerName", ownerName);
        tag.putLong("Until", until);
        NbtUtil.putEnum(tag, "Order", order);
        NbtUtil.putPos(tag, "Post", post);
        tag.putFloat("PostYaw", postYaw);
        NbtUtil.putPos(tag,"Home",home);if(leader!=null)tag.putUUID("Leader",leader);tag.putInt("FormationSlot",formationSlot);
        return tag;
    }

    @Nullable
    public static HireState load(CompoundTag tag) {
        if (!tag.hasUUID("Owner")) {
            return null;
        }
        BlockPos post = NbtUtil.getPos(tag, "Post");
        HireState state = new HireState(tag.getUUID("Owner"), NbtUtil.getString(tag, "OwnerName", "", 64),
                post != null ? post : BlockPos.ZERO);
        state.until = Math.max(0, tag.getLong("Until"));
        state.order = NbtUtil.getEnum(tag, "Order", Order.FOLLOW);
        state.postYaw = tag.getFloat("PostYaw");
        var home=NbtUtil.getPos(tag,"Home");state.home=home==null?state.post:home;state.leader=tag.hasUUID("Leader")?tag.getUUID("Leader"):null;state.formationSlot=NbtUtil.getInt(tag,"FormationSlot",0,0,63);
        return state;
    }
}
