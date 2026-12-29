package com.example.garagedoors;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.DyeColor;

import java.util.Random;

/** Окна только для клиента. */
public final class Screens {
    static void paint() {
        Minecraft.getInstance().setScreen(new Paint());
    }

    static void open(Net.Open m) {
        Minecraft.getInstance().setScreen(m.part() < 0 ? new Duplicate(m.seed()) : new Pick(m.seed()));
    }

    private static void click(float pitch) {
        if (Minecraft.getInstance().player != null)
            Minecraft.getInstance().player.playSound(SoundEvents.LEVER_CLICK, 0.6F, pitch);
    }

    private static final class Paint extends Screen {
        Paint() {
            super(Component.literal("Выберите цвет"));
        }

        @Override
        protected void init() {
            for (int i = 0; i < 16; i++) {
                final int color = i;
                addRenderableWidget(Button.builder(PaintBrushItem.colorName(i), b -> {
                    Net.toServer(new Net.Color(color));
                    onClose();
                }).bounds(width / 2 - 154 + (i % 2) * 156, height / 2 - 92 + (i / 2) * 23, 152, 20).build());
            }
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
            renderBackground(g);
            g.drawCenteredString(font, title, width / 2, height / 2 - 108, 0xFFFFFF);
            super.render(g, mouseX, mouseY, partial);
            for (int i = 0; i < 16; i++) { // образец цвета
                float[] c = DyeColor.byId(i).getTextureDiffuseColors();
                int rgb = 0xFF000000 | (int) (c[0] * 255) << 16 | (int) (c[1] * 255) << 8 | (int) (c[2] * 255);
                int x = width / 2 - 154 + (i % 2) * 156, y = height / 2 - 92 + (i / 2) * 23;
                g.fill(x + 4, y + 4, x + 16, y + 16, rgb);
            }
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    /** Общее для мини-игр: пробел или левая кнопка мыши. */
    private abstract static class Game extends Screen {
        private boolean done;

        Game(String title) {
            super(Component.literal(title));
        }

        abstract void press();

        void release() {
        }

        void finish(boolean success) {
            if (done) return;
            done = true;
            Net.toServer(new Net.Result(success));
            onClose();
        }

        @Override
        public boolean keyPressed(int key, int scan, int mods) {
            if (key == 32) {
                press();
                return true;
            }
            return super.keyPressed(key, scan, mods);
        }

        @Override
        public boolean keyReleased(int key, int scan, int mods) {
            if (key == 32) {
                release();
                return true;
            }
            return super.keyReleased(key, scan, mods);
        }

        @Override
        public boolean mouseClicked(double x, double y, int button) {
            if (button == 0) press();
            return true;
        }

        @Override
        public boolean mouseReleased(double x, double y, int button) {
            if (button == 0) release();
            return true;
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    /** 6 штифтов в тайном порядке. Отпускать, пока нужный штифт светится. 6 ошибок - отмычка сломана. */
    private static final class Pick extends Game {
        private static final int PINS = 6;
        private final int[] order = new int[PINS];
        private final float[] target = new float[PINS];
        private final boolean[] set = new boolean[PINS];
        private int selected, step, mistakes;
        private float lift;
        private boolean raising;

        Pick(long seed) {
            super("Взлом замка");
            Random r = new Random(seed);
            for (int i = 0; i < PINS; i++) order[i] = i;
            for (int i = PINS - 1; i > 0; i--) {
                int j = r.nextInt(i + 1), t = order[i];
                order[i] = order[j];
                order[j] = t;
            }
            for (int i = 0; i < PINS; i++) target[i] = 0.35F + r.nextFloat() * 0.5F;
        }

        private boolean sweet() {
            return order[step] == selected && Math.abs(lift - target[selected]) <= 0.09F;
        }

        @Override
        void press() {
            if (!set[selected]) raising = true;
        }

        @Override
        void release() {
            if (!raising) return;
            raising = false;
            if (sweet()) {
                set[selected] = true;
                click(1.8F);
                if (++step == PINS) {
                    finish(true);
                    return;
                }
            } else if (lift > 0.15F) {
                mistake();
            }
            lift = 0;
        }

        private void mistake() {
            raising = false;
            lift = 0;
            step = 0;
            for (int i = 0; i < PINS; i++) set[i] = false;
            click(0.5F);
            if (++mistakes >= 6) finish(false);
        }

        @Override
        public void tick() {
            if (!raising) return;
            boolean before = sweet();
            lift += 0.045F;
            if (!before && sweet()) click(1.2F);
            if (lift >= 1F) mistake();
        }

        @Override
        public boolean keyPressed(int key, int scan, int mods) {
            if (!raising && (key == 65 || key == 263)) selected = Math.max(0, selected - 1);
            if (!raising && (key == 68 || key == 262)) selected = Math.min(PINS - 1, selected + 1);
            return super.keyPressed(key, scan, mods);
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
            renderBackground(g);
            int left = width / 2 - 90, bottom = height / 2 + 45;
            g.fill(left - 10, bottom - 100, left + 190, bottom + 12, 0xFF3A3D42);
            for (int i = 0; i < PINS; i++) {
                int x = left + i * 30 + 5;
                float h = set[i] ? target[i] : i == selected ? lift : 0;
                int y = bottom - 20 - (int) (h * 70);
                int color = set[i] ? 0xFF55CC55 : i == selected && raising && sweet() ? 0xFFFFDD33 : 0xFFC8C8C8;
                g.fill(x, bottom - 95, x + 20, bottom, 0xFF17181A);
                g.fill(x + 3, y, x + 17, y + 20, color);
                if (i == selected) g.fill(x, bottom + 3, x + 20, bottom + 7, 0xFFFFFFFF);
            }
            g.drawCenteredString(font, title, width / 2, bottom - 118, 0xFFFFFF);
            g.drawCenteredString(font, "A/D - штифт, держать пробел или мышь, отпустить на жёлтом", width / 2, bottom + 18, 0xAAAAAA);
            g.drawCenteredString(font, "Ошибки: " + mistakes + " / 6", width / 2, bottom + 30, 0xFF7777);
            super.render(g, mouseX, mouseY, partial);
        }
    }

    /** Нарезать 5 зубцов ключа: нажать, когда резец в зелёной зоне. */
    private static final class Duplicate extends Game {
        private final float[] target = new float[5];
        private final Random random;
        private float phase, pos, speed = 0.09F;
        private int step, mistakes;

        Duplicate(long seed) {
            super("Нарезка ключа");
            random = new Random(seed);
            for (int i = 0; i < 5; i++) target[i] = 0.15F + random.nextFloat() * 0.7F;
        }

        @Override
        public void tick() {
            phase += speed + step * 0.02F;
            pos = 0.5F + 0.5F * (float) Math.sin(phase);
        }

        @Override
        void press() {
            if (Math.abs(pos - target[step]) <= 0.09F) {
                click(1.6F);
                if (++step == 5) finish(true);
            } else {
                click(0.5F);
                step = 0;
                if (++mistakes >= 3) finish(false);
            }
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
            renderBackground(g);
            int left = width / 2 - 80, top = height / 2 - 45;
            g.fill(left - 14, top - 8, left + 170, top + 98, 0xFF3A3D42);
            for (int i = 0; i < 5; i++) {
                int x = left + i * 28;
                g.fill(x, top, x + 20, top + 90, 0xFFD6B040);
                int y = top + (int) (target[i] * 90);
                if (i < step) g.fill(x, top, x + 20, y, 0xFF3A3D42);
                if (i == step) {
                    g.fill(x, y - 8, x + 20, y + 8, 0x9055CC55);
                    int c = top + (int) (pos * 90);
                    g.fill(x - 4, c - 1, x + 24, c + 2, 0xFFFFFFFF);
                }
            }
            g.drawCenteredString(font, title, width / 2, top - 24, 0xFFFFFF);
            g.drawCenteredString(font, "Пробел или мышь, когда резец в зелёной зоне", width / 2, top + 106, 0xAAAAAA);
            g.drawCenteredString(font, "Ошибки: " + mistakes + " / 3", width / 2, top + 118, 0xFF7777);
            super.render(g, mouseX, mouseY, partial);
        }
    }
}
