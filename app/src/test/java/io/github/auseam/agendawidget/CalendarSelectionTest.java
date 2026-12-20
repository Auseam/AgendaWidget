package io.github.auseam.agendawidget;

import static org.junit.Assert.assertEquals;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class CalendarSelectionTest {
    private static final LocalDate TODAY = LocalDate.of(2030, 1, 1);

    @Test public void recognizesNativeXiaomiFlagsAndKeepsOrdinaryEvents() {
        assertEquals(CalendarSource.Kind.SCHEDULE, CalendarSource.Kind.fromEventFlags(1));
        assertEquals(CalendarSource.Kind.BIRTHDAY, CalendarSource.Kind.fromEventFlags(7));
        assertEquals(CalendarSource.Kind.ANNIVERSARY, CalendarSource.Kind.fromEventFlags(0x108));
        assertEquals(CalendarSource.Kind.COUNTDOWN, CalendarSource.Kind.fromEventFlags(9));
    }

    @Test public void separateRangesKeepDistantAnnualDateWithoutFarAwayOrdinaryEvents() {
        CalendarSource.Entry meeting = entry(1, CalendarSource.Kind.SCHEDULE, 90);
        CalendarSource.Entry anniversary = entry(2, CalendarSource.Kind.ANNIVERSARY, 234);
        WidgetSettings settings = settings(15, 60, 366, -1);
        List<CalendarSource.Entry> selected = CalendarSource.selectEntries(
                Arrays.asList(meeting, anniversary), TODAY, settings);
        assertEquals(1, selected.size());
        assertEquals(2L, selected.get(0).id());
    }

    @Test public void pinMovesOnlyNextOccurrenceAboveUpcomingEventsAndKeepsAnExplicitPin() {
        CalendarSource.Entry meeting = entry(1, CalendarSource.Kind.SCHEDULE, 1);
        CalendarSource.Entry anniversary = entry(2, CalendarSource.Kind.ANNIVERSARY, 234);
        CalendarSource.Entry repeated = entry(2, CalendarSource.Kind.ANNIVERSARY, 599);
        List<CalendarSource.Entry> rows = Arrays.asList(meeting, anniversary, repeated);
        List<CalendarSource.Entry> selected = CalendarSource.selectEntries(rows, TODAY, settings(15, 7, 14, 2));
        assertEquals(Arrays.asList(anniversary, meeting), selected);
        List<CalendarSource.Entry> disabled = CalendarSource.selectEntries(rows, TODAY, settings(2, 7, 14, 2));
        assertEquals(Arrays.asList(anniversary), disabled);
    }

    @Test public void todayAndTheLastDayAreIncluded() {
        var today = entry(10, CalendarSource.Kind.SCHEDULE, 0);
        var last = entry(11, CalendarSource.Kind.SCHEDULE, 7);
        var later = entry(12, CalendarSource.Kind.SCHEDULE, 8);
        assertEquals(Arrays.asList(today, last), CalendarSource.selectEntries(
                Arrays.asList(today, last, later), TODAY, settings(1, 7, 14, -1)));
    }

    @Test public void aMissingPinDoesNotHideOtherEntries() {
        var meeting = entry(10, CalendarSource.Kind.SCHEDULE, 1);
        var birthday = entry(11, CalendarSource.Kind.BIRTHDAY, 2);
        assertEquals(Arrays.asList(meeting), CalendarSource.selectEntries(
                Arrays.asList(meeting, birthday), TODAY, settings(1, 7, 14, 50)));
    }

    @Test public void nonVendorEventsAndUnknownFlagsStayOrdinary() {
        for (int flags : new int[]{0, 2, 42, 0x100, -1}) {
            assertEquals(CalendarSource.Kind.SCHEDULE, CalendarSource.Kind.fromEventFlags(flags));
        }
    }

    @Test public void emptyCalendarDoesNotCreatePlaceholderEvents() {
        assertEquals(0, CalendarSource.selectEntries(
                java.util.Collections.emptyList(), TODAY, settings(15, 7, 14, 1)).size());
    }

    private static CalendarSource.Entry entry(long id, CalendarSource.Kind kind, int days) {
        LocalDate day = TODAY.plusDays(days);
        var time = day.atStartOfDay(ZoneOffset.UTC);
        return new CalendarSource.Entry(id, kind.label, time.toInstant().toEpochMilli(),
                time.plusDays(1).toInstant().toEpochMilli(), true, day, time, kind);
    }

    private static WidgetSettings settings(int kinds, int agenda, int important, long pin) {
        return new WidgetSettings(kinds, agenda, important, pin, 0, 0, true, true,
                false, 15, 15, 11, 13, 3, 6);
    }
}
