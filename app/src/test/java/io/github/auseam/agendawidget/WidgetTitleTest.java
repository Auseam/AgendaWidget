package io.github.auseam.agendawidget;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class WidgetTitleTest {
    @Test public void keepsShortTitlesIntact() {
        assertEquals("Reading club", AgendaWidget.displayTitle("Reading club"));
    }

    @Test public void limitsVeryLongTitlesWithoutSplittingEmoji() {
        String prefix = "x".repeat(158) + "😀";
        assertEquals(prefix + "…", AgendaWidget.displayTitle(prefix + "y".repeat(2048)));
    }
}
