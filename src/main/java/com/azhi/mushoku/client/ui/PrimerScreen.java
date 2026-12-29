package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.runtime.SpellBook;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import static com.azhi.mushoku.client.ui.MagicUi.*;

final class PrimerScreen extends PaperScreen {
    private final SpellBook book;
    private SpellView.Entry entry;
    private boolean narrow, right;

    PrimerScreen(SpellBook book) {
        super(book.getDescription());
        this.book = book;
    }

    private int rightPage() { return narrow ? left : left + w / 2; }
    private int pageWidth() { return narrow ? w : w / 2; }

    @Override protected void init() {
        narrow = width < 390;
        layout(narrow ? 254 : 474);
        entry = view == null ? null : view.find(book.spellId())
                .filter(spell -> spell.school() == book.school()).orElse(null);
        if (!narrow || entry == null) {
            right = false;
            return;
        }
        button(left + 16, top + h - 27, 58, 16, text("previous"), false, () -> turnPage(false)).active = right;
        button(left + w - 74, top + h - 27, 58, 16, text("next"), false, () -> turnPage(true)).active = !right;
    }

    private void turnPage(boolean showArt) {
        right = showArt;
        refresh();
    }

    @Override void paint(GuiGraphics g) {
        if (!narrow) {
            g.fill(left + w/2 - 2, top + 6, left + w/2 + 2, top + h - 6, 0xffbaac8c);
            g.vLine(left + w/2 + 2, top + 6, top + h - 7, 0xfff5eacf);
        }
        if (!narrow || !right) {
            int x = left + 18, y = top + 22;
            image(g, BOOKMARK, left + pageWidth() - 32, top + 5, 12, 26, 22, 44);
            line(g, text("textbook", label(book.school())), x, y);
            if (entry != null) {
                var name = Component.translatable(entry.name());
                float scale = Math.min(1.5f, (float) (pageWidth() - 36) / Math.max(1, font.width(name)));
                g.pose().pushPose();
                g.pose().translate(x, y + 24, 0);
                g.pose().scale(scale, scale, 1);
                line(g, name, 0, 0);
                g.pose().popPose();
                line(g, text("school_rank", label(entry.school()), label(entry.rank())), x, y + 51);
                g.hLine(x, left + pageWidth() - 18, y + 70, RULE);
                description(g, entry, x, y + 78, pageWidth() - 37, top + h - (narrow ? 50 : 30));
            } else line(g, text(view == null ? "sync" : "empty_book"), x, y + 48);
            line(g, text("panel_hint", PANEL.getTranslatedKeyMessage()), x, top + h - (narrow ? 44 : 24));
        }
        if (entry != null && (!narrow || right)) {
            int cx = rightPage() + pageWidth()/2;
            int size = Math.min(100, h - 126);
            var art = spellArt(entry.id());
            if (art != null) {
                image(g, art, cx - size/2, top + 29, size, size, 96, 96);
                if (entry.id().equals(Spell.STORM)) {
                    drawLabel(g, font, text("flashing"), rightPage() + 12, top + 31 + size, rightPage() + pageWidth() - 12, top + 43 + size, MUTED);
                }
            }
            else icon(g, book.school().ordinal(), cx - 16, top + 52, 32, GREEN);
            int x = rightPage() + 14, end = rightPage() + pageWidth() - 14;
            int y = top + h - 70;
            g.hLine(x + 5, end - 5, y - 3, RULE);
            drawLabel(g, font, text(entry.learned() ? "known" : "command_only"), x, y, end, y + 14, GREEN);
            if (entry.learned()) {
                drawLabel(g, font, MagicUi.title(entry.school()), x, y + 15, end, y + 30, MUTED);
            } else {
                drawLabel(g, font, Component.literal("/mushoku spell learn @s"), x, y + 14, end, y + 26, INK);
                drawLabel(g, font, Component.literal(ResourceLocation.parse(entry.id()).getPath()), x, y + 26, end, y + 38, INK);
            }
        }
        if (narrow && entry != null) drawLabel(g, font, Component.literal(right ? "2 / 2" : "1 / 2"),
                left + 76, top + h - 27, left + w - 76, top + h - 11, MUTED);
    }
}
