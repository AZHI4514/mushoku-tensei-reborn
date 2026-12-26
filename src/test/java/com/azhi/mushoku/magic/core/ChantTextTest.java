package com.azhi.mushoku.magic.core;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChantTextTest {
    @Test void everyBoundaryIsSampledOnceAndThePreviousGroupFadesForHalfASecond() {
        for (int[] stops : List.of(new int[]{32,68,100},new int[]{50,100,150,200,250,300,350,400})) {
            var lines = new ArrayList<ChantText.Line>();
            int start = 0;
            for (int stop : stops) {
                lines.add(new ChantText.Line(start,stop,"","word","","字"));
                start = stop;
            }
            var text = new ChantText(lines);
            for (int duration : new int[]{start, start*2}) {
                assertNull(text.sample(-1,duration));
                assertNull(text.sample(1,duration));
                assertNull(text.sample(0,duration).fading());
                for (int i=0; i<stops.length-1; i++) {
                    double p = stops[i]/(double)start;
                    var frame = text.sample(p,duration);
                    assertEquals(i+1,frame.current().index());
                    assertEquals(i,frame.fading().index());
                    assertEquals(frame,text.sample(p,duration));
                    assertEquals(.5,text.sample(p+5.0/duration,duration).fading().opacity(),1e-8);
                    assertNull(text.sample((stops[i]*(duration/start)+10.0)/duration,duration).fading());
                }
            }
        }
    }
    @Test void bothEndingsFreezeTheWordsAndLetTheInkRiseAndDissolve() {
        var text = new ChantText(List.of(new ChantText.Line(0, 32, "", "first", "", "水"),
                new ChantText.Line(32, 100, "", "last", "", "弹")));
        for (double elapsed : new double[]{2.25, 31.9, 32, 33, 100}) {
            var start = text.read(elapsed, 100, 0, false);
            var middle = text.read(elapsed, 100, 5, false);
            assertEquals(start.frame(), middle.frame());
            assertEquals(elapsed < 32 ? 0 : 1, middle.frame().current().index());
            assertEquals(.5, middle.opacity(), 1e-9);
            assertNull(text.read(elapsed, 100, 10, false));
            for (int index = 0; index < ChantText.RUNE_COUNT; index++) {
                assertTrue(middle.rune(index).life() >= start.rune(index).life());
                assertTrue(middle.rune(index).opacity() <= .5);
                assertTrue(middle.rune(index).angle() > start.rune(index).angle());
            }
        }
    }

    @Test void rejectsMissingTranslationAndTimingGaps() {
        assertThrows(IllegalArgumentException.class,()->new ChantText.Line(0,2,"","word","",""));
        assertThrows(IllegalArgumentException.class,()->new ChantText(List.of(new ChantText.Line(1,2,"","word","","字"))));
    }
}
