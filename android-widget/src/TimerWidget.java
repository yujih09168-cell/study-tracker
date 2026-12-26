package com.yujih09168.studia.timer;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;

public final class TimerWidget extends AppWidgetProvider {
    static final String SITE = "https://yujih09168-cell.github.io/study-tracker/";
    private static final String BOUNDARY = "com.yujih09168.studia.timer.PHASE";
    private static final int FLAGS = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences("last_timer", Context.MODE_PRIVATE);
    }
    static int[] widgetIds(Context ctx) {
        return AppWidgetManager.getInstance(ctx).getAppWidgetIds(new ComponentName(ctx, TimerWidget.class));
    }
    private static PendingIntent transition(Context ctx) {
        return PendingIntent.getBroadcast(ctx, 1, new Intent(ctx, TimerWidget.class).setAction(BOUNDARY), FLAGS);
    }
    static Intent site(boolean settings) {
        return new Intent(Intent.ACTION_VIEW, Uri.parse(SITE + (settings ? "#lock" : "")))
            .addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }
    static void refresh(Context ctx) {
        int[] ids=widgetIds(ctx);
        AlarmManager alarm=ctx.getSystemService(AlarmManager.class);
        PendingIntent boundary=transition(ctx);
        alarm.cancel(boundary);
        SharedPreferences store=prefs(ctx);
        Snapshot s=Snapshot.parse(store.getString("state", null));
        long wall=System.currentTimeMillis(), elapsed=SystemClock.elapsedRealtime();
        Snapshot.Display d=s==null ? new Snapshot.Display("未連携", 0, 0) : s.at(wall);
        boolean showing=TimerNotice.show(ctx,s,d,elapsed);
        if (ids.length!=0) renderWidget(ctx,ids,s,d,elapsed);
        if (d.direction<0 && (showing || ids.length!=0)) {
            // One update per phase, never a repeating one-second alarm.
            alarm.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,elapsed+d.ms,boundary);
        }
    }
    private static void renderWidget(Context ctx,int[] ids,Snapshot s,Snapshot.Display d,long elapsed) {
        RemoteViews view=new RemoteViews(ctx.getPackageName(), R.layout.timer);
        view.setTextViewText(R.id.phase, d.label);
        view.setTextColor(R.id.phase, d.direction==0 ? 0xFFCDDBFA : 0xFF93F5E0);
        view.setViewVisibility(R.id.live, d.direction==0 ? View.GONE : View.VISIBLE);
        view.setViewVisibility(R.id.fixed, d.direction==0 ? View.VISIBLE : View.GONE);
        // The launcher advances the chronometer while the app and browser are closed.
        // Use elapsedRealtime for ticking; rebuild from the wall clock on restore.
        view.setChronometerCountDown(R.id.live, d.direction < 0);
        view.setChronometer(R.id.live, elapsed - d.direction*d.ms, null, d.direction!=0);
        view.setTextViewText(R.id.fixed, d.formatted());
        Intent target=s==null ? new Intent(ctx, SetupActivity.class) : site(false);
        view.setOnClickPendingIntent(R.id.panel, PendingIntent.getActivity(ctx, s==null?2:3, target, FLAGS));
        AppWidgetManager.getInstance(ctx).updateAppWidget(ids, view);
    }
    @Override public void onReceive(Context ctx, Intent intent) {
        String action=intent.getAction();
        if (BOUNDARY.equals(action)||Intent.ACTION_TIME_CHANGED.equals(action)) refresh(ctx);
        else super.onReceive(ctx,intent);
    }
    @Override public void onUpdate(Context ctx, AppWidgetManager manager, int[] ids) { refresh(ctx); }
    @Override public void onEnabled(Context ctx) { refresh(ctx); }
    @Override public void onDisabled(Context ctx) {
        refresh(ctx);
    }
}
