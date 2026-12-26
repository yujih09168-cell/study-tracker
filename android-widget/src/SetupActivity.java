package com.yujih09168.studia.widget;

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
        TimerWidget.refresh(this);
        boolean paired=TimerWidget.prefs(this).contains("client");
        boolean pinned=TimerWidget.widgetIds(this).length>0;
        column.removeAllViews();
        label("Studia   /   Android",16,mint,true,0);
        label("ホーム画面タイマー",26,ink,true,12);
        label((paired?"✓ 連携済み":"○ 未連携")+"     "+(pinned?"✓ 追加済み":"○ 未追加"),15,soft,false,14);
        if(!paired){
            label("1  ·  Studia と連携",19,ink,true,28);
            label("いつもの Studia で「ホーム画面にタイマーを表示」を開き、「連携をオンにする」を押してください。",15,soft,false,8);
            button("Studia の連携設定を開く",true,v->open(true));
        }
        if(!pinned){
            label((paired?"":"2  ·  ")+"ウィジェットを配置",19,ink,true,26);
            AppWidgetManager m=AppWidgetManager.getInstance(this);
            if(m.isRequestPinAppWidgetSupported()) button("ホーム画面に追加",paired,v->{
                try{
                    if(m.requestPinAppWidget(new ComponentName(this,TimerWidget.class),null,null)) return;
                }catch(IllegalStateException | SecurityException ignored){}
                Toast.makeText(this,"ホーム画面を長押しして追加してください",Toast.LENGTH_LONG).show();
            });
            label("手動でも追加できます。ホーム画面の余白を長押しして「ウィジェット」から「Studia タイマー」を選びます。",15,soft,false,12);
        }
        if(paired){
            label("使い方",18,ink,true,26);
            label("Studia でタイマーを開始してホームに戻ると、時間が進みます。タップすると Studia が開きます。",15,soft,false,8);
            label("時間がずれたら Studia のウィジェット設定で「今の時間を再送」を押してください。",14,soft,false,12);
            button("Studia を開く",pinned,v->open(false));
            button("この端末の連携を解除",false,v->new AlertDialog.Builder(this)
                .setTitle("連携を解除しますか？")
                .setMessage("表示用の時間を消去します。Studia 本体の計測と記録は残ります。Studia のウィジェット設定でも連携をオフにしてください。")
                .setPositiveButton("解除",(d,w)->{
                    TimerWidget.prefs(this).edit().clear().apply();
                    TimerWidget.refresh(this);
                    finish();
                }).setNegativeButton("戻る",null).show());
        }
        label("表示専用  ·  通信権限なし  ·  v2.1",12,soft,false,24);
    }
    private void open(boolean settings) {
        try { startActivity(TimerWidget.site(settings)); finish(); }
        catch(ActivityNotFoundException ignored) { Toast.makeText(this,"元の Studia を開いてください",Toast.LENGTH_LONG).show(); }
    }
}
