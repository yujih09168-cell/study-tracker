"""Drive the native half of the browser test on a disposable emulator."""
from device import shell, tap, see, check, shot, lock, unlock, time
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
elif action in ("start","pause","check"):
    nodes=handle(see("browser"+action))
    check(True)
    if action=="pause":
        shell("cmd","statusbar","expand-notifications")
        time.sleep(2)
        shot("paused")
        shell("cmd","statusbar","collapse")
        time.sleep(1)
    if action=="check":
        lock("lockcheck")
        time.sleep(4)
        shot("changed")
elif action=="finish":
    handle(see("finish"))
    check(False)
