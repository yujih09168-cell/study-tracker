"""Pin and exercise the home widget on a disposable emulator."""
from device import shell, send, tap, see, match, re, pkg, time

def clock(nodes):
    for n in nodes:
        if re.fullmatch(r'\d+:\d\d(:\d\d)?',n.get('text','')) and pkg+':id/' in n.get('resource-id',''):
            return n.get('text')
    raise RuntimeError("no timer")
try:
    shell('input','keyevent','KEYCODE_HOME')
    time.sleep(5)
    shell('settings','put','system','screen_off_timeout',600000)
    send('pair','idle')
    tap(see('pair'),'連携する')
    tap(see('permission'),'Allow','許可')
    tap(see('setup'),'ホーム画面に追加')
    tap(see('pin'),'Add to home screen','Add automatically','Add','ホーム画面に追加','自動的に追加')
    time.sleep(3)
    home=see('home')
    if not any(n.get('text')=='待機中' for n in home):
        shell('input','keyevent','KEYCODE_HOME')
        home=see('launcher')
    if not any(n.get('text')=='待機中' for n in home):
        shell('input','swipe',930,1100,100,1100,350)
        home=see('launcher2')
    match(home,'待機中')
    send('sync','up',123000)
    a=see('running')
    match(a,'計測中')
    b=see('running2')
    assert clock(a)!=clock(b)
    send('sync','paused',3723000)
    c=see('pause')
    match(c,'一時停止')
    assert clock(c)=='1:02:03'
    send('sync','work',1500000,300000)
    d=see('focus')
    match(d,'集中')
    assert clock(d).startswith('24:')
    send('sync','rest',300000)
    match(see('rest'),'休憩')
    send('sync','idle')
    match(see('idle'),'待機中')
    send('unlink','idle')
    match(see('off'),'未連携')
    print('PASS Android home widget launcher flow')
finally:
    print([l for l in shell('dumpsys','activity','activities').splitlines() if 'topResumedActivity' in l][:2])
    log=shell('logcat','-d','-s','AndroidRuntime:E','AppWidgetHostView:E','RemoteViews:E')
    print(log[-3500:])
