package io.github.auseam.agendawidget;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ContentUris;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.CalendarContract;
import java.time.ZoneId;

/** Resolve the viewer when the widget is tapped, even if the launcher cached its last view. */
public final class EventLinkActivity extends Activity {
    private static final String DAY = "day";
    private static final String ID = "id";

    static Intent pending(Context context, CalendarSource.Entry entry) {
        long day = entry.allDay()
                ? entry.day().atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                : entry.begin();
        return new Intent(context, EventLinkActivity.class)
                .setData(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, entry.id()))
                .putExtra(ID, entry.id())
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, entry.begin())
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, entry.end())
                .putExtra(DAY, day);
    }

    static Intent destination(Context context, Intent tap) {
        long id = tap.getLongExtra(ID, -1);
        if (id < 0 || context.checkSelfPermission(Manifest.permission.READ_CALENDAR)
                != PackageManager.PERMISSION_GRANTED) return null;

        // Rebuild the request from primitives. Never forward an incoming Intent.
        Intent detail = new Intent(Intent.ACTION_VIEW,
                ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id))
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,
                        tap.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, 0))
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME,
                        tap.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, 0));
        Intent viewer = AgendaWidget.calendarAction(context, detail, null);
        if (viewer != null) return viewer;
        return AgendaWidget.calendarAction(context, AgendaWidget.viewDay(tap.getLongExtra(DAY, 0)), null);
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            Intent viewer = destination(this, getIntent());
            if (viewer != null) {
                startActivity(viewer);
                return;
            }
            showSettings();
        } catch (ActivityNotFoundException | SecurityException noLongerAvailable) {
            showSettings();
        } finally {
            finish();
        }
    }

    private void showSettings() {
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP));
    }
}
