package com.azhi.mushoku.client.ui;

import com.azhi.mushoku.Mushoku;
import com.azhi.mushoku.client.ChantGauge;
import com.azhi.mushoku.magic.core.ChantMastery;
import com.azhi.mushoku.magic.core.ChantMode;
import com.azhi.mushoku.magic.core.Spell;
import com.azhi.mushoku.magic.core.fire.FireRing;
import com.azhi.mushoku.magic.core.SpellView;
import com.azhi.mushoku.magic.core.DeepMist;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import static com.azhi.mushoku.client.ui.MagicUi.*;

final class MagicPanel extends PaperScreen {
    private static final ResourceLocation BACKDROP = ResourceLocation.fromNamespaceAndPath(
            Mushoku.MOD_ID, "textures/gui/magic/astrolabe.png");
    private Spell.School school = Spell.School.WATER;
    private Spell.Rank rank = Spell.Rank.BEGINNER;
    private boolean initial = true;
    private int spellOffset, schoolOffset;
    private String expanded;

    MagicPanel() { super(text("catalog")); }
    @Override void drawPaper(GuiGraphics g) {
        if (w < 2 || h < 2) return;
        // Crop the plain strips beside the tabs and below the header to keep the dial and rim pixel-perfect.
        int tw = 494, th = 232;
        // On tiny windows reserve the nine-pixel rim, splitting evenly if even the rims cannot fit.
        int tabs = Math.min(145, Math.max(w / 2, w - 9));
        int header = Math.min(32, Math.max(h / 2, h - 9));
        int u = tw - w + tabs, v = th - h + header;
        g.blit(BACKDROP, left, top, 0, 0, tabs, header, tw, th);
        g.blit(BACKDROP, left + tabs, top, u, 0, w - tabs, header, tw, th);
        g.blit(BACKDROP, left, top + header, 0, v, tabs, h - header, tw, th);
        g.blit(BACKDROP, left + tabs, top + header, u, v, w - tabs, h - header, tw, th);
    }
    private int sidebar() { return Math.clamp(w / 4, 74, 105); }
    private int detailX() { return left+sidebar()+18; }
    private int gridWidth() { return (w-30)*3/5; }
    private int schoolRows() { return Math.clamp((h-52)/18,1,9); }
    private List<SpellView.Entry> entries() { return view.at(school,rank); }

