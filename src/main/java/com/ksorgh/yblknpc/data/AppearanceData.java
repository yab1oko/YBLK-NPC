package com.ksorgh.yblknpc.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.registries.BuiltInRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * The "Appearance" tab. The server only stores identifiers (file names, player names, URLs, entity type ids);
 * clients resolve them to textures and fall back to defaults when they cannot.
 */
public final class AppearanceData implements SectionData {
    public enum Model { STEVE, ALEX, ENTITY, IMPORTED }

    public enum SkinSource { DEFAULT, FILE, PLAYER, URL, RESOURCE }

    public enum TextureSource { DEFAULT, FILE, RESOURCE }

    public enum Pose { STANDING, SITTING, LYING, SNEAKING }

    public enum IdleAnimation { NONE, WAVE, LOOK_AROUND, CHEER, DANCE, THINK }

    /** Body parts with an adjustable custom rotation (degrees, x/y/z). */
    public enum Part { HEAD, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG }

    /** Hard limits of the stored size; the server config narrows them (default 0.1 - 10). */
    public static final float MIN_SCALE = 0.05F;
    public static final float MAX_SCALE = 20.0F;

    public Model model = Model.STEVE;
    /** Disguise entity type for {@link Model#ENTITY}. */
    public String entityType = "minecraft:zombie";
    /** Extra NBT for the disguise (e.g. a cat variant), as SNBT text. */
    public String entityNbt = "";
    public String importedModel = "";
    public final ModelAnimationData animations = new ModelAnimationData();
    public final ModelMobData mob = new ModelMobData();
    public final ModelAnimationProfile profile = new ModelAnimationProfile();
    public SkinSource skinSource = SkinSource.DEFAULT;
    /** File name in npc_skins, player name or URL, depending on {@link #skinSource}. */
    public String skin = "";
    public TextureSource textureSource = TextureSource.DEFAULT;
    /** File name in npc_textures/&lt;namespace&gt;/&lt;path&gt;/ of the disguise type. */
    public String texture = "";
    public float scale = 1.0F;
    public boolean glowing;
    public int glowColor = 0xFFFFFF;
    public boolean customNameColor;
    public int nameColor = 0xFFFFFF;
    public boolean factionNameColor = true;
    /** The NPC's faction is shown as a second line under its name. */
    public boolean factionTag = true;
    public Pose pose = Pose.STANDING;
    public IdleAnimation idle = IdleAnimation.NONE;
    public final RoutineData routine = new RoutineData();
    public boolean customPose;
    /** Per {@link Part}: x, y, z rotation in degrees. */
    public final float[][] rotations = new float[Part.values().length][3];

    public AppearanceData copy() {
        AppearanceData copy = new AppearanceData();
        copy.load(toTag());
        return copy;
    }

