package com.ksorgh.yblknpc.platform;

import java.lang.reflect.Field;

public final class AnimationFields {
    private AnimationFields() {}
    public static Field find(Class<?> owner, String key) {
        var mapper = net.fabricmc.loader.api.FabricLoader.getInstance().getMappingResolver();
        String name = switch (key) {
            case "f_27703_" -> mapper.mapFieldName("intermediary", "net.minecraft.class_4466", "field_20353", "Lnet/minecraft/class_2940;");
            case "f_28830_" -> mapper.mapFieldName("intermediary", "net.minecraft.class_1439", "field_6762", "I");
            case "f_29649_" -> mapper.mapFieldName("intermediary", "net.minecraft.class_1463", "field_6851", "I");
            case "f_32216_" -> mapper.mapFieldName("intermediary", "net.minecraft.class_1545", "field_7216", "Lnet/minecraft/class_2940;");
            case "f_32804_" -> mapper.mapFieldName("intermediary", "net.minecraft.class_1577", "field_7282", "I");
            case "f_32807_" -> mapper.mapFieldName("intermediary", "net.minecraft.class_1577", "field_7290", "Lnet/minecraft/class_2940;");
            case "f_33320_" -> mapper.mapFieldName("intermediary", "net.minecraft.class_1584", "field_7303", "I");
            case "f_33401_" -> mapper.mapFieldName("intermediary", "net.minecraft.class_1606", "field_7346", "Lnet/minecraft/class_2940;");
            case "f_33720_" -> mapper.mapFieldName("intermediary", "net.minecraft.class_1617", "field_7373", "Lnet/minecraft/class_2940;");
            case "f_34199_" -> mapper.mapFieldName("intermediary", "net.minecraft.class_5136", "field_23732", "I");
            case "f_34483_" -> mapper.mapFieldName("intermediary", "net.minecraft.class_4760", "field_22368", "I");
            default -> throw new IllegalArgumentException("Unknown animation field " + key);
        };
        try {
            var field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException ex) {
            throw new IllegalStateException("Missing animation field " + owner.getName() + "." + name, ex);
        }
    }
}
