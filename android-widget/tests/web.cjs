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
 const ui=step=>cp.execFileSync("python3",["-u","android-widget/tests/web.py",step],{stdio:"inherit",timeout:79000});
 ui("welcome");screen("web");
 await tap('[data-a="widget"]');screen('onboarding');
 await tap('[data-a="linkWidget"]');
 ui("link");
 console.log('page',await read('document.body.innerText.slice(0,200)'));
 screen("linked");
 await tap(".quick .primary");
 ui("start");screen("started");
 console.log('timer',await read('document.body.innerText.slice(0,200)'));
 await tap('[data-a="toggle"]');
 ui("pause");
 await tap('[data-a="cancel"]');
 await tap('#modal form button.primary');
 ui("finish");
 // Lock after finishing the interactive checks, leaving the UI untouched while locked.
 await tap(".quick .primary");
 ui("check");
 ws.close();
}
const timeout=setTimeout(()=>{screen('timeout');process.exit(1)},190000);
main().then(()=>{clearTimeout(timeout);console.log("PASS: web timer synchronized to locked device");process.exit(0)},err=>{console.log(err);screen("problem");process.exit(1)});
