const cp=require("node:child_process"),fs=require("node:fs"),assert=require("node:assert");
const wait=n=>new Promise(y=>setTimeout(y,n));
const adb=(...a)=>cp.execFileSync("adb",a,{maxBuffer:8*1024*1024,timeout:30000});
function screen(name){fs.writeFileSync("phone/"+name+".png",adb("exec-out","screencap","-p"));}
async function main(){
 let tab;
 for(let i=0;i<20&&!tab;i++){
  try{let tabs=await fetch('http://127.0.0.1:9222/json/list').then(x=>x.json());
  tab=tabs.find(t=>t.url.startsWith("http://127.0.0.1:8010/"));}catch{}
  if(!tab)await wait(1000);
 }
 assert(tab,"Local test page not loaded");
 const ws=new WebSocket(tab.webSocketDebuggerUrl);
 const pending=new Map();let seq=0;
 ws.onmessage=e=>{const m=JSON.parse(e.data);if(m.id){pending.get(m.id)(m.result);pending.delete(m.id)}else if(m.method==='Runtime.exceptionThrown')console.log('JS error',m.params.exceptionDetails.exception?.description)};
 await new Promise((resolve,reject)=>{ws.onopen=resolve;ws.onerror=reject});
 const cdp=(method,params={})=>new Promise(y=>{pending.set(++seq,y);ws.send(JSON.stringify({method,params,id:seq}));});
 const read=async expression=>(await cdp('Runtime.evaluate',{expression,returnByValue:true})).result.value;
 const tap=async selector=>{
  const pt=await read('(()=>{const b=document.querySelector('+JSON.stringify(selector)+');if(!b)return null;b.scrollIntoView({block:"center"}); const r=b.getBoundingClientRect();return {x:r.left+r.width/2,y:r.top+r.height/2}})()');
  assert(pt,"Missing "+selector);
  await wait(300);
  await cdp("Input.dispatchTouchEvent",{type:"touchStart",touchPoints:[pt]});
  await cdp("Input.dispatchTouchEvent",{type:"touchEnd",touchPoints:[]});
  await wait(1300);
 };
 await cdp('Runtime.enable');
 const view=()=>read('({pip:!!document.pictureInPictureElement,time:document.getElementById("clock")?.innerText,hidden:document.hidden,mini:document.getElementById("miniLabel")?.innerText,modal:document.querySelector("dialog[open]")?.innerText.slice(0,130),label:document.querySelector("video")?.readyState})');
 console.log('Device',await read('({agent:navigator.userAgent,support:document.pictureInPictureEnabled,request:typeof HTMLVideoElement.prototype.requestPictureInPicture,capture:typeof HTMLCanvasElement.prototype.captureStream,content:document.body.innerText.slice(0,90)})'));
 screen("home");
 await tap(".quick .primary");
 console.log("started",await view());screen('timer');
 await tap('[data-a="miniClock"]');await wait(3000);
 console.log("open",await view());screen("open");
 if(!(await read("document.hidden")))adb('shell','input','keyevent','KEYCODE_HOME');
 await wait(8500);screen('one');
 console.log("home",await view());
 await wait(6500);screen('two');
 console.log("after",await view());
 const info=adb("shell","dumpsys","activity","activities").toString().split('\n').filter(l=>/mode=pinned|topResumedActivity/.test(l)).slice(0,5);console.log("activities",info);
 assert(info.some(l=>l.includes("mode=pinned")),"no Android PiP task");
 assert(await read('document.hidden&&!!document.pictureInPictureElement'),"PiP not on home");
 await wait(5900);screen('three');
 console.log("later",await view());
 // Switch the synthetic session to a Pomodoro that ends in 18 seconds.
 await read('update({autoReview:false,rest:5});timer.limit=1500000;timer.startedAt=Date.now()-1482000;render();true');
 await wait(4000);screen("countdown");console.log("countdown",await view());
 await wait(15500);screen("rest");console.log("rest",await view());
 assert(await read('timer.break&&records.length===1&&!!document.pictureInPictureElement'),"break switch failed");
 await read('actions.discard();true');
 await wait(2800);console.log("end",await view());screen("end");
 assert(await read('!timer&&!document.pictureInPictureElement'),"PiP left behind");
 ws.close();
}
const timeout=setTimeout(()=>{screen('timeout');process.exit(1)},155000);
main().then(()=>{clearTimeout(timeout);console.log("PASS: Android PiP opened");process.exit(0)},err=>{console.log(err);screen("problem");process.exit(1)});
