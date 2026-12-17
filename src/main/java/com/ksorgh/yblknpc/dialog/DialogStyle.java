package com.ksorgh.yblknpc.dialog;

import com.ksorgh.yblknpc.data.NbtUtil;
import com.ksorgh.yblknpc.data.SectionData;
import net.minecraft.nbt.CompoundTag;

/** Presentation belongs to the tree. No client theme classes or texture bytes travel over the network. */
public final class DialogStyle implements SectionData {
    public enum Preset { CLASSIC, NORTH, RPG, NOVEL, BLOCK }
    public enum Frame { THEME, SOFT, GILT, PIXEL, RULE, FLAT, NONE }
    public enum Align { LEFT, CENTER, RIGHT }
    public enum Anchor { BOTTOM, MIDDLE, TOP }
    public enum Face { DEFAULT, BOLD, ITALIC, UNIFORM }
    public enum Dock { LEFT, CENTER, RIGHT, INSET_LEFT, INSET_RIGHT }
    public enum Grid { LIST, PAIRS }

    // -1 lets a classic dialog follow each viewer's UI theme.
    public static final class Box implements SectionData {
        public Frame frame;
        public int fill, edge, opacity;
        public String texture = "";

        void set(Frame kind, int background, int border, int alpha) {
            frame = kind;
            fill = background;
            edge = border;
            opacity = alpha;
            texture = "";
        }

        @Override public void save(CompoundTag t) {
            NbtUtil.putEnum(t, "Frame", frame);
            t.putInt("Fill", fill);
            t.putInt("Edge", edge);
            t.putInt("Opacity", opacity);
            if (!texture.isEmpty()) t.putString("Texture", texture);
        }

        @Override public void load(CompoundTag t) {
            frame = NbtUtil.getEnum(t, "Frame", frame);
            fill = color(t, "Fill", fill);
            edge = color(t, "Edge", edge);
            opacity = NbtUtil.getInt(t, "Opacity", opacity, -1, 100);
            texture = NbtUtil.getString(t, "Texture", "", 256);
        }
    }

    public Preset preset;
    public final Box panel = new Box(), portrait = new Box(), reply = new Box();
    public Anchor anchor;
    public Align align, replyAlign;
    public Dock dock;
    public Grid grid;
    public Face face;
    public int width, minHeight, offsetX, offsetY, padding, dim;
    public int portraitWidth, portraitHeight, portraitX, portraitY;
    public int buttonWidth, buttonHeight, gap, speed, scale;
    public int nameColor, textColor, buttonColor, hoverColor;
    public boolean numbers, name, shadow;
    public String partner = "";
    public final DialogLayout layout = new DialogLayout();

    public DialogStyle() { reset(Preset.CLASSIC); }

    public void reset(Preset next) {
        layout.clear();
        partner = "";
        preset = next;
        anchor = Anchor.BOTTOM;
        align = Align.CENTER;
        replyAlign = Align.LEFT;
        dock = Dock.LEFT;
        grid = Grid.LIST;
        face = Face.DEFAULT;
        width = 440; minHeight = offsetX = offsetY = 0;
        padding = 12; dim = 63;
        portraitWidth = portraitHeight = portraitX = portraitY = 0;
        buttonWidth = 100; buttonHeight = 18; gap = 2;
        speed = 70; scale = 100;
        nameColor = textColor = buttonColor = hoverColor = -1;
        numbers = name = true;
        shadow = false;
        panel.set(Frame.THEME, -1, -1, -1);
        portrait.set(Frame.THEME, -1, -1, -1);
        reply.set(Frame.SOFT, -1, -1, -1);
        switch (next) {
            case CLASSIC -> {}
            case NORTH -> {
                width = 332; align = Align.RIGHT; dock = Dock.RIGHT;
                padding = 12; dim = 74; gap = 2; speed = 0; shadow = true; numbers = false;
                portraitHeight = 100;
                nameColor = 0xD8CFB6; textColor = 0xF5F4EB;
                buttonColor = 0xD5D5D0; hoverColor = 0xFFFFFF;
                panel.set(Frame.RULE, 0x101419, 0xB1B7B7, 45);
                reply.set(Frame.RULE, 0x0C1116, 0xCBD9D9, 15);
            }
            case RPG -> {
                width = 474; minHeight = 144; dock = Dock.INSET_LEFT;
                padding = 12; dim = 56; gap = 3; buttonHeight = 21; speed = 48;
                portraitWidth = 113; portraitHeight = 134;
                nameColor = 0xFFE0A0; textColor = 0xFFF0D0;
                buttonColor = 0xFFE7B7; hoverColor = 0xFFE191;
                panel.set(Frame.GILT, 0x251A1C, 0xDFAF5D, 97);
                portrait.set(Frame.GILT, 0x42302A, 0xBC8B47, 100);
                reply.set(Frame.GILT, 0x483027, 0x98683D, 97);
            }
            case NOVEL -> {
                width = 570; minHeight = 109; padding = 13; dim = 42;
                portraitHeight = 224; portraitWidth = 234;
                grid = Grid.PAIRS; numbers = false; gap = 5; buttonHeight = 22;
                nameColor = 0xFFDEEF; textColor = 0xFCF7FF;
                buttonColor = 0xEEE9FF; hoverColor = 0xFFC9DF;
                panel.set(Frame.SOFT, 0x201B42, 0xBBABFC, 88);
                portrait.set(Frame.NONE, -1, -1, 0);
                reply.set(Frame.SOFT, 0x493E72, 0x8879B2, 94);
            }
            case BLOCK -> {
                width = 398; dock = Dock.INSET_RIGHT; portraitWidth = 88; portraitHeight = 104;
                nameColor = 0x34291D; textColor = 0x303030;
                buttonColor = 0xFFFFFF; hoverColor = 0xFFFFA0;
                padding = 9; buttonHeight = 20; dim = 50;
                panel.set(Frame.PIXEL, 0xC6C6C6, 0x181818, 100);
                portrait.set(Frame.PIXEL, 0x858585, 0x363636, 100);
                reply.set(Frame.PIXEL, 0x64666A, 0x181818, 100);
            }
        }
    }