    @Override protected void init() {
        layout(494);
        if (initial && view != null) {
            view.selected().flatMap(view::find).ifPresent(e -> {school=e.school(); rank=e.rank(); expanded=e.id();});
            schoolOffset=Math.max(0,school.ordinal()-schoolRows()+1);
            initial=false;
        }
        button(left+12,top+9,66,18,text("catalog"),!practiceTab,() -> tab(false));
        button(left+80,top+9,61,18,text("practice"),practiceTab,() -> tab(true));
        if (view == null) return;
        if (practiceTab) addPractice(); else addCatalog();
    }
    private void tab(boolean practice) { practiceTab=practice; refresh(); }
    private void browse(Spell.School next, Spell.Rank level) {
        school=next;
        rank=level;
        spellOffset=0;
        expanded=null;
        refresh();
    }
    private void addCatalog() {
        var schools=Spell.School.values();
        for (int row=0; row<schoolRows(); row++) {
            var item=schools[row+schoolOffset];
            var b=button(left+12,top+42+row*18,sidebar(),17,label(item),school==item,() -> browse(item,rank));
            b.glyph=item.ordinal();
        }
        int x=detailX(), right=left+w-12;
        var ranks=Spell.Rank.values();
        for (var item : ranks) {
            int i=item.ordinal();
            int start=x+i*(right-x)/ranks.length, end=x+(i+1)*(right-x)/ranks.length;
            var full=label(item);
            var button=button(start,top+44,end-start-1,17,full,rank==item,() -> browse(school,item));
            if (font.width(full)>end-start-6) {
                button.shortLabel=Component.literal(full.getString().substring(0,1));
                button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(full));
            }
        }
        var spells=entries();
        if (spells.isEmpty()) return;
        spellOffset=Math.clamp(spellOffset,0,spells.size()-1);
        var entry=spells.get(spellOffset);
        if (expanded==null) expanded=entry.id();
        boolean paging=spells.size()>1;
        button(x,top+82,right-x-(paging?60:0),21,Component.translatable(entry.name()),true,() -> {expanded=entry.id(); refresh();});
        if (paging) {
            button(right-58,top+82,28,21,Component.literal("‹"),false,() -> moveSpell(-1)).active=spellOffset>0;
            button(right-29,top+82,28,21,Component.literal("›"),false,() -> moveSpell(1)).active=spellOffset<spells.size()-1;
        }
    }
    private void moveSpell(int step) {
        spellOffset=Math.clamp(spellOffset+step,0,entries().size()-1);
        expanded=entries().get(spellOffset).id();
        refresh();
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        if (view!=null && !practiceTab && dy!=0) {
            int step=dy>0?-1:1;
            if (x<detailX() && schoolRows()<9) {
                schoolOffset=Math.clamp(schoolOffset+step,0,9-schoolRows()); refresh(); return true;
            }
            if (x>=detailX() && entries().size()>1) { moveSpell(step); return true; }
        }
        return super.mouseScrolled(x,y,dx,dy);
    }
    private void addPractice() {
        int cell=gridWidth()/3, row=Math.min(52,(h-58)/3);
        for (var item : Spell.School.values()) {
            int i=item.ordinal();
            var b=button(left+12+(i%3)*cell,top+46+(i/3)*row,cell-2,row-3,label(item),item==school,() -> { school=item; refresh(); });
            b.glyph=i;
            b.caption=text("count",view.practice(item).count());
        }
    }
    @Override void paint(GuiGraphics g) {
        g.hLine(left+10,left+w-11,top+31,RULE);
        Component name=view==null ? text("sync") : view.selected().flatMap(view::find).map(e -> (Component) Component.translatable(e.name())).orElseGet(() -> text("none"));
        drawLabel(g,font,text("current",name),left+147,top+9,left+w-12,top+27,INK);
        if (view==null) { line(g,text("sync"),left+16,top+50); return; }
        if (practiceTab) paintPractice(g); else paintCatalog(g);
    }
    private void paintCatalog(GuiGraphics g) {
        int x=detailX(), right=left+w-13;
        var here=entries();
        line(g,text("school_rank",label(school),label(rank)),x,top+67);
        if (here.isEmpty()) { wrap(g,text("empty"),x+3,top+96,right-x-4); return; }
        var entry=here.get(spellOffset);
        if (!entry.id().equals(expanded)) return;
        g.renderOutline(x,top+106,right-x,h-120,RULE);
        int column=x+8;
        var art = spellArt(entry.id());
        if (art != null) {
            int size=Math.min(64,(right-x)/4);
            image(g,art,column,top+119,size,size,96,96);
            column+=size+7;
        }
        int available=right-column-5;
        var learned=text(entry.learned()?"known":"unknown");
        line(g,learned,column,top+117);
        drawLabel(g,font,label(plan(entry).automatic()),column+font.width(learned)+5,top+114,right-5,top+128,MUTED);
        wrap(g,text(entry.id().equals(Spell.LANCE)?"lance_cost":"mana",entry.mana()),column,top+134,available);
        wrap(g,text("duration",seconds(entry)),column,top+151,available);
        var recovery=cooldown(entry);
        if (font.width(recovery)>available) drawLabel(g,font,recovery,column,top+165,right-5,top+179,INK);
        else line(g,recovery,column,top+168);
        if (entry.id().equals(Spell.LANCE)) {
            wrap(g,text("lance_hint",Component.keybind("key.mushoku_tensei_reborn.chant")),column,top+185,available);
            return;
        }
        if (entry.id().equals(Spell.BLIZZARD)) {
            wrap(g,text("blizzard_hint"),column,top+185,available);
            return;
        }
        if (entry.id().equals(Spell.BURNING_PLACE)) {
            wrap(g,text("burning_hint",FireRing.RADIUS,
                    seconds(FireRing.DURATION)),column,top+185,available);
            return;
        }
        if (entry.id().equals(Spell.LIGHTNING)) {
            wrap(g,text("lightning_hint",Component.keybind("key.mushoku_tensei_reborn.chant")),column,top+185,available);
            return;
        }
        if (entry.id().equals(Spell.DEEP_MIST)) {
            wrap(g,text("mist_hint",DeepMist.RADIUS,seconds(DeepMist.LIFETIME)),column,top+185,available);
            return;
        }
        if (entry.id().equals(Spell.FORTRESS)) {
            wrap(g,text("earth_hint",Component.keybind("key.mushoku_tensei_reborn.fortress_mode")),
                    column,top+184,available);
        }
    }
    private void paintPractice(GuiGraphics g) {
        int x=left+gridWidth()+21, right=left+w-13;
        line(g,text("schools"),left+13,top+34);
        g.vLine(x-5,top+42,top+h-15,RULE);
        icon(g,school.ordinal(),x+2,top+47,18,GREEN);
        wrap(g,label(school),x+23,top+52,right-x-24);
        var mastery=view.practice(school).mastery();
        var total=text("total");
        line(g,total,x+2,top+70);
        drawLabel(g,font,text("count",mastery.total()),x+2,top+80,right,top+94,INK);
        for (var mode : ChantMode.values()) {
            int y=top+98+mode.ordinal()*26;
            long count=mastery.count(mode);
            int color=ChantGauge.color(mode);
            int edge=x+4+(int)((right-x-6)*Math.min(count,ChantMastery.THRESHOLD)/ChantMastery.THRESHOLD);
            g.fill(x+2,y+13,right,y+20,INK);
            if (edge>x+4) g.fill(x+4,y+15,edge,y+18,color);
            g.fill(x+2,y+2,x+8,y+8,INK);
            g.fill(x+3,y+3,x+7,y+7,color);
            var name=label(mode);
            var value=Component.literal(count+"/"+ChantMastery.THRESHOLD);
            int space=Math.min(font.width(value),Math.max(30,right-x-16-font.width(name)));
            drawLabel(g,font,name,x+10,y-2,right-space-3,y+12,INK);
            drawLabel(g,font,value,right-space,y-2,right,y+12,INK);
        }
        g.hLine(x+2,right,top+178,RULE);
        line(g,text("title"),x+2,top+184);
        drawLabel(g,font,MagicUi.title(school),x+2,top+196,right,top+210,INK);
    }
}
