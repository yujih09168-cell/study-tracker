const assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs');
const js=fs.readFileSync('index.html','utf8').split('<script>')[1].split('</script>')[0];
const data=new Map(), out=[],later=[];
let time=Date.parse('2026-12-21T14:30:00+09:00'), storeFail=false,el,run,doc;
const recKey='study_time_records_v1';
function flush(){while(later.length)later.shift()()}
function node(id){
 return el[id]??={handlers:{},innerHTML:'',open:false,scrollTop:0,addEventListener(n,f){this.handlers[n]=f},
  classList:{add(){},remove(){}},querySelector:node,setAttribute(){},scrollIntoView(){},
  close(){if(this.open){this.open=false;if(this.handlers.close)later.push(this.handlers.close)}},showModal(){this.open=true}}
}
function boot(code=js){
 el={};later.length=0;
 doc=Object.assign(node('document'),{querySelector:node,getElementById:node,hidden:false,body:node('body')});
 const ctx=vm.createContext({URL,localStorage:{setItem:(k,v)=>{if(storeFail)throw Error('quota');data.set(k,v)},getItem:k=>data.get(k)??null,removeItem:k=>data.delete(k)},document:doc,window:{addEventListener(){},scrollTo(){}},navigator:{},Date:class extends Date{constructor(...a){if(a.length)super(...a);else super(time)}static now(){return time}},setTimeout(){},clearTimeout(){},setInterval(){},queueMicrotask:f=>later.push(f),
 FormData:class {constructor(form){return Object.entries(form.values).map(([k,v])=>[k,String(v)])}}
 });
 vm.runInContext(code,ctx);
 run=s=>{const v=vm.runInContext(s,ctx);flush();return v};
 flush();
}
const submit=values=>{
 assert.equal(el.modal.open,true);
 el.form.values=values;
 el.form.onsubmit({preventDefault(){},target:el.form});flush()
};
const capture=key=>out.push([key,el.app.innerHTML,el.modal.open?el.modal.innerHTML:'']);
const persisted=()=>JSON.parse(data.get(recKey));
const scores={focus:5,understanding:4,fatigue:2};
const test=(label,cb)=>{cb();console.log('PASS',label)};
const reset=(d='2026-12-25')=>{time=Date.parse(d+'T14:00:00+09:00');data.clear();boot()};
function android(){
 run(`navigator.userAgent="Mozilla Android 15";window.out=[];window.crypto={getRandomValues:x=>x.fill(208)};window.history={replaceState(){location.hash=""}};
 window.location=globalThis.location={href:"https://example.test/app/?secret=foo#widget",pathname:"/app/",hash:"",assign:url=>window.out.push(url)};render()`);
}
function packet(n=-1){
 const link=run('window.out.at('+n+')');
 assert.ok(!link.includes('secret')&&!link.includes('迷った')&&!link.includes('国語'));
 const m=link.match(/^intent:\/\/(sync|pair|unlink)\/v1\/([a-f0-9]{32})\/(up|paused|idle|work|held|rest)\/(\d{13})\/(\d+)\/(\d+)#Intent;scheme=studiatimer;package=com\.yujih09168\.studia\.timer;S\.browser_fallback_url=([^;]+);end$/);
 assert.ok(m);assert.equal(decodeURIComponent(m[7]),'https://example.test/app/#lock-'+(m[1]==='unlink'?'off':'missing'));
 return [m[1],m[3],+m[4],+m[5],+m[6]];
}
test('Android setup is opt-in, pairing includes only anonymous time fields; pause and resume preserve original duration',()=>{
 reset();android();run('actions.widget()');capture('widgetsetup');
 assert.match(el.modal.innerHTML,/連携をオンにする/);
 run('actions.close();start("国語");actions.widget()');assert.equal(run('window.out.length'),0);
 time+=86567;run('actions.linkWidget()');assert.deepEqual(packet(),['pair','up',time,86567,0]);
 assert.equal(run('widgetClient().length'),32);
 doc.hidden=true;doc.handlers.visibilitychange();doc.hidden=false;doc.handlers.visibilitychange();assert.equal(run('timer.leaves'),0);
 time+=2000;run('actions.toggle()');assert.deepEqual(packet(),['sync','paused',time,88567,0]);
 time+=31000;run('actions.toggle()');assert.deepEqual(packet(),['sync','up',time,88567,0]);
 time+=11000;doc.hidden=true;doc.handlers.visibilitychange();doc.hidden=false;doc.handlers.visibilitychange();assert.equal(run('timer.leaves'),1);
 assert.equal(run('window.out.length'),3);run('actions.widget()');capture('widgeton');
 run("actions.resendWidget()");assert.deepEqual(packet(),['sync','up',time,99567,0]);
 run('actions.finish()');assert.deepEqual(packet(),['sync','idle',time,0,0]);assert.equal(persisted().length,1);assert.equal(persisted()[0].minutes,2);
 run("actions.close();actions.widget();actions.unlinkWidget()");assert.equal(run('widgetClient()'),'');assert.deepEqual(packet(),['unlink','idle',time,0,0]);
 run("start('数学')");assert.equal(run('window.out.length'),6);
});
test('Pomodoro pushes work and pauses, automatic transition sends no background intent, next or cancel sends once',()=>{
 reset();android();run("actions.widget();actions.linkWidget();update({autoReview:false,work:15,rest:3});actions.mode(1);start('英語')");
 assert.deepEqual(packet(),['sync','work',time,900000,180000]);
 time+=50000;run('toggle()');assert.deepEqual(packet(),['sync','held',time,850000,180000]);
 time+=50000;run('toggle()');assert.deepEqual(packet(),['sync','work',time,850000,180000]);
 time+=855000;run("tick()");assert.equal(run("window.out.length"),4);assert.equal(persisted()[0].minutes,15);
 run("actions.resendWidget()");assert.deepEqual(packet(),['sync','rest',time,175000,0]);
 run("actions.next()");assert.equal(run("window.out.length"),6);assert.deepEqual(packet(),['sync','work',time,900000,180000]);
 run("actions.cancel()");submit({});assert.deepEqual(packet(),['sync','idle',time,0,0]);assert.equal(persisted().length,1);
});
test('Browser fallback, disabled storage, non-Android and launcher entry are safe and retain original timer',()=>{
 reset();run("actions.widget()");assert.doesNotMatch(el.modal.innerHTML,/data-a="linkWidget"/);run("actions.close()");
 android();run("window.location.hash='#widget';openWidgetHash()");assert.equal(el.modal.open,true);
 storeFail=true;run("linkWidget()");assert.equal(run('window.out.length'),0);storeFail=false;
 run("linkWidget();start('物理');window.location.hash='#lock-missing';openWidgetHash()");
 assert.equal(run("widgetClient()"),'');assert.match(el.modal.innerHTML,/専用アプリを開けません/);capture('missing');
 assert.equal(run("timer.subject"),'物理');run('actions.close();toggle()');assert.equal(run('window.out.length'),2);
 run('actions.widget();linkWidget();window.location.assign=()=>{throw Error("external app unavailable")};toggle()');
 assert.equal(run("timer.status"),'running');time+=60000;run("finish()");assert.equal(persisted()[0].minutes,1);
});
test('A widget-enabled reload does not relaunch the helper, and failed persistence never sends a command',()=>{
 reset();android();run("actions.widget();actions.linkWidget();start('歴史')");
 boot();android();assert.equal(run("window.out.length"),0);assert.equal(run("timer.subject"),'歴史');
 storeFail=true; run("toggle()");storeFail=false; assert.equal(run("window.out.length"),0);assert.equal(run("timer.status"),'running');
 time+=10000;run('finish()');assert.deepEqual(packet(),['sync','paused',time,10000,0]);submit({});
 assert.deepEqual(packet(),['sync','idle',time,0,0]);assert.equal(persisted().length,1);
});

test('PWA package matches Android manifest; wire protocol excludes study content',()=>{
 const manifest=fs.readFileSync('android-widget/AndroidManifest.xml','utf8');
 assert.ok(manifest.includes('package="'+run('widgetPackage')+'"'));
 assert.equal((manifest.match(/<uses-permission/g)||[]).length,1);
 assert.ok(manifest.includes('android.permission.POST_NOTIFICATIONS'));
 reset();android();run('linkWidget()');
 run("start('英語 / ? ; # / privacy-token')");
 assert.equal(run('window.out.length'),2);assert.ok(!run('window.out[1]').includes('privacy-token'));
 assert.equal(packet()[1],'up');
});
test('Lock-screen onboarding route and legacy 2.1 widget stay distinct, with no mini player',()=>{
 reset();android();
 assert.doesNotMatch(js,/小窓|pictureInPicture|PictureInPicture|captureStream|toggleMini/);
 assert.match(el.app.innerHTML,/ロック画面にタイマーを表示/);
 run("location.hash='#lock';openWidgetHash()");
 assert.match(el.modal.innerHTML,/Studia-Timer-2.4.apk/);
 assert.equal(run("window.out.length"),0);
 run("actions.close();localStorage.setItem(legacyKey,'d'.repeat(32));start('数学')");
 assert.match(run("window.out.at(-1)"),/;scheme=studiawidget;package=com\.yujih09168\.studia\.widget;/);
 run('actions.widget()');assert.match(el.modal.innerHTML,/旧版の連携を解除/);
 run('actions.unlinkWidget()');assert.match(run("window.out.at(-1)"),/unlink.*;scheme=studiawidget;package=com\.yujih09168\.studia\.widget;/);
 assert.equal(run('widgetClient()'),'');
 time+=64000;run('actions.widget();actions.linkWidget()');
 assert.deepEqual(packet(),['pair','up',time,64000,0]);
 run('actions.finish()');assert.equal(persisted()[0].minutes,1);assert.equal(packet()[1],'idle');
});
