package io.github.auseam.agendawidget;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract.Events;
import android.provider.CalendarContract.Instances;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class CalendarSource {
    private static final int PIN_LOOKAHEAD = 730;
    private static final String[] STANDARD_COLUMNS = {
        Instances.EVENT_ID, Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY
    };
    private static final String[] TYPED_COLUMNS = {
        Instances.EVENT_ID, Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY,
        Events.HAS_EXTENDED_PROPERTIES
    };

    enum Kind {
        SCHEDULE("普通日程"), BIRTHDAY("生日"), ANNIVERSARY("纪念日"), COUNTDOWN("倒数日");
        final String label;

        Kind(String label) { this.label = label; }
        int bit() { return 1 << ordinal(); }
        boolean important() { return this != SCHEDULE; }

        static Kind fromEventFlags(int flags) {
            // Verified against entries created by Xiaomi Calendar on HyperOS.
            return switch (flags & 0xff) {
                case 7 -> BIRTHDAY;
                case 8 -> ANNIVERSARY;
                case 9 -> COUNTDOWN;
                default -> SCHEDULE;
            };
        }
    }

    record Entry(long id, String title, long begin, long end, boolean allDay,
                 LocalDate day, ZonedDateTime time, Kind kind) {}

    static List<Entry> upcoming(Context context, LocalDate today, ZoneId zone, WidgetSettings settings) {
        List<Entry> entries = new ArrayList<>();
        if ((settings.kinds() & Kind.SCHEDULE.bit()) != 0) {
            entries.addAll(occurrences(context, today, zone, settings.agendaDays(), false, -1));
        }
        if ((settings.kinds() & ~Kind.SCHEDULE.bit()) != 0) {
            entries.addAll(occurrences(context, today, zone, settings.importantDays(), true, -1));
        }
        long pin = settings.pinnedId();
        if (pin >= 0 && entries.stream().noneMatch(entry -> entry.id() == pin && entry.kind().important())) {
            entries.addAll(occurrences(context, today, zone, PIN_LOOKAHEAD, true, pin));
        }
        sort(entries, today);
        return selectEntries(entries, today, settings);
    }

    static List<Entry> selectEntries(List<Entry> occurrences, LocalDate today, WidgetSettings settings) {
        List<Entry> result = new ArrayList<>();
        Entry pinned = null;
        for (Entry entry : occurrences) {
            if (entry.kind().important() && entry.id() == settings.pinnedId()) {
                if (pinned == null) pinned = entry;
                continue;
            }
            if ((settings.kinds() & entry.kind().bit()) == 0) continue;
            long ahead = ChronoUnit.DAYS.between(today, entry.day());
            if (ahead <= (entry.kind().important() ? settings.importantDays() : settings.agendaDays())) result.add(entry);
        }
        if (pinned != null) result.add(0, pinned);
        return result;
    }

    static List<Entry> importantDates(Context context, LocalDate today, ZoneId zone) {
        List<Entry> dates = new ArrayList<>();
        Set<Long> encountered = new HashSet<>();
        List<Entry> available = occurrences(context, today, zone, PIN_LOOKAHEAD, true, -1);
        sort(available, today);
        for (Entry entry : available) {
            if (entry.kind().important() && encountered.add(entry.id())) dates.add(entry);
        }
        return dates;
    }

    private static List<Entry> occurrences(Context context, LocalDate today, ZoneId zone, int days,
                                           boolean important, long eventId) {
        long now = System.currentTimeMillis();
        Uri.Builder range = Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(range, today.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli());
        ContentUris.appendId(range, today.plusDays(days + 2L).atStartOfDay(zone).toInstant().toEpochMilli());
        Uri uri = range.build();
        try {
            return readInstances(context, uri, today, zone, now, days, true, important, eventId);
        } catch (IllegalArgumentException unsupportedProjection) {
            if (important) return new ArrayList<>();
            return readInstances(context, uri, today, zone, now, days, false, false, -1);
        }
    }

    private static void sort(List<Entry> entries, LocalDate today) {
        entries.sort(Comparator.comparing((Entry entry) -> entry.day().isBefore(today) ? today : entry.day())
                .thenComparing(Entry::allDay, Comparator.reverseOrder())
                .thenComparingLong(Entry::begin)
                .thenComparingLong(Entry::id));
    }

    private static List<Entry> readInstances(Context context, Uri uri, LocalDate today, ZoneId zone,
                                             long now, int days, boolean typed, boolean important, long eventId) {
        String where = Instances.VISIBLE + " = 1 AND (" + Instances.STATUS + " IS NULL OR "
                + Instances.STATUS + " != ?)";
        if (typed) {
            String field = Events.HAS_EXTENDED_PROPERTIES;
            String flags = "(" + field + " & 255)";
            where += important ? " AND " + flags + " IN (7,8,9)"
                    : " AND (" + field + " IS NULL OR " + flags + " NOT IN (7,8,9))";
        }
        String canceled = Integer.toString(Events.STATUS_CANCELED);
        String[] arguments = {canceled};
        if (eventId >= 0) {
            where += " AND " + Instances.EVENT_ID + " = ?";
            arguments = new String[]{canceled, Long.toString(eventId)};
        }
        List<Entry> entries = new ArrayList<>();
        LocalDate lastDay = today.plusDays(days);
        try (Cursor cursor = context.getContentResolver().query(
                uri, typed ? TYPED_COLUMNS : STANDARD_COLUMNS, where, arguments, Instances.BEGIN + " ASC")) {
            if (cursor == null) throw new IllegalStateException("Calendar provider unavailable");
            while (cursor.moveToNext()) {
                long begin = cursor.getLong(2);
                long end = cursor.getLong(3);
                boolean allDay = cursor.getInt(4) != 0;
                ZonedDateTime time = Instant.ofEpochMilli(begin).atZone(allDay ? ZoneOffset.UTC : zone);
                LocalDate day = time.toLocalDate();
                boolean ended = allDay
                        ? !Instant.ofEpochMilli(end).atZone(ZoneOffset.UTC).toLocalDate().isAfter(today)
                        : begin < now && end <= now;
                if (ended || day.isAfter(lastDay)) continue;
                String title = cursor.getString(1);
                String displayTitle = title == null || title.trim().isEmpty() ? "（无标题）" : title;
                Kind kind = typed ? Kind.fromEventFlags(cursor.getInt(5)) : Kind.SCHEDULE;
                entries.add(new Entry(cursor.getLong(0), displayTitle, begin, end, allDay, day, time, kind));
            }
        }
        return entries;
    }

    private CalendarSource() {}
}
