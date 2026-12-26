package com.yujih09168.studia.timer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.view.View;
import android.widget.RemoteViews;

/** Only a clock and study phase are public. The system ticks the view without polling the PWA. */
final class TimerNotice {
    private static final int ID=24;
    static final String CHANNEL="timer_lock";
    static final String ENABLED="lock_enabled";

    static boolean allowed(Context ctx) {
        NotificationManager nm=ctx.getSystemService(NotificationManager.class);
        NotificationChannel c=nm.getNotificationChannel(CHANNEL);
        return nm.areNotificationsEnabled() && (c==null || c.getImportance()!=NotificationManager.IMPORTANCE_NONE);
    }
    static void channel(Context ctx) {
        NotificationChannel c=new NotificationChannel(CHANNEL,"勉強タイマー",NotificationManager.IMPORTANCE_DEFAULT);
        c.setDescription("計測中や一時停止中に時間を表示します。");
        c.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        c.setShowBadge(false);
        c.setSound(null,null);
        c.enableVibration(false);
        ctx.getSystemService(NotificationManager.class).createNotificationChannel(c);
    }
    static boolean show(Context ctx,Snapshot s,Snapshot.Display d,long elapsed) {
        NotificationManager nm=ctx.getSystemService(NotificationManager.class);
        if (s==null || s.mode.equals("idle") || (d.direction==0 && (s.mode.equals("work")||s.mode.equals("rest")))
            || !TimerWidget.prefs(ctx).getBoolean(ENABLED,false) || !allowed(ctx)) {
            nm.cancel(ID);
            return false;
        }
        channel(ctx);
        RemoteViews content=new RemoteViews(ctx.getPackageName(),R.layout.notice);
        content.setTextViewText(R.id.notice_phase,d.label);
        content.setViewVisibility(R.id.notice_live,d.direction==0 ? View.GONE : View.VISIBLE);
        content.setViewVisibility(R.id.notice_fixed,d.direction==0 ? View.VISIBLE : View.GONE);
        content.setChronometerCountDown(R.id.notice_live,d.direction<0);
        content.setChronometer(R.id.notice_live,elapsed-d.direction*d.ms,null,d.direction!=0);
        content.setTextViewText(R.id.notice_fixed,d.formatted());
        PendingIntent open=PendingIntent.getActivity(ctx,24,TimerWidget.site(false),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder=new Notification.Builder(ctx,CHANNEL)
            .setSmallIcon(R.drawable.ic_timer).setColor(0xFF18786E)
            .setVisibility(Notification.VISIBILITY_PUBLIC).setCategory(Notification.CATEGORY_STATUS)
            .setOnlyAlertOnce(true).setOngoing(true).setShowWhen(false)
            .setContentTitle(d.label).setContentText(d.direction==0?d.formatted():"Studia タイマー")
            .setContentIntent(open).setStyle(new Notification.DecoratedCustomViewStyle())
            .setCustomContentView(content).setCustomBigContentView(content.clone());
        // Avoid a negative countdown when the system defers the phase transition in deep sleep.
        if(d.direction<0)builder.setTimeoutAfter(d.ms);
        try {nm.notify(ID,builder.build());return true;}
        catch(SecurityException denied){return false;}
    }
}