    @Nullable
    public EntityType<?> disguiseType() {
        if (model != Model.ENTITY) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(entityType);
        return id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id) ? BuiltInRegistries.ENTITY_TYPE.get(id) : null;
    }

    /** A built-in texture id such as {@code minecraft:textures/entity/zombie/husk.png}. */
    public static boolean isResourceId(String id) {
        return id.length() <= 256 && id.matches("[a-z0-9_.\\-]+:[a-z0-9_./\\-]+\\.png");
    }

    public static boolean isSafeFileName(String name) {
        return name.length() <= 96 && name.toLowerCase(Locale.ROOT).endsWith(".png")
                && name.matches("[A-Za-z0-9_.\\- ]+(/[A-Za-z0-9_.\\- ]+)?") && !name.contains("..");
    }

    @Override
    public void save(CompoundTag tag) {
        NbtUtil.putEnum(tag, "Model", model);
        tag.putString("EntityType", entityType);
        tag.putString("EntityNbt", entityNbt);
        tag.putString("ImportedModel", importedModel);
        tag.put("ModelAnimations", animations.toTag());
        tag.put("ModelMob", mob.toTag());
        tag.put("AnimationProfile", profile.toTag());
        NbtUtil.putEnum(tag, "SkinSource", skinSource);
        tag.putString("Skin", skin);
        NbtUtil.putEnum(tag, "TextureSource", textureSource);
        tag.putString("Texture", texture);
        tag.putFloat("Scale", scale);
        tag.putBoolean("Glowing", glowing);
        tag.putInt("GlowColor", glowColor);
        tag.putBoolean("CustomNameColor", customNameColor);
        tag.putInt("NameColor", nameColor);
        tag.putBoolean("FactionNameColor", factionNameColor);
        tag.putBoolean("FactionTag", factionTag);
        NbtUtil.putEnum(tag, "Pose", pose);
        NbtUtil.putEnum(tag, "Idle", idle);
        tag.put("Routine", routine.toTag());
        tag.putBoolean("CustomPose", customPose);
        CompoundTag parts = new CompoundTag();
        for (Part part : Part.values()) {
            float[] rotation = rotations[part.ordinal()];
            if (rotation[0] != 0 || rotation[1] != 0 || rotation[2] != 0) {
                parts.put(part.name().toLowerCase(Locale.ROOT), NbtUtil.floats(rotation));
            }
        }
        tag.put("Rotations", parts);
    }

    @Override
    public void load(CompoundTag tag) {
        model = NbtUtil.getEnum(tag, "Model", Model.STEVE);
        entityType = NbtUtil.getString(tag, "EntityType", "minecraft:zombie", 128);
        entityNbt = NbtUtil.getString(tag, "EntityNbt", "", 2048);
        importedModel = NbtUtil.getString(tag, "ImportedModel", "", 64);
        if (!importedModel.matches("[a-z0-9_-]{0,64}")) importedModel = "";
        animations.load(tag.getCompound("ModelAnimations"));
        if (model == Model.IMPORTED && !tag.getCompound("ModelAnimations").contains("AttackList")
                && animations.attacks.entries.isEmpty()) {
            String previous = animations.mappings.get(ModelAnimationData.State.ATTACK);
            if (previous != null && !previous.equals("-")) animations.attacks.entries.add(new AttackAnimations.Entry(previous));
        }
        mob.load(tag.getCompound("ModelMob"));
        profile.load(tag.getCompound("AnimationProfile"));
        if (!profile.type.equals(entityType) || !profile.variant.equals(entityNbt)) profile.clear();
        skinSource = NbtUtil.getEnum(tag, "SkinSource", SkinSource.DEFAULT);
        skin = NbtUtil.getString(tag, "Skin", "", 512);
        textureSource = NbtUtil.getEnum(tag, "TextureSource", TextureSource.DEFAULT);
        texture = NbtUtil.getString(tag, "Texture", "", 96);
        scale = NbtUtil.getFloat(tag, "Scale", 1.0F, MIN_SCALE, MAX_SCALE);
        glowing = tag.getBoolean("Glowing");
        glowColor = NbtUtil.getInt(tag, "GlowColor", 0xFFFFFF, 0, 0xFFFFFF);
        customNameColor = tag.getBoolean("CustomNameColor");
        nameColor = NbtUtil.getInt(tag, "NameColor", 0xFFFFFF, 0, 0xFFFFFF);
        factionNameColor = NbtUtil.getBool(tag, "FactionNameColor", true);
        factionTag = NbtUtil.getBool(tag, "FactionTag", true);
        pose = NbtUtil.getEnum(tag, "Pose", Pose.STANDING);
        idle = NbtUtil.getEnum(tag, "Idle", IdleAnimation.NONE);
        routine.load(tag.getCompound("Routine"));
        customPose = tag.getBoolean("CustomPose");
        CompoundTag parts = tag.getCompound("Rotations");
        for (Part part : Part.values()) {
            float[] stored = NbtUtil.getFloats(parts, part.name().toLowerCase(Locale.ROOT), 3);
            for (int axis = 0; axis < 3; axis++) {
                rotations[part.ordinal()][axis] = Math.max(-180.0F, Math.min(180.0F, stored[axis]));
            }
        }
        if (skinSource == SkinSource.FILE && !skin.isEmpty() && !isSafeFileName(skin)) {
            skin = "";
        }
        if (skinSource == SkinSource.RESOURCE && !isResourceId(skin)) {
            skin = "";
        }
        if (!texture.isEmpty() && (textureSource == TextureSource.RESOURCE ? !isResourceId(texture) : !isSafeFileName(texture))) {
            texture = "";
        }
    }
}
