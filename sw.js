const namePrefix='studia-11-'+self.registration.scope+'-';
const cacheName=namePrefix+'1';
const root=self.registration.scope;
const shell=['./','index.html','manifest.json','launchericon-192x192.png','launchericon-512x512.png'].map(x=>new URL(x,root).href);
self.addEventListener('install',event=>event.waitUntil((async()=>{
 const c=await caches.open(cacheName);
 await c.addAll(shell.slice(0,2));
 await Promise.allSettled(shell.slice(2).map(x=>c.add(x)));
 await self.skipWaiting()
})()));
self.addEventListener('activate',event=>event.waitUntil((async()=>{
 for(const k of await caches.keys())if((k.startsWith(namePrefix)&&k!==cacheName)||k==='study-tracker-shell-v1')await caches.delete(k);
 await self.clients.claim()
})()));
self.addEventListener('fetch',event=>{
 const r=event.request;
 if(r.method!=='GET')return;
 const u=new URL(r.url);u.search='';u.hash='';
 if(!shell.includes(u.href))return;
 event.respondWith((async()=>{
  const c=await caches.open(cacheName);
  const key=shell.indexOf(u.href)<2?shell[1]:u.href;
  try{
   const res=await fetch(r);
   if(res.ok&&!res.redirected)await c.put(key,res.clone()).catch(()=>{});
   return res
  }catch{return (await c.match(key))||Response.error()}
 })())
})
