package com.yujih09168.studia.timer;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Toast;
import java.util.List;

/** An explicit Chrome intent, opened only by a tap in Studia. */
public final class SyncActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        handle(getIntent());
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handle(intent);
    }
    private void handle(Intent intent) {
        Uri uri=intent.getData();
        if (!Intent.ACTION_VIEW.equals(intent.getAction()) || uri==null || !"studiatimer".equals(uri.getScheme())
            || uri.toString().length()>170 || uri.getQuery()!=null || uri.getFragment()!=null) { finish();return; }
        List<String> p=uri.getPathSegments();
        if (p.size()!=6 || !"v1".equals(p.get(0)) || !p.get(1).matches("[a-f0-9]{32}")) { finish();return; }
        String token=p.get(1), wire=String.join("/",p.subList(2,6));
        Snapshot s=Snapshot.parse(wire);
        if(s==null || Math.abs(System.currentTimeMillis()-s.stamp)>300000) { finish();return; }
        String command=uri.getAuthority();
        SharedPreferences store=TimerWidget.prefs(this);
        String previous=store.getString("client","");
        if ("pair".equals(command)) {
            boolean replace=!previous.isEmpty()&&!previous.equals(token);
            AlertDialog dialog=new AlertDialog.Builder(this)
                .setTitle(replace ? "連携先を変更しますか？" : "Studia と連携しますか？")
                .setMessage("自分で Studia の「連携をオンにする」を押した場合だけ続けてください。\n\n通知を許可すると、ロック画面に時間と計測状態が表示されます。科目や学習履歴は受け取りません。")
                .setNegativeButton("閉じる",(d,w)->finish())
                .setOnCancelListener(d->finish())
                .setPositiveButton("連携する",(d,w)->{
                    if (save(token,wire)) {
                        store.edit().putBoolean("pair_prompt",true).apply();
                        startActivity(new Intent(this, SetupActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
                    }
                    finish();
                }).create();
            dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            dialog.show();
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setFilterTouchesWhenObscured(true);
            return;
        }
        if (token.equals(previous)) {
            if ("unlink".equals(command)) {
                store.edit().clear().apply();
                TimerWidget.refresh(this);
            } else if ("sync".equals(command)) {
                Snapshot last=Snapshot.parse(store.getString("state",null));
                if (last==null || s.stamp>=last.stamp) save(token,wire);
            }
        } else if ("sync".equals(command)&&previous.isEmpty()) {
            Toast.makeText(this,"Studia でロック画面の連携をやり直してください",Toast.LENGTH_SHORT).show();
        }
        finish();
        overridePendingTransition(0,0);
    }
    private boolean save(String token,String wire) {
        boolean ok=TimerWidget.prefs(this).edit().putString("client",token).putString("state",wire).commit();
        if(ok) TimerWidget.refresh(this);
        else Toast.makeText(this,"タイマーを保存できませんでした",Toast.LENGTH_SHORT).show();
        return ok;
    }
}
