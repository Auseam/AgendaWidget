package io.github.auseam.agendawidget;

import android.Manifest;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.provider.CalendarContract;
import android.text.format.DateFormat;
import android.util.DisplayMetrics;
import android.util.SizeF;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class AgendaWidget extends AppWidgetProvider {
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static final DateTimeFormatter[] DATES = {
        DateTimeFormatter.ofPattern("M.d", Locale.CHINA),
        DateTimeFormatter.ofPattern("uuuu.M.d", Locale.CHINA),
        DateTimeFormatter.ofPattern("M月d日 E", Locale.CHINA)
    };
    private static final DateTimeFormatter TIME24 = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA);
    private static final DateTimeFormatter TIME12 = DateTimeFormatter.ofPattern("a h:mm", Locale.CHINA);

    @Override public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (Intent.ACTION_DATE_CHANGED.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            onUpdate(context, AppWidgetManager.getInstance(context), widgetIds(context));
        }
    }

    @Override public void onUpdate(Context context, AppWidgetManager manager, int[] widgetIds) {
        if (widgetIds.length == 0) return;
        queueUpdate(context, manager, widgetIds, goAsync());
    }

    static void queueUpdate(Context context, AppWidgetManager manager, int[] widgetIds, PendingResult result) {
        WORKER.execute(() -> {
            try {
                render(context, manager, widgetIds);
            } finally {
                if (result != null) result.finish();
            }
        });
    }

    @Override public void onAppWidgetOptionsChanged(
            Context context, AppWidgetManager manager, int widgetId, Bundle options) {
        onUpdate(context, manager, new int[]{widgetId});
    }

    static void refreshAll(Context context) {
        Context application = context.getApplicationContext();
        queueUpdate(application, AppWidgetManager.getInstance(application), widgetIds(application), null);
    }

    private static int[] widgetIds(Context context) {
        return AppWidgetManager.getInstance(context)
                .getAppWidgetIds(new ComponentName(context, AgendaWidget.class));
    }

    private static void render(Context context, AppWidgetManager manager, int[] ids) {
        if (ids.length == 0) return;
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zone);
        WidgetSettings settings = WidgetSettings.read(context);
        List<CalendarSource.Entry> entries = Collections.emptyList();
        String status = "所选范围内暂无日程";
        if (context.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            status = "点此授权读取日历";
        } else {
            try {
                entries = CalendarSource.upcoming(context, today, zone, settings);
            } catch (RuntimeException providerError) {
                status = "日历暂不可读取 · 点此打开设置";
            }
        }
        for (int id : ids) {
            if (context.checkSelfPermission(Manifest.permission.READ_CALENDAR)
                    != PackageManager.PERMISSION_GRANTED) {
                entries = Collections.emptyList();
                status = "点此授权读取日历";
            }
            Bundle options = manager.getAppWidgetOptions(id);
            manager.updateAppWidget(id, responsiveWidget(context, entries, today, status, settings, options));
        }
    }

    private static RemoteViews responsiveWidget(Context context, List<CalendarSource.Entry> entries,
                                               LocalDate today, String status, WidgetSettings settings,
                                               Bundle options) {
        if (Build.VERSION.SDK_INT >= 31) {
            ArrayList<SizeF> sizes = options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
            if (sizes != null && !sizes.isEmpty() && sizes.size() <= 16) {
                Map<SizeF, RemoteViews> views = new LinkedHashMap<>();
                for (SizeF size : sizes) {
                    Fit fit = fit(context, settings, size.getWidth(), size.getHeight());
                    views.put(size, widget(context, entries, today, status, settings, fit));
                }
                return new RemoteViews(views);
            }
        }
        Fit fit = fit(context, settings, options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT));
        return widget(context, entries, today, status, settings, fit);
    }

    private record Fit(int rows, boolean details, boolean countdownBelow, boolean keepGap) {}

    private static Fit fit(Context context, WidgetSettings settings, float width, float height) {
        boolean details = settings.showDate() || settings.showType();
        boolean countdownBelow = settings.showCountdown() && width > 0
                && width < 56 + 4 * fontHeight(context, settings.countdownSp()) / 1.2;
        if (height <= 0) return new Fit(Math.min(2, settings.maxRows()), details, countdownBelow, true);
        int header = Math.max(32, fontHeight(context, Math.max(26, settings.headerSp())) + 4);
        int title = fontHeight(context, settings.titleSp());
        int countdown = settings.showCountdown() ? fontHeight(context, settings.countdownSp()) : 0;
        int secondary = details ? fontHeight(context, settings.dateSp()) : 0;
        if (countdownBelow) secondary = Math.max(secondary, countdown);
        int content = Math.max(title + secondary, countdownBelow ? 0 : countdown);
        int row = Math.max(30, content + settings.rowGapDp() + 2);
        float usableHeight = height - header - 6;
        if (usableHeight < row) return new Fit(1, false, countdownBelow, false);
        return new Fit(Math.max(1, Math.min(settings.maxRows(), (int) (usableHeight / row))),
                details, countdownBelow, true);
    }

    private static int fontHeight(Context context, int sp) {
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        float pixels = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, metrics);
        return (int) Math.ceil(pixels * 1.2 / metrics.density);
    }

    private static RemoteViews widget(Context context, List<CalendarSource.Entry> entries,
                                      LocalDate today, String status, WidgetSettings settings, Fit fit) {
        RemoteViews widget = new RemoteViews(context.getPackageName(), R.layout.agenda_widget);
        Intent settingsActivity = new Intent(context, MainActivity.class);
        Intent open = viewDay(System.currentTimeMillis());
        Intent insert = new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI);
        Intent calendar = calendarAction(context, open, null);
        widget.setTextViewTextSize(R.id.open, TypedValue.COMPLEX_UNIT_SP, settings.headerSp());
        if (calendar == null) {
            widget.setTextViewText(R.id.open, "日程");
        } else {
            widget.setOnClickPendingIntent(R.id.open, click(context, 1, calendar));
        }
        Intent editor = calendarAction(context, insert, null);
        widget.setViewVisibility(R.id.add, editor == null ? View.INVISIBLE : View.VISIBLE);
        if (editor != null) widget.setOnClickPendingIntent(R.id.add, click(context, 2, editor));

        widget.setOnClickPendingIntent(R.id.status, click(context, 3, settingsActivity));
        widget.setTextViewText(R.id.status, status);
        widget.setViewVisibility(R.id.status, entries.isEmpty() ? View.VISIBLE : View.GONE);
        widget.removeAllViews(R.id.rows);

        for (int index = 0; index < Math.min(entries.size(), fit.rows()); index++) {
            CalendarSource.Entry entry = entries.get(index);
            RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.agenda_row);
            String title = displayTitle(entry.title());
            row.setTextViewText(R.id.title, title);
            row.setTextViewTextSize(R.id.title, TypedValue.COMPLEX_UNIT_SP, settings.titleSp());
            row.setTextViewTextSize(R.id.time, TypedValue.COMPLEX_UNIT_SP, settings.dateSp());
            row.setTextViewTextSize(R.id.remaining, TypedValue.COMPLEX_UNIT_SP, settings.countdownSp());
            row.setTextViewTextSize(R.id.remaining_below, TypedValue.COMPLEX_UNIT_SP, settings.countdownSp());
            int vertical = fit.keepGap() ? Math.round((1 + settings.rowGapDp() / 2f)
                    * context.getResources().getDisplayMetrics().density) : 0;
            row.setViewPadding(R.id.entry, 0, vertical, 0, vertical);
            String subtitle = fit.details() ? subtitle(context, entry, settings) : "";
            boolean below = settings.showCountdown() && fit.countdownBelow() && fit.keepGap();
            boolean right = settings.showCountdown() && !fit.countdownBelow();
            row.setViewVisibility(R.id.details, !subtitle.isEmpty() || below ? View.VISIBLE : View.GONE);
            row.setTextViewText(R.id.time, subtitle);
            long days = ChronoUnit.DAYS.between(today, entry.day());
            String countdown = days <= 0 ? "今天" : days + "天后";
            row.setViewVisibility(R.id.remaining, right ? View.VISIBLE : View.GONE);
            row.setTextViewText(R.id.remaining, countdown);
            row.setViewVisibility(R.id.remaining_below, below ? View.VISIBLE : View.GONE);
            row.setTextViewText(R.id.remaining_below, countdown);
            String description = title;
            if (!subtitle.isEmpty()) description += "，" + subtitle;
            if (right || below) description += "，" + countdown;
            row.setContentDescription(R.id.entry, description);

            Uri event = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, entry.id());
            Intent detail = new Intent(Intent.ACTION_VIEW, event)
                    .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, entry.begin())
                    .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, entry.end());
            long openDate = entry.allDay() ? entry.day().atTime(12, 0).atZone(ZoneId.systemDefault())
                    .toInstant().toEpochMilli() : entry.begin();
            row.setOnClickPendingIntent(R.id.entry, click(context, 10 + index,
                    calendarAction(context, detail, calendarAction(context, viewDay(openDate), settingsActivity))));
            widget.addView(R.id.rows, row);
        }
        return widget;
    }

    // Keep responsive RemoteViews small, including the duplicated accessibility label.
    static String displayTitle(String value) {
        if (value.length() <= 160 || value.codePointCount(0, value.length()) <= 160) return value;
        return value.substring(0, value.offsetByCodePoints(0, 159)) + "…";
    }

    private static String subtitle(Context context, CalendarSource.Entry entry, WidgetSettings settings) {
        String detail = settings.showType() && entry.kind().important() ? entry.kind().label : "";
        if (!settings.showDate()) return detail;
        String date = DATES[settings.dateFormat()].format(entry.day());
        if (!detail.isEmpty()) date = detail + " · " + date;
        if (settings.clockFormat() == 3 || entry.kind().important()) return date;
        if (entry.allDay()) return date + " 全天";
        boolean use24 = settings.clockFormat() == 1
                || (settings.clockFormat() == 0 && DateFormat.is24HourFormat(context));
        return date + " " + (use24 ? TIME24 : TIME12).format(entry.time());
    }

    private static Intent viewDay(long time) {
        Uri uri = CalendarContract.CONTENT_URI.buildUpon()
                .appendPath("time").appendPath(Long.toString(time)).build();
        return new Intent(Intent.ACTION_VIEW, uri);
    }

    // Resolve explicitly. A generic VIEW handler must not receive calendar IDs or times.
    private static Intent calendarAction(Context context, Intent action, Intent fallback) {
        PackageManager manager = context.getPackageManager();
        ComponentName preferred = action.resolveActivity(manager);
        ComponentName only = null;
        int eligible = 0;
        for (android.content.pm.ResolveInfo item :
                manager.queryIntentActivities(action, PackageManager.MATCH_DEFAULT_ONLY)) {
            android.content.pm.ActivityInfo info = item.activityInfo;
            if (info == null || !info.exported || !info.enabled) continue;
            if (info.permission != null && context.checkSelfPermission(info.permission)
                    != PackageManager.PERMISSION_GRANTED) continue;
            if (manager.checkPermission(Manifest.permission.READ_CALENDAR, info.packageName)
                    != PackageManager.PERMISSION_GRANTED) continue;
            ComponentName target = new ComponentName(info.packageName, info.name);
            if (target.equals(preferred)) return new Intent(action).setComponent(target);
            only = target;
            eligible++;
        }
        // When the system has not selected a default, never guess between calendars.
        return eligible == 1 ? new Intent(action).setComponent(only) : fallback;
    }

    private static PendingIntent click(Context context, int code, Intent intent) {
        return PendingIntent.getActivity(context, code, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