    private static int color(CompoundTag t, String key, int fallback) {
        return NbtUtil.getInt(t, key, fallback, -1, 0xFFFFFF);
    }

    @Override public void save(CompoundTag t) {
        NbtUtil.putEnum(t, "Preset", preset);
        NbtUtil.putEnum(t, "Anchor", anchor);
        NbtUtil.putEnum(t, "Align", align);
        NbtUtil.putEnum(t, "Dock", dock);
        NbtUtil.putEnum(t, "Grid", grid);
        NbtUtil.putEnum(t, "ReplyAlign", replyAlign);
        NbtUtil.putEnum(t, "Face", face);
        t.put("Panel", panel.toTag());
        t.put("Portrait", portrait.toTag());
        t.put("Reply", reply.toTag());
        if (!layout.isEmpty()) t.put("Layout",layout.toTag());
        if (!partner.isEmpty()) t.putString("Partner", partner);
        t.putInt("Width", width);
        t.putInt("MinHeight", minHeight);
        t.putInt("X", offsetX);
        t.putInt("Y", offsetY);
        t.putInt("Padding", padding);
        t.putInt("Dim", dim);
        t.putInt("PortraitWidth", portraitWidth);
        t.putInt("PortraitHeight", portraitHeight);
        t.putInt("PortraitX", portraitX);
        t.putInt("PortraitY", portraitY);
        t.putInt("ButtonWidth", buttonWidth);
        t.putInt("ButtonHeight", buttonHeight);
        t.putInt("Gap", gap);
        t.putInt("Speed", speed);
        t.putInt("Scale", scale);
        t.putInt("NameColor", nameColor);
        t.putInt("TextColor", textColor);
        t.putInt("ButtonColor", buttonColor);
        t.putInt("HoverColor", hoverColor);
        t.putBoolean("Numbers", numbers);
        t.putBoolean("Name", name);
        t.putBoolean("Shadow", shadow);
    }

    @Override public void load(CompoundTag t) {
        reset(NbtUtil.getEnum(t, "Preset", Preset.CLASSIC));
        anchor = NbtUtil.getEnum(t, "Anchor", anchor);
        align = NbtUtil.getEnum(t, "Align", align);
        dock = NbtUtil.getEnum(t, "Dock", dock);
        grid = NbtUtil.getEnum(t, "Grid", grid);
        replyAlign = NbtUtil.getEnum(t, "ReplyAlign", replyAlign);
        face = NbtUtil.getEnum(t, "Face", face);
        panel.load(t.getCompound("Panel"));
        portrait.load(t.getCompound("Portrait"));
        reply.load(t.getCompound("Reply"));
        layout.load(t.getCompound("Layout"));
        partner = NbtUtil.getString(t, "Partner", "", 256);
        width = NbtUtil.getInt(t, "Width", width, 220, 800);
        minHeight = NbtUtil.getInt(t, "MinHeight", minHeight, 0, 360);
        offsetX = NbtUtil.getInt(t, "X", 0, -320, 320);
        offsetY = NbtUtil.getInt(t, "Y", 0, -240, 240);
        padding = NbtUtil.getInt(t, "Padding", padding, 6, 24);
        dim = NbtUtil.getInt(t, "Dim", dim, 0, 100);
        portraitWidth = NbtUtil.getInt(t, "PortraitWidth", portraitWidth, 0, 400);
        portraitHeight = NbtUtil.getInt(t, "PortraitHeight", portraitHeight, 0, 360);
        portraitX = NbtUtil.getInt(t, "PortraitX", 0, -300, 300);
        portraitY = NbtUtil.getInt(t, "PortraitY", 0, -240, 240);
        buttonWidth = NbtUtil.getInt(t, "ButtonWidth", buttonWidth, 50, 100);
        buttonHeight = NbtUtil.getInt(t, "ButtonHeight", buttonHeight, 15, 42);
        gap = NbtUtil.getInt(t, "Gap", gap, 0, 14);
        speed = NbtUtil.getInt(t, "Speed", speed, 0, 200);
        scale = NbtUtil.getInt(t, "Scale", scale, 80, 150);
        nameColor = color(t, "NameColor", nameColor);
        textColor = color(t, "TextColor", textColor);
        buttonColor = color(t, "ButtonColor", buttonColor);
        hoverColor = color(t, "HoverColor", hoverColor);
        numbers = NbtUtil.getBool(t, "Numbers", numbers);
        name = NbtUtil.getBool(t, "Name", name);
        shadow = NbtUtil.getBool(t, "Shadow", shadow);
    }
}
