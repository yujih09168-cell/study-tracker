"""Exercise a clean emulator; no phone or personal records are involved."""
from pathlib import Path
import subprocess as sp
import time,re,xml.etree.ElementTree as ET
import secrets
out=Path('phone')
pkg='com.yujih09168.studia.timer'
token=secrets.token_hex(16)
def adb(*cmd):
    return sp.check_output(['adb',*map(str,cmd)],timeout=45)
def shell(*args):
    return adb('shell',*args).decode().strip()
def see(name):
    time.sleep(1.8)
    required={'pair':'連携する','setup':'ホーム画面に追加','pin':'Studia ロック画面','running':'計測中','running2':'計測中','pause':'一時停止','focus':'集中','rest':'休憩','idle':'待機中','off':'未連携'}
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
    uri=f'studiatimer://{verb}/v1/{token}/{mode}/{stamp}/{ms}/{rest}'
    result=shell('am','start','-a','android.intent.action.VIEW','-c','android.intent.category.BROWSABLE','-d',uri,'-p',pkg)
    assert 'Error' not in result,result
def shot(name):
    (out/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
def lock(name):
    shell('input','keyevent','KEYCODE_SLEEP')
    time.sleep(2)
    shell('input','keyevent','KEYCODE_WAKEUP')
    time.sleep(2)
    shot(name)
    print(name,[l.strip() for l in shell('dumpsys','window','policy').splitlines()
            if 'showing=' in l or 'KeyguardShowing' in l or 'inputRestricted' in l][:6])
def unlock():
    shell('input','swipe',530,2030,530,200,410)
    time.sleep(1)
def check(active):
    time.sleep(1)
    lines=[l.strip()[:290] for l in shell('dumpsys','notification').splitlines() if 'NotificationRecord(' in l and 'pkg='+pkg+' ' in l]
    print("records",lines[:3])
    assert bool(lines)==active,(active,lines[:1])
try:
    shell('input','keyevent','KEYCODE_HOME')
    time.sleep(3)
    shell('settings','put','system','screen_off_timeout',600000)
    shell('locksettings','set-disabled','false')
    send('pair','idle')
    tap(see('pair'),'連携する')
    tap(see('permission'),'Allow','許可')
    setup=see('setup')
    assert any('通知オン' in n.get('text','') for n in setup)
    check(False)
    shell('input','keyevent','KEYCODE_HOME')
    send('sync','up',123000)
    check(True)
    shell('cmd','statusbar','expand-notifications')
    time.sleep(2);shot('drawer')
    shell('cmd','statusbar','collapse')
    lock('running')
    time.sleep(3)
    shot('running2')
    unlock()
    send('sync','paused',3723000)
    check(True)
    lock('paused')
    unlock()
    send('sync','work',1500000,300000)
    check(True)
    lock('focus')
    unlock()
    send('sync','rest',300000)
    check(True)
    lock('rest')
    unlock()
    send('sync','idle')
    check(False)
    lock('ended')
    unlock()
    send('sync','up',123000)
    check(True)
    send('unlink','idle')
    check(False)
    print('PASS notification permission, stopwatch, pause, countdown, rest, finish and unlink without launcher widget')
finally:
    shot('last')
    print([l for l in shell('dumpsys','activity','activities').splitlines() if 'topResumedActivity' in l][:2])
    print(shell('logcat','-d','-s','AndroidRuntime:E','AppWidgetHostView:E','RemoteViews:E','NotificationService:E')[-2900:])
