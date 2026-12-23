// Придуманные чаты для выпущенной веб-версии и программы для Windows. setup(page) — положить чаты, msg — пришло сообщение.
const fs=require('fs'),path=require('path');const A=process.env.THEMES||path.join(__dirname,'../../TMessagesProj/src/main/assets/sladkiy_themes/');
const RU={Search:'Поиск',Message:'Сообщение',ComposerPlaceholder:'Сообщение',WeekdayToday:'Сегодня',Today:'сегодня',Online:'в сети',Typing:'печатает',UserTyping:'{user} печатает'};
const WHO={2:['Марина','sakura'],3:['Лёша','space'],4:['Едем на море','sunset'],5:['Мама','strawberry'],6:['Тимур','neon'],7:['Соня','lavender'],8:['Артём','ocean']};

const INIT=({theme,cfg,slow})=>{localStorage.getItem('sladkiygram')||localStorage.setItem('sladkiygram',JSON.stringify({theme,intro:false,liveBg:true,...cfg}));
  if(slow!==1){const P=performance.now.bind(performance),D=Date.now.bind(Date);let k=1,p0=P(),d0=D(),p1=p0,d1=d0;const now=()=>p1+(P()-p0)/k,date=()=>d1+(D()-d0)/k;performance.now=()=>now();const RD=Date;window.Date=class extends RD{constructor(...a){a.length?super(...a):super(date())}static now(){return Math.floor(date())}};
   const R=requestAnimationFrame.bind(window);window.requestAnimationFrame=f=>R(()=>f(now()));const T=setTimeout.bind(window),I=setInterval.bind(window);window.setTimeout=(f,ms=0,...a)=>T(f,ms*k,...a);window.setInterval=(f,ms=0,...a)=>I(f,ms*k,...a);window.__pace=v=>{const a=now(),c=date();p0=P();d0=D();p1=a;d1=c;k=v}}};
const INJECT=async()=>{const u=[...new Set([...document.querySelectorAll('script[src],link[rel=modulepreload]')].map(e=>e.src||e.href).concat(performance.getEntriesByType('resource').map(e=>e.name)).filter(n=>/\/index-[^/]*\.js$/.test(n)))][0];const x=await import(u);let g;
 for(const v of Object.values(x))if(typeof v==='function'&&v.length===0&&/^(function\s*[\w$]*\(\)\s*\{\s*return\s+[\w$]+;?\s*\}|\(\)\s*=>\s*[\w$]+)$/.test(v.toString().trim())){let r;try{r=v()}catch(e){continue}if(r&&r.chats&&r.users)window.getGlobal=g=v;if(r&&(typeof r.initApi==='function'||typeof r.apiUpdate==='function'||typeof r.openChat==='function'))window.getActions=v}
 const name=g.toString().match(/return\s+([\w$]+)|=>\s*([\w$]+)/).slice(1).find(Boolean);const set=Object.entries(x).filter(([,v])=>typeof v==='function'&&v.toString().length<700&&new RegExp('(^|[^\\w$.])'+name.replace(/\$/g,'\\$')+'\\s*=[^=]').test(v.toString()));
 if(set.length)window.setGlobal=set[0][1];return [u.split('/').pop(),!!window.getGlobal,!!window.getActions,set.length,set.map(([k,v])=>k+': '+v.toString().slice(0,200)).join('\n')]};
