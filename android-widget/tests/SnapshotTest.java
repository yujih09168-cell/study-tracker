package com.yujih09168.studia.widget;

public final class SnapshotTest {
    static final long T=1700000000000L;
    static void check(String mode,long value,long pause,long elapsed,String label,long ms,int direction,String display) {
        Snapshot s=Snapshot.parse(mode+"/"+T+"/"+value+"/"+pause);
        Snapshot.Display d=s.at(T+elapsed);
        if(!label.equals(d.label)||ms!=d.ms||direction!=d.direction||!display.equals(d.formatted()))throw new AssertionError(mode+" "+elapsed+" "+d.formatted());
    }
    public static void main(String[] args) {
        check("idle",0,0,1000,"待機中",0,0,"00:00");
        check("up",500,0,59000,"計測中",59500,1,"00:59");
        check("up",3500000,0,100001,"計測中",3600001,1,"1:00:00");
        check("paused",3702345,0,7200000,"一時停止",3702345,0,"1:01:42");
        check("work",1500000,300000,0,"集中",1500000,-1,"25:00");
        check("work",1500000,300000,1499000,"集中",1000,-1,"00:01");
        check("work",1500000,300000,1500000,"休憩",300000,-1,"05:00");
        check("work",1500000,300000,1799000,"休憩",1000,-1,"00:01");
        check("work",1500000,300000,1800000,"休憩終了",0,0,"00:00");
        check("held",45000,300000,8000000,"集中・停止",45000,0,"00:45");
        check("rest",240000,0,10000,"休憩",230000,-1,"03:50");
        check("rest",240000,0,400000,"休憩終了",0,0,"00:00");
        check("up",1000,0,-100,"計測中",1000,1,"00:01");
        for (String input:new String[]{null,"","up/1/1/0","up/"+T+"/-1/0","bad/"+T+"/0/0","up/"+T+"/42/0/0",
            "idle/"+T+"/3/0","work/"+T+"/50000/0","work/"+T+"/200000000/300000","rest/"+T+"/3600001/0","up/"+T+"/99999999999/0"})
            if(Snapshot.parse(input)!=null)throw new AssertionError("Unexpected value");
        System.out.println("PASS: widget timing and input validation (24 cases)");
    }
}
