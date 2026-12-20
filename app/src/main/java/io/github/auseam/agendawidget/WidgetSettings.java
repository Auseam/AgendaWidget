package io.github.auseam.agendawidget;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Map;

record WidgetSettings(
        int kinds, int agendaDays, int importantDays, long pinnedId,
        int dateFormat, int clockFormat, boolean showDate, boolean showCountdown,
        boolean showType, int headerSp, int titleSp, int dateSp, int countdownSp,
        int rowGapDp, int maxRows) {
    private static final String FILE = "widget_settings";
    static final WidgetSettings DEFAULT = new WidgetSettings(
            15, 60, 366, -1, 1, 0, true, true, false, 15, 15, 11, 13, 3, 6);

    static WidgetSettings read(Context context) {
        Map<String, ?> values = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getAll();
        WidgetSettings d = DEFAULT;
        return new WidgetSettings(
                number(values, "kinds", d.kinds),
                number(values, "agendaDays", d.agendaDays),
                number(values, "importantDays", d.importantDays),
                values.get("pinnedId") instanceof Long id ? id : d.pinnedId,
                number(values, "dateFormat", d.dateFormat),
                number(values, "clockFormat", d.clockFormat),
                bool(values, "showDate", d.showDate),
                bool(values, "showCountdown", d.showCountdown),
                bool(values, "showType", d.showType),
                number(values, "headerSp", d.headerSp),
                number(values, "titleSp", d.titleSp),
                number(values, "dateSp", d.dateSp),
                number(values, "countdownSp", d.countdownSp),
                number(values, "rowGapDp", d.rowGapDp),
                number(values, "maxRows", d.maxRows));
    }

    void save(Context context) {
        SharedPreferences.Editor editor = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit();
        editor.putInt("kinds", kinds).putInt("agendaDays", agendaDays).putInt("importantDays", importantDays)
                .putLong("pinnedId", pinnedId).putInt("dateFormat", dateFormat).putInt("clockFormat", clockFormat)
                .putBoolean("showDate", showDate).putBoolean("showCountdown", showCountdown)
                .putBoolean("showType", showType).putInt("headerSp", headerSp).putInt("titleSp", titleSp)
                .putInt("dateSp", dateSp).putInt("countdownSp", countdownSp)
                .putInt("rowGapDp", rowGapDp).putInt("maxRows", maxRows).apply();
    }

    private static int number(Map<String, ?> values, String key, int fallback) {
        return values.get(key) instanceof Integer value ? value : fallback;
    }

    private static boolean bool(Map<String, ?> values, String key, boolean fallback) {
        return values.get(key) instanceof Boolean value ? value : fallback;
    }
}