const LOGIN=()=>{
  const now=Math.floor(Date.now()/1000);const U=(id,firstName,lastName,extra={})=>({id,type:'userTypeRegular',isMin:false,firstName,lastName,phoneNumber:'',accessHash:'1',hasUsername:false,color:{color:Number(id)%7},...extra});
  const names=[['1','Вы',''],['2','Марина','К.'],['3','Лёша',''],['4','Дизайн-чат',''],['5','Мама',''],['6','Тимур',''],['7','Соня','Ветрова'],['8','Рецепты','']];
  const users={};names.forEach(([id,f,l])=>users[id]=U(id,f,l,id==='1'?{isSelf:true}:{}));
  const last={2:'Тогда до пятницы',3:'Скинь фотки с дачи',4:'Макет залил, гляньте',5:'Шарф не забудь',6:'ахаха',7:'Билеты у меня',8:'Карамель без сливок'};
  const chats={},byChatId={},order=[],lastIds={};
  names.slice(1).forEach(([id,f,l],i)=>{chats[id]={id,type:'chatTypePrivate',title:(f+' '+l).trim(),isMin:false,accessHash:'1',isListed:true,color:{color:Number(id)%7},unreadCount:i===2?3:0};order.push(id);
    const m={id:100+i,chatId:id,date:now-600*i,isOutgoing:false,senderId:id,content:{text:{text:last[id]}}};byChatId[id]={byId:{[m.id]:m},threadsById:{}};lastIds[id]=m.id});
  const talk=[[0,'Привет! Ты завтра свободна?'],[1,'После шести да, а что?'],[0,'В «Пионере» показывают «Амели», там всего один сеанс'],[0,'И кофейня рядом новая открылась'],[1,'О, я давно хотела туда'],[1,'Бери билеты, я переведу'],[0,'Взяла, ряд 6, места 11 и 12'],[1,'Супер. Встретимся у входа без десяти?'],[0,'Тогда до пятницы']];
  const byId={};talk.forEach(([o,t],i)=>{const id=200+i;byId[id]={id,chatId:'2',date:now-3000+i*240,isOutgoing:!!o,senderId:o?'1':'2',content:{text:{text:t}}}});const ids=Object.keys(byId).map(Number);
  byChatId['2']={byId,threadsById:{'-1':{localState:{listedIds:ids,viewportIds:ids,lastViewportIds:ids},threadInfo:{chatId:'2',threadId:-1,isCommentsInfo:false,messagesCount:ids.length},readState:{lastReadInboxMessageId:208,lastReadOutboxMessageId:208,unreadCount:0}}}};lastIds['2']=208;
  const g=getGlobal();setGlobal({...g,currentUserId:'1',auth:{...g.auth,state:'authorizationStateReady'},connectionState:'connectionStateReady',isSyncing:false,users:{...g.users,byId:users,statusesById:{2:{type:'userStatusOnline',expires:now+9999}}},
    chats:{...g.chats,byId:chats,listIds:{active:order},isFullyLoaded:{active:true,archived:true},totalCount:{all:7},lastMessageIds:{all:lastIds}},messages:{...g.messages,byChatId:{...byChatId}}});
};
exports.before=async(p,{theme='ocean',cfg={},slow=1}={})=>{
 await p.route(/fallback-[^/]*\.js/,async r=>{const f=await r.fetch();let t=await f.text();for(const[k,v]of Object.entries(RU))t=t.replace(new RegExp(`"${k}" = "[^"]*";`),`"${k}" = "${v}";`);await r.fulfill({response:f,body:t})});
 await p.addInitScript(INIT,{theme,cfg,slow})};
exports.fill=async p=>{
 const pics={};for(const[id,[,t]]of Object.entries(WHO))pics[id]=fs.readFileSync((id==='4'?A+'sunset-card':A+t+'-disc')+'.webp').toString('base64');
 await p.evaluate(async pics=>{const c=await caches.open('tt-media-avatars');for(const[id,d]of Object.entries(pics)){const b=Uint8Array.from(atob(d),x=>x.charCodeAt(0));for(const k of['avatar','profile'])for(const key of[`${k}${id}?a${id}`])await c.put(new Request(location.origin+'/'+encodeURIComponent(key)),new Response(b,{headers:{'content-type':'image/webp','X-Last-Access':String(Date.now())}}))}},pics);
 console.log((await p.evaluate(INJECT)).slice(0,4).join(' '));for(let i=0;i<7;i++){await p.evaluate(LOGIN);await p.waitForTimeout(600);if(await p.evaluate(()=>document.querySelectorAll('.Chat').length>5))break}
 await p.evaluate(WHO=>{const g=getGlobal();const by={...g.users.byId},ch={...g.chats.byId};for(const[id,[n]]of Object.entries(WHO)){by[id]={...by[id],firstName:n,lastName:'',avatarPhotoId:'a'+id};ch[id]={...ch[id],title:n,avatarPhotoId:'a'+id}}setGlobal({...g,users:{...g.users,byId:by},chats:{...g.chats,byId:ch},...(g.sharedState?.settings?{sharedState:{...g.sharedState,settings:{...g.sharedState.settings,timeFormat:'24h',wasTimeFormatSetManually:true}}}:{})})},WHO);
 await p.evaluate(()=>{window.__on=()=>{const g=getGlobal();if(g.connectionState!=='connectionStateReady'||g.isSyncing||g.isFetchingDifference)setGlobal({...g,connectionState:'connectionStateReady',isSyncing:false,isFetchingDifference:false})};__on();setInterval(__on,150);window.upd=u=>getActions().apiUpdate(u)});};
exports.msg=(p,id,out,text)=>p.evaluate(([id,out,text])=>{const d=Math.floor(Date.now()/1000);upd({'@type':'newMessage',id,chatId:'2',message:{id,chatId:'2',date:d,isOutgoing:out,senderId:out?'1':'2',content:{text:{text}}}})},[id,out,text]);
