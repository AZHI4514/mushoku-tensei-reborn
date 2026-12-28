package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.runtime.SpellBook;
import com.azhi.mushoku.magic.runtime.SpellUiPackets;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.PacketDistributor;
import static com.azhi.mushoku.client.ui.MagicUi.*;

final class PrimerScreen extends PaperScreen {
    private final InteractionHand hand;
    private final Spell.School school;
    private List<SpellView.Entry> chapters = List.of();
    private int chapter;
    private boolean narrow, right;
    private Integer pending;
    private SpellUiPackets.Outcome response;

    PrimerScreen(InteractionHand hand, SpellBook book) {
        super(book.getDescription());
        this.hand = hand;
        this.school = book.school();
    }

    private SpellView.Entry entry() { return chapters.isEmpty() ? null : chapters.get(chapter); }
    private int rightPage() { return narrow ? left : left + w / 2; }
    private int pageWidth() { return narrow ? w : w / 2; }

    @Override protected void init() {
        narrow = width < 390;
        layout(narrow ? 254 : 474);
        var previous = entry();
        chapters = view == null ? List.of() : view.inSchool(school);
        if (previous != null) {
            // A datapack reload may insert, move or remove the chapter that is open.
            chapter = 0;
            while (chapter < chapters.size() && !chapters.get(chapter).id().equals(previous.id())) chapter++;
            if (chapter == chapters.size()) {
                chapter = 0;
                right = false;
                pending = null;
                response = null;
            }
        }
        var entry = entry();
        if (entry == null) return;
        if (!narrow || right) {
            String status = pending != null ? "sync" : entry.learned() ? "known" : "learn";
            var learn = button(rightPage() + 20, top + h - 73, pageWidth() - 40, 22, text(status), true, () -> {
                pending = nextRequest();
                response = null;
                PacketDistributor.sendToServer(new SpellUiPackets.Learn(hand, ResourceLocation.parse(entry.id()), pending));
                refresh();
            });
            learn.active = status.equals("learn");
        }
        int page = pageIndex(), last = pageCount() - 1;
        if (last > 0) {
            int x = rightPage();
            button(x + 16, top + h - 27, 58, 16, text("previous"), false, () -> turnPage(page - 1)).active = page > 0;
            button(x + pageWidth() - 74, top + h - 27, 58, 16, text("next"), false, () -> turnPage(page + 1)).active = page < last;
        }
    }

    private int pageIndex() { return narrow ? chapter * 2 + (right ? 1 : 0) : chapter; }
    private int pageCount() { return chapters.size() * (narrow ? 2 : 1); }

    private void turnPage(int page) {
        chapter = narrow ? page / 2 : page;
        right = narrow && (page % 2 == 1);
        pending = null;
        response = null;
        refresh();
    }

    void receive(SpellUiPackets.Result result) {
        if (pending == null || pending != result.request()) return;
        pending = null;
        response = result.outcome();
        refresh();
    }

    @Override void paint(GuiGraphics g) {
        if (!narrow) {
            g.fill(left + w/2 - 2, top + 6, left + w/2 + 2, top + h - 6, 0xffbaac8c);
            g.vLine(left + w/2 + 2, top + 6, top + h - 7, 0xfff5eacf);
        }
        var entry = entry();
        if (!narrow || !right) {
            int x = left + 18, y = top + 22;
            image(g, BOOKMARK, left + pageWidth() - 32, top + 5, 12, 26, 22, 44);
            line(g, getTitle(), x, y);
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
                var plan = plan(entry);
                line(g, text("mana", entry.mana()), x, y + 78);
                var duration = text("duration", seconds(entry));
                line(g, duration, x, y + 93);
                int available = pageWidth() - 37;
                drawLabel(g, font, label(plan.automatic()), x + font.width(duration) + 5, y + 90,
                        x + available, y + 104, MUTED);
                var recovery = cooldown(entry);
                if (font.width(recovery) > available)
                    drawLabel(g, font, recovery, x, y + 105, x + available, y + 119, INK);
                else line(g, recovery, x, y + 108);
                String hint = plan.canShorten() || plan.canSilence() ? "cast_hint" : "hold_hint";
                wrap(g, text(hint, Component.keybind("key.mushoku_tensei_reborn.chant")), x, y + 126, pageWidth() - 37);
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
            else icon(g, school.ordinal(), cx - 16, top + 52, 32, GREEN);
            Component receipt = null;
            if (response != null && response != SpellUiPackets.Outcome.LEARNED && response != SpellUiPackets.Outcome.ALREADY_KNOWN)
                receipt = text(response.name().toLowerCase(Locale.ROOT));
            else if (entry.learned()) receipt = MagicUi.title(entry.school());
            if (receipt != null) wrap(g, receipt, rightPage() + 20, top + h - 46, pageWidth() - 40);
        }
        if (pageCount() > 1) drawLabel(g, font, Component.literal((pageIndex() + 1) + " / " + pageCount()),
                rightPage() + 76, top + h - 27, rightPage() + pageWidth() - 76, top + h - 11, MUTED);
    }
}
