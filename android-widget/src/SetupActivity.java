package com.yujih09168.studia.timer;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public final class SetupActivity extends Activity {
    private final int ink=0xFFF1F6FF, soft=0xFFB8CDE4, mint=0xFF8BEBDC;
    private LinearLayout column;
    private int dp(int n) {return Math.round(getResources().getDisplayMetrics().density*n);}
    private void label(String text,int size,int color,boolean bold,int gap) {
        TextView t=new TextView(this);
        t.setText(text);t.setTextSize(size);t.setTextColor(color);
        t.setLineSpacing(dp(2),1.1f);
        if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0,dp(gap),0,0);
        column.addView(t);
    }
    private void button(String text,boolean primary,View.OnClickListener listener) {
        Button b=new Button(this);
        b.setAllCaps(false);b.setText(text);b.setTextSize(16);b.setTextColor(primary?0xFF0C2035:ink);
        b.setMinHeight(dp(54));b.setOnClickListener(listener);
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(primary?mint:0xFF233C56);bg.setCornerRadius(dp(16));
        b.setBackground(bg);b.setPadding(dp(10),dp(10),dp(10),dp(10));
        LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-1,-2);
        l.topMargin=dp(14);column.addView(b,l);
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll=new ScrollView(this);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i;
        });
        column=new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);column.setGravity(Gravity.CENTER_VERTICAL);
        column.setPadding(dp(24),dp(30),dp(24),dp(30));
        scroll.addView(column);
        setContentView(scroll);
    }
    @Override public void onResume() {
        super.onResume();
        android.content.SharedPreferences prefs=TimerWidget.prefs(this);
        if (prefs.contains("client") && prefs.getBoolean("pair_prompt",false)) {
            prefs.edit().remove("pair_prompt").apply();
            enableLock();
        } else draw();
    }
    private void enableLock() {
        TimerNotice.channel(this);
        if(android.os.Build.VERSION.SDK_INT>=33 &&
                checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED) {
            draw();
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},24);
            return;
        }
        TimerWidget.prefs(this).edit().putBoolean(TimerNotice.ENABLED,true).apply();
        draw();
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants) {
        super.onRequestPermissionsResult(request,permissions,grants);
        if(request!=24)return;
        boolean ok=grants.length>0 && grants[0]==android.content.pm.PackageManager.PERMISSION_GRANTED;
        TimerWidget.prefs(this).edit().putBoolean("asked",true).putBoolean(TimerNotice.ENABLED,ok).apply();
        draw();
    }
    private void settings() {
        android.content.Intent i=new android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName());
        try{startActivity(i);}catch(ActivityNotFoundException e){
            Toast.makeText(this,"設定アプリで「Studia ロック画面」の通知を確認してください",Toast.LENGTH_LONG).show();
        }
    }
    private void draw() {
        TimerWidget.refresh(this);
        android.content.SharedPreferences prefs=TimerWidget.prefs(this);
        boolean paired=prefs.contains("client");
        boolean enabled=TimerNotice.allowed(this)&&prefs.getBoolean(TimerNotice.ENABLED,false);
        boolean pinned=TimerWidget.widgetIds(this).length>0;
        column.removeAllViews();
        label("Studia   /   Android",16,mint,true,0);
        label("ロック画面タイマー",26,ink,true,12);
        if(!paired){
            label("Studia と連携してください",18,ink,true,26);
            label("いつもの Studia で「ロック画面にタイマーを表示」を開き、「連携をオンにする」を押します。",15,soft,false,10);
            button("Studia の連携設定を開く",true,v->open(true));
        } else {
            label(enabled?"✓ 連携済み　・　通知オン":"✓ 連携済み　・　通知オフ",16,mint,true,16);
            if(enabled){
                label("いつもの Studia で計測を開始して、スマホをロックしてください。画面を点けると時間が見られます。",16,ink,false,22);
                button("Studia を開く",true,v->open(false));
                label("通知は時間と状態だけを表示します。アイコンしか見えないときは、端末のロック画面の通知を「一覧」にしてください。",14,soft,false,16);
                button("ロック画面の通知をオフ",false,v->{
                    prefs.edit().putBoolean(TimerNotice.ENABLED,false).apply(); draw();
                });
            } else {
                label("通知を許可すると、ロック画面に時間と状態が表示されます。科目や履歴は表示しません。",15,soft,false,18);
                if(!TimerNotice.allowed(this) && (android.os.Build.VERSION.SDK_INT<33 || prefs.getBoolean("asked",false))){
                    button("通知設定を開く",true,v->{
                        prefs.edit().putBoolean(TimerNotice.ENABLED,true).apply();
                        settings();
                    });
                } else button("通知をオンにする",true,v->enableLock());
                button("Studia を開く",false,v->open(false));
            }
            if(!pinned) {
                AppWidgetManager m=AppWidgetManager.getInstance(this);
                if(m.isRequestPinAppWidgetSupported())button("ホーム画面に追加",false,v->{
                    try{
                        if(m.requestPinAppWidget(new ComponentName(this,TimerWidget.class),null,null))return;
                    }catch(IllegalStateException | SecurityException ignored){}
                    Toast.makeText(this,"ホームの余白を長押ししてウィジェットを追加してください",Toast.LENGTH_LONG).show();
                });
            }
            button("この端末の連携を解除",false,v->new AlertDialog.Builder(this)
                .setTitle("連携を解除しますか？")
                .setMessage("通知と表示用の時間を消します。Studia 本体の計測と記録は残ります。Studia 側の連携もオフにしてください。")
                .setPositiveButton("解除",(d,w)->{
                    prefs.edit().clear().apply();TimerWidget.refresh(this);finish();
                }).setNegativeButton("戻る",null).show());
        }
        label("表示専用  ·  通信権限なし  ·  v2.4",12,soft,false,22);
    }
    private void open(boolean settings) {
        try { startActivity(TimerWidget.site(settings)); finish(); }
        catch(ActivityNotFoundException ignored) { Toast.makeText(this,"元の Studia を開いてください",Toast.LENGTH_LONG).show(); }
    }
}
