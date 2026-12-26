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
import sys
action=sys.argv[1]
def labels(nodes):
    return [n.get('text') for n in nodes]
def handle(nodes):
    if "Open" in labels(nodes):
        tap(nodes,'Open')
        return see("opened"+action)
    return nodes
if action=="welcome":
    welcome=see("welcome")
    if "No thanks" in labels(welcome):
        tap(welcome,"No thanks")
        time.sleep(2)
elif action=="link":
    nodes=handle(see("link"))
    tap(nodes,"連携する")
    perm=see("permission")
    tap(perm,'Allow','許可')
    setup=see("setup")
    assert any("通知オン" in t for t in labels(setup))
    shell("input","keyevent","KEYCODE_BACK")
    time.sleep(3)
elif action in ("check","pause"):
    nodes=handle(see(action))
    check(True)
    lock("lock"+action)
    if action=="check":
        time.sleep(4)
        shot("changed")
    unlock()
    time.sleep(2)
elif action=="finish":
    handle(see("finish"))
    check(False)
