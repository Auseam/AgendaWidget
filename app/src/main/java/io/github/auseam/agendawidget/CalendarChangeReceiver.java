package io.github.auseam.agendawidget;

import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.CalendarContract;

public final class CalendarChangeReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        Uri data = intent.getData();
        if (!Intent.ACTION_PROVIDER_CHANGED.equals(intent.getAction()) || data == null
                || !CalendarContract.AUTHORITY.equals(data.getAuthority())) {
            return;
        }
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, AgendaWidget.class));
        if (ids.length == 0) return;
        AgendaWidget.queueUpdate(context, manager, ids, goAsync());
    }
}
