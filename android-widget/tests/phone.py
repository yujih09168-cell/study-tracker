"""Exercise a clean emulator; no phone or personal records are involved."""
from pathlib import Path
import subprocess as sp
import time,re,xml.etree.ElementTree as ET
import secrets
out=Path('phone')
pkg='com.yujih09168.studia.widget'
token=secrets.token_hex(16)
def adb(*cmd):
    return sp.check_output(['adb',*map(str,cmd)],timeout=45)
def shell(*args):
    return adb('shell',*args).decode().strip()
def see(name):
    time.sleep(1.8)
    required={'pair':'連携する','setup':'ホーム画面に追加','pin':'Studia タイマー','running':'計測中','running2':'計測中','pause':'一時停止','focus':'集中','rest':'休憩','idle':'待機中','off':'未連携'}
    nodes=[]
    for attempt in range(5):
        dest=f'/sdcard/{name}{attempt}.xml'
        result=shell('uiautomator','dump',dest)
        if 'dumped' not in result:
            time.sleep(1)
            continue
        try:
            data=adb('exec-out','cat',dest)
            nodes=list(ET.fromstring(data).iter('node'))
        except ET.ParseError:
            time.sleep(1)
            continue
        if name not in required or any(n.get('text')==required[name] for n in nodes):
            break
        time.sleep(1)
    if not nodes:
        (out/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
        raise RuntimeError('UI not ready '+name)
    (out/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
    (out/(name+'.xml')).write_bytes(data)
    print(name, [n.get('text') or n.get('content-desc') for n in nodes if n.get('text') or n.get('content-desc')][:45])
    return nodes
def tap(nodes,*labels):
    for label in labels:
        for n in nodes:
            if label.lower() in [(n.get('text') or '').lower(),(n.get('content-desc') or '').lower()]:
                x,y,r,b=map(int,re.findall(r'\d+',n.get('bounds')))
                shell('input','tap',(x+r)//2,(y+b)//2)
                return
    raise RuntimeError('Missing '+str(labels))
def match(nodes,label):
    assert any(n.get('text')==label for n in nodes),label
def send(verb,mode,ms=0,rest=0):
    stamp=int(shell('date','+%s'))*1000
    uri=f'studiawidget://{verb}/v1/{token}/{mode}/{stamp}/{ms}/{rest}'
    result=shell('am','start','-a','android.intent.action.VIEW','-c','android.intent.category.BROWSABLE','-d',uri,'-p',pkg)
    assert 'Error' not in result,result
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
