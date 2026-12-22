// Сцены для тем SladkiyGram. Рисуются в Chromium и сохраняются в WebP: одна и та же картинка в приложении и в вебе.
let c,W,H,U,rnd;
const TAU=Math.PI*2,rad=d=>d*Math.PI/180;
function seed(a){rnd=()=>{a|=0;a=a+0x6D2B79F5|0;let t=Math.imul(a^a>>>15,1|a);t=t+Math.imul(t^t>>>7,61|t)^t;return((t^t>>>14)>>>0)/4294967296}}
const R=(a,b)=>a+(b-a)*rnd(), pick=a=>a[rnd()*a.length|0];
function hex(h,a=1){const n=parseInt(h.slice(1),16);return`rgba(${n>>16},${n>>8&255},${n&255},${a})`}
function mix(a,b,t){const x=parseInt(a.slice(1),16),y=parseInt(b.slice(1),16);const m=s=>Math.round((x>>s&255)*(1-t)+(y>>s&255)*t);return'#'+((1<<24)+(m(16)<<16)+(m(8)<<8)+m(0)).toString(16).slice(1)}
function lin(x0,y0,x1,y1,st){const g=c.createLinearGradient(x0,y0,x1,y1);st.forEach((s,i)=>Array.isArray(s)?g.addColorStop(s[0],s[1]):g.addColorStop(i/(st.length-1),s));return g}
function radg(x,y,r,st,fx=x,fy=y){const g=c.createRadialGradient(fx,fy,0,x,y,r);st.forEach((s,i)=>Array.isArray(s)?g.addColorStop(s[0],s[1]):g.addColorStop(i/(st.length-1),s));return g}
function bg(st,x1=0,y1=1){c.fillStyle=lin(0,0,W*x1,H*y1,st);c.fillRect(0,0,W,H)}
function blur(px,f){c.save();c.filter=`blur(${px*U}px)`;f();c.restore()}
function at(x,y,ang,s,f){c.save();c.translate(x,y);c.rotate(rad(ang));c.scale(s,s);const m=c.getTransform(),q=DEEP;if(!q)SPAN=null;DEEP++;f();DEEP--;if(!q&&c.filter==='none')toy(m,...(SPAN||[0,1]));c.restore()}
function glow(x,y,r,col,a,op='screen'){c.save();c.globalCompositeOperation=op;c.fillStyle=radg(x,y,r,[[0,hex(col,a)],[.45,hex(col,a*.38)],[1,hex(col,0)]]);c.fillRect(x-r,y-r,2*r,2*r);c.restore()}
function shadow(col,b,dx,dy,f){c.save();c.shadowColor=col;c.shadowBlur=b*U;c.shadowOffsetX=dx*U;c.shadowOffsetY=dy*U;f();c.restore()}
const circle=(x,y,r)=>{c.beginPath();c.arc(x,y,r,0,TAU)};
// Точки, которые оживают поверх картинки: место в пикселях холста, размер в 1/1080 короткой стороны. Уходят в live.json
let LIVE={},TIPS=null,CARD=false,DEEP=0,SPAN=null;
// Предметы, которые качнутся от касания: место и размер записывает сама at(), мелочь и огромное не считаются
function toy(m,y,k){const r=Math.hypot(m.a,m.b)/U*k,u=m.e+m.c*y,v=m.f+m.d*y;if(r>=40&&r<=460&&u>0&&u<W&&v>0&&v<H)mark('toys',u,v,Math.min(300,r))}
/** Предмет растёт из нуля: где у него середина и сколько он занимает. */
const span=(y,r)=>{if(DEEP===1)SPAN=[y,r]};
function mark(kind,x,y,...rest){(LIVE[kind]=LIVE[kind]||[]).push([+(x/W).toFixed(4),+(y/H).toFixed(4),...rest.map(v=>typeof v==='number'?Math.round(v*10)/10:v)])}

// ------------------------------------------------------------ предметы
// Конфета в фантике, радиус шарика 1
function wrapped(base,stripe,light){
  for(const d of[-1,1]){c.save();c.scale(d,1);
    c.fillStyle=lin(.8,0,1.95,0,[mix(base,'#000000',.18),base,mix(base,'#ffffff',.25)]);
    c.beginPath();c.moveTo(.8,-.16);c.bezierCurveTo(1.1,-.28,1.4,-.62,1.74,-.7);c.quadraticCurveTo(1.76,-.5,1.9,-.38);c.quadraticCurveTo(1.76,-.2,1.94,0);c.quadraticCurveTo(1.76,.2,1.9,.38);c.quadraticCurveTo(1.76,.5,1.74,.7);c.bezierCurveTo(1.4,.62,1.1,.28,.8,.16);c.closePath();c.fill();
    c.strokeStyle=hex('#ffffff',.35);c.lineWidth=.035;c.lineCap='round';for(const y of[-.4,-.13,.13,.4]){c.beginPath();c.moveTo(1,y*.35);c.quadraticCurveTo(1.35,y*.7,1.68,y*1.25);c.stroke()}c.restore()}
  c.save();circle(0,0,1);c.clip();c.fillStyle=light;c.fillRect(-1,-1,2,2);
  c.strokeStyle=stripe;c.lineWidth=.3;for(let i=-3;i<=3;i++){c.beginPath();c.moveTo(i*.62-.5,-1.1);c.quadraticCurveTo(i*.62+.22,0,i*.62+.3,1.1);c.stroke()}
  c.fillStyle=radg(0,0,1.08,[[0,'rgba(255,255,255,0)'],[.6,'rgba(0,0,0,0)'],[1,'rgba(60,0,40,.34)']],-.3,-.35);c.fillRect(-1,-1,2,2);c.restore();
  c.save();c.filter='blur('+.05*c.getTransform().a+'px)';c.fillStyle='rgba(255,255,255,.75)';c.beginPath();c.ellipse(-.36,-.5,.3,.15,rad(-35),0,TAU);c.fill();c.restore()}
// Леденец на палочке, радиус 1
function lollipop(a,b,stick='#fff7f2'){
  c.strokeStyle=lin(-.08,0,.08,0,[mix(stick,'#a06080',.25),stick,mix(stick,'#a06080',.3)]);c.lineWidth=.15;c.lineCap='round';c.beginPath();c.moveTo(0,.9);c.lineTo(0,3.3);c.stroke();
  c.save();circle(0,0,1);c.clip();c.fillStyle=a;c.fillRect(-1,-1,2,2);c.fillStyle=b;
  for(let i=0;i<6;i++){c.save();c.rotate(i*TAU/6);c.beginPath();c.moveTo(0,0);for(let t=0;t<=1;t+=.04){const an=t*2.1;c.lineTo(Math.cos(an)*t*1.05,Math.sin(an)*t*1.05)}for(let t=1;t>=0;t-=.04){const an=t*2.1+TAU/12;c.lineTo(Math.cos(an)*t*1.05,Math.sin(an)*t*1.05)}c.fill();c.restore()}
  c.fillStyle=radg(0,0,1.05,[[0,'rgba(255,255,255,.12)'],[.65,'rgba(0,0,0,0)'],[1,'rgba(90,0,50,.32)']],-.3,-.35);c.fillRect(-1,-1,2,2);c.restore();
  c.strokeStyle='rgba(255,255,255,.7)';c.lineWidth=.09;c.lineCap='round';c.beginPath();c.arc(0,0,.8,rad(195),rad(250));c.stroke()}
function leafPath(w,serr=0){c.beginPath();c.moveTo(0,0);const N=serr||1;const pt=(t,d)=>[d*w*Math.sin(Math.PI*Math.pow(t,.78))*(1-.18*t),-t];
  for(const d of[1,-1]){const arr=[];for(let i=0;i<=60;i++){let t=i/60;if(d<0)t=1-t;let[x,y]=pt(t,d);if(serr){const s=(t*serr)%1;const k=.042*w/.42*(1-s)*Math.sin(Math.PI*t);x+=d*k;y+=-.01}arr.push([x,y])}arr.forEach(p=>c.lineTo(...p))}c.closePath()}
// Лист длиной 1 вверх от нуля
function leaf(col1,col2,vein,w=.36,serr=0,crinkle=false){span(-.5,.55);
  leafPath(w,serr);c.fillStyle=lin(-w,0,w,-.4,[col1,col2]);c.fill();c.save();leafPath(w,serr);c.clip();
  c.fillStyle=lin(0,0,w,0,[hex('#000000',.13),hex('#000000',0)]);c.fillRect(0,-1.1,w*1.4,1.2);
  if(crinkle)for(let i=1;i<9;i++)for(const d of[-1,1]){const y=-i/9;c.fillStyle=radg(d*w*.42,y-.03,.13,[hex('#ffffff',.2),hex('#ffffff',0)]);c.fillRect(d*w*.42-.15,y-.18,.3,.3)}
  c.strokeStyle=vein;c.lineCap='round';c.lineWidth=.016;c.beginPath();c.moveTo(0,0);c.lineTo(0,-.97);c.stroke();c.lineWidth=.009;
  for(let i=1;i<9;i++)for(const d of[-1,1]){const y=-i/9.3;c.beginPath();c.moveTo(0,y+.04);c.quadraticCurveTo(d*w*.5,y+.01,d*w*1.05,y-.12);c.stroke()}
  c.restore()}
function berry(dark=0){
  const m=x=>mix(x,'#0b1030',dark);
  c.fillStyle=radg(0,0,1,[[0,m('#8ea2ec')],[.35,m('#5a6fc4')],[.75,m('#33429a')],[1,m('#1a2360')]],-.35,-.42);circle(0,0,1);c.fill();
  c.save();circle(0,0,1);c.clip();
  // восковой налёт
  c.filter='blur('+.12*c.getTransform().a+'px)';c.fillStyle=hex('#c9d4ff',.34*(1-dark));c.beginPath();c.ellipse(-.38,-.42,.48,.3,rad(-40),0,TAU);c.fill();c.strokeStyle=hex('#93a6ff',.35*(1-dark));c.lineWidth=.12;c.beginPath();c.arc(0,0,.93,rad(20),rad(110));c.stroke();c.restore();
  // венчик
  c.save();c.translate(.22,.16);c.scale(1,.86);c.fillStyle=m('#141a48');circle(0,0,.34);c.fill();
  c.fillStyle=m('#4d61b4');for(let i=0;i<5;i++){c.save();c.rotate(i*TAU/5+.3);c.beginPath();c.moveTo(-.2,-.24);c.quadraticCurveTo(-.08,-.38,0,-.52);c.quadraticCurveTo(.08,-.38,.2,-.24);c.quadraticCurveTo(0,-.33,-.2,-.24);c.fill();c.restore()}
  c.strokeStyle=m('#5d72c8');c.lineWidth=.035;circle(0,0,.3);c.stroke();c.fillStyle=radg(0,.05,.26,[m('#0d1238'),m('#1b2358')]);circle(0,0,.26);c.fill();c.restore()}
function peach(){
  const body=()=>{c.beginPath();c.moveTo(0,-.86);c.bezierCurveTo(.5,-1.12,1.08,-.62,1.02,.06);c.bezierCurveTo(.98,.62,.42,.98,.04,1.04);c.bezierCurveTo(-.4,1.0,-1.0,.64,-1.02,.04);c.bezierCurveTo(-1.06,-.62,-.5,-1.12,0,-.86);c.closePath()};
  body();c.fillStyle=radg(0,0,1.25,[[0,'#ffd79a'],[.42,'#ffb47c'],[.78,'#f98a62'],[1,'#e2654f']],-.38,-.4);c.fill();
  c.save();body();c.clip();c.filter='blur('+.16*c.getTransform().a+'px)';c.fillStyle=hex('#ee5a55',.5);c.beginPath();c.ellipse(.62,.12,.5,.72,rad(18),0,TAU);c.fill();c.fillStyle=hex('#fff0cf',.6);c.beginPath();c.ellipse(-.5,-.42,.3,.2,rad(-35),0,TAU);c.fill();c.restore();
  c.save();body();c.clip();c.strokeStyle=hex('#c94b41',.5);c.lineWidth=.045;c.lineCap='round';c.beginPath();c.moveTo(0,-.86);c.bezierCurveTo(.36,-.5,.34,.3,.1,.8);c.stroke();c.strokeStyle=hex('#ffe3bd',.35);c.beginPath();c.moveTo(-.05,-.84);c.bezierCurveTo(.3,-.5,.27,.3,.04,.78);c.stroke();c.restore();
  c.strokeStyle='#7d4b32';c.lineWidth=.08;c.lineCap='round';c.beginPath();c.moveTo(0,-.84);c.quadraticCurveTo(.02,-1,.1,-1.1);c.stroke()}
function peachHalf(){
  c.fillStyle='#ee7a58';circle(0,0,1);c.fill();c.fillStyle=radg(0,0,.94,[[0,'#f47a55'],[.36,'#ffb06a'],[.7,'#ffcf87'],[1,'#ffd99a']]);circle(0,0,.93);c.fill();
  c.strokeStyle=hex('#f0623f',.35);c.lineWidth=.022;c.lineCap='round';for(let i=0;i<34;i++){const a=i*TAU/34+R(-.05,.05),r=R(.55,.72);c.beginPath();c.moveTo(Math.cos(a)*.4,Math.sin(a)*.4);c.lineTo(Math.cos(a)*r,Math.sin(a)*r);c.stroke()}
  c.fillStyle='#c4482f';c.beginPath();c.ellipse(0,0,.36,.42,.2,0,TAU);c.fill();c.fillStyle=radg(0,0,.4,['#b5673d','#7b3b22'],-.1,-.14);c.beginPath();c.ellipse(0,0,.3,.37,.2,0,TAU);c.fill();
  c.strokeStyle=hex('#4d2010',.5);c.lineWidth=.03;for(const[x,y,a]of[[-.1,-.1,.3],[.08,.05,-.4],[-.05,.18,.6],[.1,-.2,.2]]){c.beginPath();c.arc(x,y,.08,a,a+2);c.stroke()}}
function blossom(col='#ffd3d8'){for(let i=0;i<5;i++){c.save();c.rotate(i*TAU/5);c.fillStyle=lin(0,0,0,-1,['#f79aa8',col,'#fff4f2']);c.beginPath();c.moveTo(0,0);c.bezierCurveTo(-.55,-.35,-.42,-.95,-.1,-.96);c.quadraticCurveTo(0,-.86,.1,-.96);c.bezierCurveTo(.42,-.95,.55,-.35,0,0);c.fill();c.restore()}
  c.strokeStyle='#e8657c';c.lineWidth=.03;for(let i=0;i<9;i++){const a=i*TAU/9;c.beginPath();c.moveTo(0,0);c.lineTo(Math.cos(a)*.3,Math.sin(a)*.3);c.stroke();c.fillStyle='#ffc65c';circle(Math.cos(a)*.33,Math.sin(a)*.33,.045);c.fill()}}
// Натёки сверху: волнистый край с каплями
function dripPath(base,list){c.beginPath();c.moveTo(-50,-50);c.lineTo(W+50,-50);c.lineTo(W+50,base);
  let x=W+50;for(const[dx,w,len]of list){const cx=dx*W,h=w/2;c.lineTo(cx+h*1.9,base);c.bezierCurveTo(cx+h*1.15,base,cx+h,base+h*.7,cx+h,base+h*1.6);c.lineTo(cx+h*.96,base+len);c.bezierCurveTo(cx+h*.96,base+len+h*1.35,cx-h*.96,base+len+h*1.35,cx-h*.96,base+len);c.lineTo(cx-h,base+h*1.6);c.bezierCurveTo(cx-h,base+h*.7,cx-h*1.15,base,cx-h*1.9,base)}
  c.lineTo(-50,base);c.closePath()}
const tipTop=w=>w*.36, tipBox=w=>[w*1.24,w*1.24];   // подвижный кончик: от «начало капли − tipTop» вниз
function drips(base,list,top,mid,edge,shine,sh,skin){
  if(skin)list.forEach(([dx,w,len],i)=>mark('drips',dx*W,base+len-tipTop(w),tipBox(w)[0]/U,tipBox(w)[1]/U,w/U,i+(wide()?6:0)));
  if(TIPS){TIPS.push(...list.map(([dx,w,len])=>[dx*W-tipBox(w)[0]/2,base+len-tipTop(w),...tipBox(w)]));c.clearRect(0,0,W,H);sh='rgba(0,0,0,0)'}
  shadow(sh,40,0,18,()=>{dripPath(base,list);c.fillStyle=mid;c.fill()});
  dripPath(base,list);c.fillStyle=lin(0,0,0,base+220*U,[top,mid]);c.fill();
  c.save();dripPath(base,list);c.clip();c.filter=`blur(${7*U}px)`;c.strokeStyle=edge;c.lineWidth=20*U;dripPath(base,list);c.stroke();c.restore();
  c.save();c.filter=`blur(${1.6*U}px)`;c.strokeStyle=shine;c.lineCap='round';for(const[dx,w,len]of list){const x=dx*W-w*.26;c.lineWidth=w*.13;c.beginPath();c.moveTo(x,base+w*.6);c.lineTo(x,base+len-w*.1);c.stroke();c.beginPath();c.moveTo(x,base+len+w*.14);c.lineTo(x,base+len+w*.15);c.stroke()}c.restore()}
// Облако из кругов
function cloud(x,y,w,shade,a=1,sd=1){seed(sd);const p=[];
  // силуэт: несколько крупных клубов, по краю мелкие
  const big=[];const n=5+(rnd()*2|0);for(let i=0;i<n;i++){const t=i/(n-1)*2-1,peak=Math.exp(-((t-R(-.25,.25))**2)*2.2);big.push([t*w*.36,-w*(.035+.12*peak*R(.75,1.2)),w*(.075+.085*peak*R(.85,1.15))])}
  for(const[bx,by,br]of big){for(let i=0;i<9;i++){const an=-Math.PI*(i+R(.1,.9))/9,q=br*R(.26,.46);p.push([bx+Math.cos(an)*br*.86,by+Math.sin(an)*br*.86,q,0])}}
  for(let i=0;i<16;i++){const t=i/15*2-1;p.push([t*w*.47,-w*.02*R(0,1),w*R(.035,.06)*(1.15-.5*Math.abs(t)),2])}
  const o=document.createElement('canvas');o.width=w*1.5;o.height=w*.9;const k=c;c=o.getContext('2d');c.translate(w*.75,w*.62);
  const puff=(px,py,r,d)=>{c.fillStyle=radg(px,py,r*1.05,[[0,'#ffffff'],[.6,'#ffffff'],[1,mix('#ffffff',shade,d)]],px+r*.3,py-r*.4);circle(px,py,r);c.fill()};
  p.filter(q=>q[3]===0).sort((u,v)=>u[1]-v[1]).forEach(([px,py,r])=>puff(px,py,r,.2));big.slice().sort((u,v)=>u[1]-v[1]).forEach(([px,py,r])=>puff(px,py,r,.3));p.filter(q=>q[3]===2).forEach(([px,py,r])=>puff(px,py,r,.12));
  c.globalCompositeOperation='source-atop';
  // мягкие тени внутри и общее затенение снизу
  c.save();c.filter=`blur(${w*.022}px)`;for(const[bx,by,br]of big){c.fillStyle=hex(shade,.3);c.beginPath();c.ellipse(bx-br*.25,by+br*.62,br*.8,br*.34,-.12,0,TAU);c.fill()}c.restore();
  c.fillStyle=lin(0,-w*.13,0,w*.07,[hex(shade,0),hex(shade,.62)]);c.fillRect(-w,-w,2*w,2*w);
  c.globalCompositeOperation='destination-out';c.fillStyle=lin(0,-w*.005,0,w*.06,['rgba(0,0,0,0)','rgba(0,0,0,1)']);c.fillRect(-w,-w*.005,2*w,w);c=k;
  c.save();c.globalAlpha=a;c.filter=`blur(${Math.max(1.2,w*.0045)}px)`;c.drawImage(o,x-w*.75,y-w*.62);c.restore()}

// Лампочка гирлянды, радиус 1, висит вниз от нуля
function bulb(col){
  c.fillStyle='#24433c';c.beginPath();c.roundRect(-.34,-.1,.68,.62,.12);c.fill();c.fillStyle='rgba(255,255,255,.22)';c.fillRect(-.34,.08,.68,.1);
  const body=()=>{c.beginPath();c.moveTo(-.36,.46);c.bezierCurveTo(-1.15,1,-.95,2.3,0,2.75);c.bezierCurveTo(.95,2.3,1.15,1,.36,.46);c.closePath()};
  body();c.fillStyle=radg(0,1.45,1.35,[[0,mix(col,'#ffffff',.78)],[.4,mix(col,'#ffffff',.28)],[1,mix(col,'#000000',.12)]]);c.fill();
  c.strokeStyle='rgba(255,255,255,.75)';c.lineWidth=.13;c.lineCap='round';c.beginPath();c.moveTo(-.48,1.1);c.quadraticCurveTo(-.62,1.5,-.46,1.9);c.stroke()}
const LAMPS=['#ff4d4d','#ffc93d','#3ddc84','#4aa8ff','#ff7ad1'];
// Мандарин, радиус 1
function mandarin(withLeaf=true){
  const body=()=>{c.beginPath();c.moveTo(0,-.84);c.bezierCurveTo(.62,-.98,1.12,-.5,1.06,.1);c.bezierCurveTo(1,.7,.5,.92,0,.9);c.bezierCurveTo(-.5,.92,-1,.7,-1.06,.1);c.bezierCurveTo(-1.12,-.5,-.62,-.98,0,-.84);c.closePath()};
  body();c.fillStyle=radg(0,0,1.25,[[0,'#ffc45e'],[.4,'#ff9a26'],[.78,'#f4720c'],[1,'#c94a05']],-.38,-.42);c.fill();
  c.save();body();c.clip();const k=rnd;for(let i=0;i<90;i++){const a=k()*TAU,r=Math.sqrt(k());c.fillStyle=i%2?'rgba(150,50,0,.2)':'rgba(255,225,150,.2)';circle(Math.cos(a)*r,Math.sin(a)*r,.028);c.fill()}
  c.filter='blur('+.09*c.getTransform().a+'px)';c.fillStyle='rgba(255,245,215,.6)';c.beginPath();c.ellipse(-.42,-.42,.27,.15,rad(-38),0,TAU);c.fill();c.restore();
  c.strokeStyle='#9d4408';c.lineWidth=.035;c.lineCap='round';for(let i=0;i<7;i++){const a=i*TAU/7;c.beginPath();c.moveTo(0,-.78);c.lineTo(Math.cos(a)*.2,-.76+Math.sin(a)*.08);c.stroke()}
  c.strokeStyle='#5a7a35';c.lineWidth=.11;c.beginPath();c.moveTo(0,-.78);c.quadraticCurveTo(.02,-.95,.08,-1.06);c.stroke();
  if(withLeaf)at(.06,-1,64,1.15,()=>leaf('#7fc15a','#2f7d3d',hex('#eaffd0',.5),.27))}
function gift(w,h,base,ribbon){
  c.fillStyle=lin(0,0,w,h,[mix(base,'#ffffff',.14),base,mix(base,'#000000',.32)]);c.beginPath();c.roundRect(0,0,w,h,.05);c.fill();
  const lid=h*.24;c.fillStyle=lin(0,-.06,0,lid,[mix(base,'#ffffff',.26),mix(base,'#000000',.05)]);c.beginPath();c.roundRect(-.05,-.05,w+.1,lid,.05);c.fill();c.fillStyle='rgba(0,0,0,.22)';c.fillRect(0,lid-.05,w,.045);
  c.fillStyle=lin(w*.42,0,w*.58,0,[mix(ribbon,'#000000',.18),ribbon,mix(ribbon,'#ffffff',.3),mix(ribbon,'#000000',.12)]);c.fillRect(w*.42,-.05,w*.16,h+.05);
  for(const d of[-1,1]){c.save();c.translate(w/2,-.05);c.scale(d,1);c.fillStyle=lin(0,-.3,.4,0,[mix(ribbon,'#ffffff',.35),ribbon,mix(ribbon,'#000000',.3)]);c.beginPath();c.moveTo(0,0);c.bezierCurveTo(.1,-.42,.52,-.42,.46,-.14);c.bezierCurveTo(.42,0,.16,.02,0,0);c.fill();c.fillStyle=hex(mix(ribbon,'#000000',.45),.7);c.beginPath();c.ellipse(.29,-.17,.11,.05,-.5,0,TAU);c.fill();c.restore()}
  c.fillStyle=mix(ribbon,'#ffffff',.2);circle(w/2,-.07,.075);c.fill()}
// Ёлка: лапы из иголок снизу вверх, ствол в нуле, высота 1
function fir(sd,{snow=.6,dark=0}={}){seed(sd);const m=x=>mix(x,'#04161c',dark);
  c.fillStyle=lin(-.03,0,.03,0,[m('#5b3a26'),m('#2c1a12')]);c.fillRect(-.022,-.12,.044,.14);
  const half=y=>.31*Math.pow(1-y,.86)+.012;                          // полуширина на высоте y
  const bough=(x0,y0,dx,dy,len,shade)=>{const n=Math.max(7,len*150|0),nx=-dy,ny=dx;c.lineCap='round';
    for(let pass=0;pass<2;pass++)for(let i=0;i<=n;i++){const t=i/n,sag=len*.2*t*t,x=x0+dx*len*t,y=y0+dy*len*t+sag,l=(.03+.016*rnd())*(1-t*.55)*(pass?.82:1.1);
      const col=pass?mix(shade,'#a9dba0',.12+.3*t*rnd()):mix(shade,'#02100f',.42);c.strokeStyle=m(col);c.lineWidth=pass?.0032:.0052;
      for(const d of[-1,1]){const a=.75+rnd()*.35;c.beginPath();c.moveTo(x,y);c.lineTo(x+(dx*Math.cos(a)+nx*d*Math.sin(a))*l,y+(dy*Math.cos(a)+ny*d*Math.sin(a))*l+l*.3);c.stroke()}}};
  const tiers=17;for(let k=0;k<tiers;k++){const y=.07+.86*k/(tiers-1),w=half(y),cnt=Math.max(3,Math.round(13*(1-y)+3));const row=[];
    for(let i=0;i<cnt;i++)row.push((i+.5)/cnt*2-1);row.sort((a,b)=>Math.abs(b)-Math.abs(a));
    for(const t of row){const tt=t+R(-.06,.06),x1=tt*w*R(.93,1.07),y1=-(y-.055*(1.25-Math.abs(tt)*.75)*(1.25-y)),x0=tt*w*.16,y0=-(y+.05*(1.1-y));const q=Math.hypot(x1-x0,y1-y0);
      const sh=mix(pick(['#1f6b4a','#23784f','#1a5f47','#2b8055']),'#062420',.42*Math.max(0,tt)+R(0,.14));bough(x0,y0,(x1-x0)/q,(y1-y0)/q,q,sh);
      if(snow&&Math.abs(tt)>.12&&rnd()<snow){c.save();c.filter=`blur(${.0016*c.getTransform().a}px)`;c.strokeStyle=hex(m('#e9f5ff'),R(.6,.92));c.lineWidth=R(.006,.0125);c.beginPath();const a=R(.45,.62),b=R(.86,.98);c.moveTo(x0+(x1-x0)*a,y0+(y1-y0)*a-.004+q*.2*a*a);c.quadraticCurveTo(x0+(x1-x0)*(a+b)/2,y0+(y1-y0)*(a+b)/2-.009+q*.2*((a+b)/2)**2,x0+(x1-x0)*b,y0+(y1-y0)*b-.002+q*.2*b*b);c.stroke();c.restore()}}}
  // макушка
  for(const[a,l,y]of[[-34,.075,.9],[34,.075,.9],[-20,.085,.915],[20,.085,.915],[0,.1,.915]]){const q=rad(a);bough(0,-y,Math.sin(q),-Math.cos(q),l,a?'#1f6b4a':'#2b8055')}
}

// ------------------------------------------------------------ сцены
const wide=()=>W>H;
const SCENES={
// Открытка «Итоги года»: та же сцена, но ёлка маленькая, а небо свободно под цифры
year(){CARD=true;SCENES.newyear();CARD=false},
newyear(){const hz=H*(wide()?.8:.83);c.fillStyle=lin(0,0,0,hz,['#041318','#07252b','#0e3f42','#22655c']);c.fillRect(0,0,W,H);
  // северное сияние, очень тихое
  blur(70,()=>{c.globalCompositeOperation='screen';for(const[x,y,rx,ry,a,col,al]of[[.3,.36,560,90,-16,'#2fae86',.2],[.75,.28,480,80,12,'#2a8f9a',.2],[.5,.5,640,90,-8,'#4fbf7c',.13]]){c.fillStyle=hex(col,al);c.beginPath();c.ellipse(x*W,y*H,rx*U*(wide()?1.5:1),ry*U,rad(a),0,TAU);c.fill()}});
  seed(31);for(let i=0;i<W*H/9500/U/U;i++){const y=Math.pow(rnd(),1.3)*hz*.9;c.fillStyle=hex(pick(['#ffffff','#fff1cf','#d6f5ff']),R(.2,.85));circle(rnd()*W,y,(Math.pow(rnd(),5)*2+.6)*U);c.fill()}
  for(let i=0;i<8;i++)mark('stars',R(.04,.96)*W,R(.13,.5)*H,R(1.6,2.4),'#ffffff');
  // дальний лес
  seed(8);const wood=(y,n,s0,s1,col)=>{c.fillStyle=col;for(let i=0;i<n;i++){const x=(i+R(.1,.9))/n*W*1.06-W*.03,h=R(s0,s1)*U,w=h*.36;c.beginPath();c.moveTo(x,y-h);for(let k=1;k<=6;k++){const t=k/6;c.lineTo(x+w*.5*t,y-h+h*t);c.lineTo(x+w*.5*t*.62,y-h+h*t-h*.025)}c.lineTo(x-w*.31,y);for(let k=6;k>=1;k--){const t=k/6;c.lineTo(x-w*.5*t*.62,y-h+h*t-h*.025);c.lineTo(x-w*.5*t,y-h+h*t)}c.closePath();c.fill()}};
  wood(hz+30*U,wide()?46:26,90,190,'#1d5550');wood(hz+44*U,wide()?30:17,130,260,'#123f3f');
  const drift=(pts,a,b)=>{c.fillStyle=lin(0,Math.min(...pts.map(p=>p[1]))*H,0,H,[a,b]);c.beginPath();c.moveTo(-9,H+9);c.lineTo(-9,pts[0][1]*H);for(let i=1;i<pts.length;i++){const[p,q]=pts[i-1],[x,y]=pts[i],mx=(p+x)/2*W;c.bezierCurveTo(mx,q*H,mx,y*H,x*W,y*H)}c.lineTo(W+9,H+9);c.closePath();c.fill()};
  const Y=y=>hz/H+y*(wide()?1.15:1);
  drift([[0,Y(.012)],[.3,Y(-.004)],[.62,Y(.022)],[1,Y(.002)]],'#8fc3c4','#3c7f86');
  // домик со светом в окне
  {const x=W*(wide()?.24:.17),y=hz+20*U,s=(wide()?120:132)*U;c.save();c.translate(x,y);c.scale(s,s);
    c.fillStyle=lin(-.6,0,.6,0,['#5a3727','#3a2119']);c.fillRect(-.6,-.72,1.2,.76);c.strokeStyle='rgba(0,0,0,.25)';c.lineWidth=.018;for(let i=1;i<6;i++){c.beginPath();c.moveTo(-.6,-.72+i*.13);c.lineTo(.6,-.72+i*.13);c.stroke()}
    c.fillStyle='#6b4331';c.fillRect(.24,-1.42,.2,.5);c.fillStyle='#eef8fb';c.beginPath();c.roundRect(.2,-1.48,.28,.1,.05);c.fill();
    c.fillStyle='#ffd374';c.fillRect(-.38,-.5,.32,.32);c.fillRect(.08,-.5,.32,.32);c.strokeStyle='#3a2119';c.lineWidth=.035;for(const q of[-.38,.08]){c.strokeRect(q,-.5,.32,.32);c.beginPath();c.moveTo(q+.16,-.5);c.lineTo(q+.16,-.18);c.moveTo(q,-.34);c.lineTo(q+.32,-.34);c.stroke()}
    c.fillStyle=lin(0,-1.3,0,-.6,['#ffffff','#cfe9ee']);c.beginPath();c.moveTo(-.86,-.62);c.quadraticCurveTo(-.4,-.98,0,-1.34);c.quadraticCurveTo(.4,-.98,.86,-.62);c.quadraticCurveTo(.84,-.5,.7,-.55);c.quadraticCurveTo(.56,-.46,.4,-.56);c.quadraticCurveTo(.2,-.46,0,-.56);c.quadraticCurveTo(-.2,-.46,-.4,-.56);c.quadraticCurveTo(-.56,-.46,-.7,-.55);c.quadraticCurveTo(-.84,-.5,-.86,-.62);c.fill();c.restore();
    glow(x,y-.34*s,s*1.9,'#ffb84a',.5);mark('smoke',x+.34*s,y-1.5*s,20)}
  drift([[0,Y(.05)],[.26,Y(.03)],[.55,Y(.062)],[.8,Y(.034)],[1,Y(.05)]],'#c6e6e6','#5fa3a8');
  // ёлка
  const tx=W*(CARD?.8:wide()?.845:.7),ty=H*(wide()?.965:.955),th=(CARD?500:wide()?850:1060)*U;
  glow(tx,ty-th*.5,th*.62,'#ffc65a',.2);
  shadow('rgba(4,30,34,.5)',50,0,20,()=>{c.fillStyle='rgba(18,70,78,.75)';c.beginPath();c.ellipse(tx,ty+6*U,th*.3,th*.035,0,0,TAU);c.fill()});
  {const o=document.createElement('canvas');o.width=W;o.height=H;const k=c;c=o.getContext('2d');at(tx,ty,0,th,()=>fir(77));c=k;c.drawImage(o,0,0)}
  // гирлянды по ёлке, лампочки и шары
  seed(19);const hw=y=>(.31*Math.pow(1-y,.86)+.012)*.93;let li=0;
  for(let k=0;k<6;k++){const y=.14+k*.135,w0=hw(y),d=k%2?1:-1,n=Math.max(3,Math.round(9*(1-y)));const pt=t=>[tx+d*(t*2-1)*w0*th*.9,ty-(y+(t-.5)*.07-Math.sin(Math.PI*t)*.032)*th];
    c.strokeStyle='rgba(8,40,34,.85)';c.lineWidth=3*U;c.beginPath();for(let i=0;i<=24;i++){const[x,z]=pt(i/24);i?c.lineTo(x,z):c.moveTo(x,z)}c.stroke();
    for(let i=0;i<n;i++){const[x,z]=pt((i+.5)/n),col=li%5;glow(x,z,(CARD?26:46)*U,LAMPS[col],.6);c.fillStyle=radg(x,z,(CARD?5.5:8.5)*U,['#ffffff',mix(LAMPS[col],'#ffffff',.35),LAMPS[col]]);circle(x,z,(CARD?5:8)*U);c.fill();mark('lamps',x,z,8,LAMPS[col],li%4);li++}}
  const ball=(x,y,r,col)=>{c.fillStyle='#e9c46a';c.fillRect(x-r*.16,y-r*1.22,r*.32,r*.3);c.fillStyle=radg(x,y,r*1.06,[[0,mix(col,'#ffffff',.75)],[.28,mix(col,'#ffffff',.12)],[.75,mix(col,'#000000',.18)],[1,mix(col,'#000000',.5)]],x-r*.36,y-r*.4);circle(x,y,r);c.fill();c.strokeStyle=hex(mix(col,'#ffffff',.5),.35);c.lineWidth=r*.07;c.beginPath();c.arc(x,y,r*.86,rad(25),rad(95));c.stroke()};
  for(const[t,y,r,q]of[[-.62,.1,21,0],[.34,.115,23,1],[.8,.13,17,2],[-.18,.2,20,1],[-.74,.235,18,2],[.56,.255,20,0],[.08,.32,20,2],[-.5,.37,18,1],[.6,.4,17,1],[.1,.455,18,0],[-.42,.52,16,2],[.36,.56,15,1],[-.06,.62,14,1],[.22,.71,12,0],[-.2,.75,11,2]])shadow('rgba(2,20,20,.55)',12,0,6,()=>ball(tx+t*hw(y)*th,ty-y*th,r*U*(CARD?.62:1),['#d3203c','#f0b32c','#dfe9f2'][q]));
  // звезда
  {const x=tx,y=ty-th*.985,r=(CARD?30:50)*U;glow(x,y,r*3,'#ffcf55',.34);glow(x,y,r*1.5,'#ffe08a',.55);c.save();c.translate(x,y);for(let i=0;i<10;i++){const a=-Math.PI/2+i*TAU/10,b=a+TAU/10,ra=i%2?r*.42:r,rb=i%2?r:r*.42;c.fillStyle=i%2?'#f2a81d':'#ffe48a';c.beginPath();c.moveTo(0,0);c.lineTo(Math.cos(a)*ra,Math.sin(a)*ra);c.lineTo(Math.cos(b)*rb,Math.sin(b)*rb);c.closePath();c.fill()}c.restore();mark('pulse',x,y,190,'#ffcf55')}
  // сугроб перед ёлкой, подарки и мандарины
  drift([[0,Y(.105)],[.3,Y(.09)],[.62,Y(wide()?.142:.128)],[1,Y(wide()?.132:.118)]],'#f3fbfb','#9fcfd2');
  const G=(x,y,s,f)=>shadow('rgba(8,60,66,.42)',26,0,12,()=>{const o=document.createElement('canvas');o.width=W;o.height=H;const k=c;c=o.getContext('2d');at(x*W,y*H,0,s*U,f);c=k;c.drawImage(o,0,0)});
  if(wide()){G(.7,.865,118,()=>gift(1.15,.9,'#b3213c','#f3c04a'));G(.765,.9,92,()=>gift(1,.86,'#1f7a5a','#f7ede0'));G(.925,.885,112,()=>gift(1.05,1,'#e0a52e','#b3213c'));G(.12,.945,56,mandarin);G(.175,.965,50,()=>mandarin(false));G(.07,.97,48,()=>mandarin(false))}
  else if(CARD){G(.6,.93,92,()=>gift(1.1,.92,'#b3213c','#f3c04a'));G(.9,.935,78,()=>gift(1.1,1,'#1f7a5a','#f7ede0'));G(.12,.945,58,mandarin);G(.225,.957,50,()=>mandarin(false));G(.03,.962,46,()=>mandarin(false))}
  else{G(.4,.925,150,()=>gift(1.1,.92,'#b3213c','#f3c04a'));G(.86,.93,132,()=>gift(1.1,1,'#1f7a5a','#f7ede0'));G(.12,.955,72,mandarin);G(.255,.968,62,()=>mandarin(false));G(.02,.972,58,()=>mandarin(false))}
  // гирлянда сверху
  const top=(wide()?26:150)*U,span=wide()?4:2;li=0;
  for(let k=0;k<span;k++){const x0=W*k/span,x1=W*(k+1)/span,sag=(wide()?84:120)*U,n=wide()?7:6,pt=t=>[x0+(x1-x0)*t,top+4*t*(1-t)*sag];
    c.strokeStyle='#17473f';c.lineWidth=5*U;c.beginPath();for(let i=0;i<=30;i++){const[x,y]=pt(i/30);i?c.lineTo(x,y):c.moveTo(x,y)}c.stroke();c.strokeStyle='rgba(160,230,205,.25)';c.lineWidth=1.4*U;c.stroke();
    for(let i=0;i<n;i++){const t=(i+.5)/n,[x,y]=pt(t),col=li%5,s=17*U;glow(x,y+s*1.5,s*6.5,LAMPS[col],.5);c.save();c.translate(x,y);c.rotate((t-.5)*.5);c.scale(s,s);bulb(LAMPS[col]);c.restore();mark('lamps',x-Math.sin((t-.5)*.5)*s*1.5,y+s*1.5,17,LAMPS[col],li%4);li++}}
  // снег, застывший в воздухе
  seed(44);for(let i=0;i<(wide()?120:130);i++){const r=(Math.pow(rnd(),3)*7+1.6)*U,x=rnd()*W,y=rnd()*H;c.fillStyle=radg(x,y,r,[[0,'rgba(255,255,255,.9)'],[.5,'rgba(255,255,255,.5)'],[1,'rgba(255,255,255,0)']]);c.globalAlpha=R(.25,.8);circle(x,y,r);c.fill()}c.globalAlpha=1;
},
space(){bg(['#05071a','#0d0b2c','#1d1145','#2b1650']);
  blur(90,()=>{c.globalCompositeOperation='screen';for(const[x,y,rx,ry,a,col,al]of[[.2,.3,520,150,-32,'#5b3bd0',.42],[.62,.16,460,110,-30,'#20629c',.34],[.55,.5,640,130,-33,'#a43aa8',.26],[.95,.38,420,120,-28,'#c2508c',.24],[.1,.72,420,140,-30,'#2a4fa8',.3]]){c.fillStyle=hex(col,al);c.beginPath();c.ellipse(x*W,y*H,rx*U*(wide()?1.4:1),ry*U,rad(a),0,TAU);c.fill()}});
  seed(5);const n=W*H/4200/U/U;for(let i=0;i<n;i++){const s=Math.pow(rnd(),6)*2.6+.55;c.fillStyle=hex(pick(['#ffffff','#ffffff','#cfd8ff','#ffe2c4','#f3c9ff']),R(.25,.95));circle(rnd()*W,rnd()*H,s*U);c.fill()}
  for(let i=0;i<9;i++){const x=rnd()*W,y=rnd()*H*.8;glow(x,y,26*U,'#cdd6ff',.7);c.fillStyle='#fff';circle(x,y,2.6*U);c.fill();mark('stars',x,y,2.8,'#ffffff')}
  for(let i=0;i<16;i++)mark('stars',rnd()*W,rnd()*H*.95,R(1.4,2.3),pick(['#ffffff','#cfd8ff','#ffe2c4','#f3c9ff']));
  // луна
  {const x=W*(wide()?.13:.2),y=H*.17,r=78*U;mark('toys',x,y,r/U);glow(x,y,r*2.6,'#8f8cff',.28);c.fillStyle=radg(x,y,r,[[0,'#f6ead9'],[.55,'#cdb9c9'],[1,'#6d5a92']],x-r*.4,y-r*.4);circle(x,y,r);c.fill();c.save();circle(x,y,r);c.clip();for(const[dx,dy,q]of[[-.2,-.1,.2],[.3,.25,.26],[.1,-.5,.13],[-.45,.4,.16],[.45,-.25,.1]]){c.fillStyle=hex('#7d6a96',.4);circle(x+dx*r,y+dy*r,q*r);c.fill();c.fillStyle=hex('#fff3e2',.22);circle(x+dx*r+q*r*.12,y+dy*r+q*r*.14,q*r*.86);c.fill()}c.restore()}
  // карамельная планета с кольцом
  {const x=W*(wide()?.83:.76),y=H*(wide()?.7:.73),r=(wide()?270:285)*U,tilt=-20;mark('toys',x,y,r/U);glow(x,y,r*2,'#c56bff',.34);
    const ring=(a0,a1)=>{for(const[q,w,col,al]of[[1.42,.05,'#ffd9b0',.55],[1.55,.13,'#f7a7c4',.72],[1.72,.09,'#c99bff',.6],[1.86,.035,'#8fa4ff',.5]]){c.strokeStyle=hex(col,al);c.lineWidth=r*w*.55;c.beginPath();c.ellipse(0,0,r*q,r*q*.27,0,a0,a1);c.stroke()}};
    c.save();c.translate(x,y);c.rotate(rad(tilt));ring(Math.PI,TAU);
    c.save();circle(0,0,r);c.clip();c.fillStyle='#f3a6bd';c.fillRect(-r,-r,2*r,2*r);let yy=-r*1.15;for(const[h,col]of[[.3,'#8f5bd6'],[.16,'#c983e2'],[.2,'#f3a6bd'],[.12,'#ffd6b8'],[.26,'#ef7fa8'],[.13,'#ffd6b8'],[.22,'#c86fcf'],[.16,'#8f5bd6'],[.4,'#5e3bb0']]){c.fillStyle=col;c.beginPath();c.ellipse(0,yy,r*1.3,r*.32,0,0,Math.PI);c.lineTo(-r*1.3,yy+r*2);c.lineTo(r*1.3,yy+r*2);c.closePath();c.fill();yy+=h*r}
    c.fillStyle=radg(0,0,r*1.02,[[0,'rgba(255,240,220,.35)'],[.45,'rgba(60,10,90,0)'],[.8,'rgba(25,5,60,.5)'],[1,'rgba(8,3,30,.86)']],-r*.45,-r*.5);c.fillRect(-r,-r,2*r,2*r);c.restore();
    ring(0,Math.PI);c.restore()}
  {const x=W*(wide()?.62:.9),y=H*(wide()?.2:.3),r=26*U;c.fillStyle=radg(x,y,r,['#9fe3e8','#2f7f9c','#0d2f4f'],x-r*.4,y-r*.4);circle(x,y,r);c.fill()}
},
sunset(){const hz=H*(wide()?.64:.6);c.fillStyle=lin(0,0,0,hz,['#21113a','#43184f','#8b2a55','#d84f4e','#ff8f4e','#ffbf6b']);c.fillRect(0,0,W,hz+2);
  const sx=W*(wide()?.68:.6),sr=(wide()?170:190)*U,sy=hz-sr*.35;glow(sx,sy,sr*4.2,'#ff9a4a',.5);mark('pulse',sx,sy,sr/U*2.1,'#ffb35a');
  c.fillStyle=lin(0,sy-sr,0,sy+sr,['#fff0bd','#ffcf74','#ff8d4b']);circle(sx,sy,sr);c.fill();
  // облака полосами
  seed(12);const bands=[[.16,.2,.5,'#5b2160','#8f3560'],[.75,.13,.6,'#4c1d5a','#7d2d5e'],[.35,.34,.75,'#8a2f5c','#d2565a'],[.9,.42,.55,'#a03a59','#ef7355'],[.12,.52,.5,'#b8434f','#ff9558'],[.62,.6,.42,'#c9504c','#ffa65e'],[.86,.74,.5,'#d2604c','#ffbe72'],[.3,.8,.36,'#d8654d','#ffc679']];
  for(const[x,y,w,d,l]of bands){const cw=w*Math.max(W,900*U),ch=26*U+w*38*U,cx=x*W,cy=y*hz;blur(2.2,()=>{c.fillStyle=lin(0,cy-ch,0,cy+ch*.8,[d,l]);c.beginPath();c.moveTo(cx-cw/2,cy+ch*.35);const n=9;for(let i=0;i<=n;i++){const t=i/n,h=Math.sin(Math.PI*t)*ch*R(.5,1.1);c.quadraticCurveTo(cx-cw/2+cw*(t-.5/n),cy-h*1.15,cx-cw/2+cw*t,cy-h*.75+ch*.2)}c.quadraticCurveTo(cx+cw*.3,cy+ch*.6,cx,cy+ch*.52);c.quadraticCurveTo(cx-cw*.3,cy+ch*.62,cx-cw/2,cy+ch*.35);c.fill()})}
  // море
  c.fillStyle=lin(0,hz,0,H,['#c04c55','#6f2350','#33143f','#170a26']);c.fillRect(0,hz,W,H-hz);
  seed(3);for(let i=0;i<150;i++){const t=Math.pow(rnd(),1.5),y=hz+4*U+t*(H-hz)*.95,sp=(sr*.7+t*sr*1.1),x=sx+(rnd()+rnd()-1)*sp,w=R(24,90)*U*(.5+t*1.4);c.fillStyle=hex(pick(['#ffd08a','#ffab66','#ff8a5a']),R(.18,.75)*(1-t*.72));c.beginPath();c.ellipse(x,y,w,(1.6+t*5)*U,0,0,TAU);c.fill();if(i%5===0)mark('glints',x,y,w/U*.9,3+t*6,'#ffdf9e')}
  for(let i=0;i<90;i++){const t=rnd(),y=hz+t*(H-hz);c.fillStyle=hex(t<.4?'#ff9a76':'#8a3a72',R(.05,.2));c.beginPath();c.ellipse(rnd()*W,y,R(40,170)*U,(1.2+t*3.5)*U,0,0,TAU);c.fill()}
  // мысы
  const hill=(pts,col)=>{c.fillStyle=col;c.beginPath();c.moveTo(pts[0][0]*W,hz+2);for(let i=1;i<pts.length;i++){const[a,b]=pts[i-1],[x,y]=pts[i];c.quadraticCurveTo(a*W,hz-b*U,(a+x)/2*W,hz-(b+y)/2*U)}const l=pts[pts.length-1];c.lineTo(l[0]*W,hz+2);c.closePath();c.fill()};
  hill([[-.05,60],[.05,150],[.16,118],[.26,60],[.36,24],[.44,0]],'#7a2b52');hill([[-.05,130],[.02,84],[.1,70],[.18,20],[.24,0]],'#4a1a44');hill([[1.05,120],[1,110],[.93,58],[.86,30],[.79,0]],'#5a1f49');
  c.strokeStyle='#4a1a44';c.lineWidth=3.4*U;c.lineCap='round';for(const[x,y,s]of[[.3,.4,1],[.36,.385,.7],[.33,.43,.55]]){c.beginPath();c.moveTo(x*W-20*U*s,y*hz-6*U*s);c.quadraticCurveTo(x*W-9*U*s,y*hz-13*U*s,x*W,y*hz);c.quadraticCurveTo(x*W+9*U*s,y*hz-13*U*s,x*W+20*U*s,y*hz-6*U*s);c.stroke()}
},
dark(){bg(['#22130d','#180d09']);const s=250*U,g=12*U;c.save();c.translate(W*.5,H*.5);c.rotate(rad(-14));const n=Math.ceil(Math.hypot(W,H)/s/2)+1;seed(4);
  for(let i=-n;i<=n;i++)for(let j=-n;j<=n;j++){const x=i*s,y=j*s*.78,w=s-g,h=s*.78-g,b=26*U,k=R(-.04,.05),q=(a)=>mix(a,k>0?'#ffffff':'#000000',Math.abs(k));
    const poly=(p,col)=>{c.fillStyle=q(col);c.beginPath();p.forEach(([a,b],z)=>z?c.lineTo(a,b):c.moveTo(a,b));c.closePath();c.fill()};
    poly([[x,y],[x+w,y],[x+w-b,y+b],[x+b,y+b]],'#5b3625');poly([[x,y],[x+b,y+b],[x+b,y+h-b],[x,y+h]],'#472a1c');poly([[x+w,y],[x+w,y+h],[x+w-b,y+h-b],[x+w-b,y+b]],'#23130c');poly([[x,y+h],[x+b,y+h-b],[x+w-b,y+h-b],[x+w,y+h]],'#1a0e08');
    c.fillStyle=lin(x+b,y+b,x+w-b,y+h-b,[q('#432819'),q('#2f1a10')]);c.fillRect(x+b,y+b,w-2*b,h-2*b);
    c.strokeStyle=hex('#a06a45',.35);c.lineWidth=1.6*U;c.beginPath();c.moveTo(x+b,y+h-b);c.lineTo(x+b,y+b);c.lineTo(x+w-b,y+b);c.stroke()}
  c.restore();
  c.fillStyle=radg(W*.25,H*.12,Math.hypot(W,H)*.95,[[0,'rgba(255,190,130,.10)'],[.35,'rgba(20,8,4,.12)'],[1,'rgba(10,4,2,.72)']]);c.fillRect(0,0,W,H);
  const L=wide()?[[.965,70*U,330*U],[.9,54*U,130*U],[.82,64*U,230*U],[.7,46*U,70*U],[.33,50*U,80*U],[.2,60*U,190*U],[.11,50*U,100*U],[.04,72*U,300*U]]:[[.93,92*U,420*U],[.76,70*U,170*U],[.57,56*U,70*U],[.36,64*U,120*U],[.2,78*U,300*U],[.05,64*U,190*U]];
  drips((wide()?70:150)*U,L,'#7a4a2f','#5b3320',hex('#2a140a',.75),hex('#ffd9b5',.5),'rgba(0,0,0,.6)',true);
},
blueberry(){bg(['#111a48','#0d1236','#090c26']);seed(8);
  blur(26,()=>{for(const[x,y,r]of(wide()?[[.3,.12,90],[.62,.9,110],[.72,.2,80],[.42,.7,60],[.2,.5,70]]:[[.7,.3,95],[.2,.52,110],[.82,.6,80],[.45,.12,70],[.5,.78,85]]))at(x*W,y*H,R(0,90),r*U,()=>{c.globalAlpha=.5;berry(.45)})});
  const bunch=(ox,oy,list,leaves,rot=0)=>{c.save();c.translate(ox*W,oy*H);c.rotate(rad(rot));for(const[x,y,a,s]of leaves)shadow('rgba(2,4,20,.55)',36,0,16,()=>at(x*U,y*U,a,s*U,()=>leaf('#4c9a7a','#1f5a56',hex('#bfe8cf',.38),.3)));
    for(const[x,y,r,a]of list)shadow('rgba(3,5,24,.7)',38,0,18,()=>at(x*U,y*U,a,r*U,()=>berry(0)));c.restore()};
  if(wide()){bunch(1,1,[[-350,-60,95,10],[-60,-260,105,40],[-205,-190,120,-20],[-95,-75,135,15],[-255,-20,110,60]],[[-250,-230,-48,300],[-120,-330,8,280],[-370,-110,-85,260]]);bunch(0,0,[[230,40,100,30],[60,225,108,-20],[70,70,135,10],[195,165,95,70]],[[200,170,120,290],[90,270,165,270],[260,60,82,250]]);bunch(0,1,[[60,-70,95,20],[190,-20,80,-30]],[[90,-120,20,230],[200,-60,62,220]]);bunch(1,0,[[-70,50,92,-10],[-190,10,70,40]],[[-120,80,-140,240]])}
  else{bunch(1,1,[[-420,-80,100,10],[-70,-400,120,40],[-260,-250,130,-20],[-105,-150,160,15],[-290,-50,135,60]],[[-300,-330,-45,360],[-120,-480,6,330],[-450,-120,-80,300]]);bunch(0,0,[[290,170,105,30],[70,390,120,-20],[90,170,155,10],[235,310,112,70]],[[250,300,125,340],[100,450,168,310],[330,170,85,290]]);bunch(1,.42,[[-40,0,100,-15],[-60,170,78,40]],[[-80,30,-70,250],[-70,190,-120,220]]);bunch(0,.72,[[30,0,92,20]],[[70,-20,55,240],[60,40,105,210]])}
},
neon(){bg(['#150f22','#0f0b19','#0a0812']);const bw=150*U,bh=56*U;seed(9);
  for(let y=0,r=0;y<H;y+=bh,r++)for(let x=-(r%2)*bw/2;x<W;x+=bw){const k=R(0,1);c.fillStyle=mix('#1b1429','#241a35',k);c.beginPath();c.roundRect(x+3*U,y+3*U,bw-6*U,bh-6*U,5*U);c.fill();c.fillStyle=hex('#ffffff',.025);c.fillRect(x+5*U,y+4*U,bw-10*U,2*U);if(k>.8){c.fillStyle=hex('#000000',.18);c.fillRect(x+R(10,60)*U,y+R(8,30)*U,R(20,60)*U,R(6,14)*U)}}
  const tube=(col,path,w=9)=>{c.lineCap='round';c.lineJoin='round';for(const[lw,b,a,cc]of[[w*5.5,34,.5,col],[w*2.4,12,.75,col],[w*1.15,1.2,1,mix(col,'#ffffff',.18)],[w*.42,.6,.95,mix(col,'#ffffff',.86)]]){c.save();c.filter=`blur(${b*c.getTransform().a*U/ (c.getTransform().a||1)}px)`;c.globalAlpha=a;c.globalCompositeOperation='screen';c.strokeStyle=cc;c.lineWidth=lw*U/K;path();c.stroke();c.restore()}};let K=1;
  const sign=(x,y,ang,s,f)=>{K=s*U;at(x*W,y*H,ang,s*U,f);K=1;mark('signs',x*W,y*H,s*2.7)};
  const lightOn=(x,y,r,col,a)=>glow(x*W,y*H,r*U,col,a);
  const PINK='#ff3d9a',CYAN='#18e6e0',YEL='#ffc531',VIO='#9a5bff',ORG='#ff6a3d';
  const candy=()=>{tube(PINK,()=>{c.beginPath();c.arc(0,0,1,0,TAU)});for(const d of[-1,1])tube(CYAN,()=>{c.beginPath();c.moveTo(1.16*d,-.16);c.lineTo(1.98*d,-.72);c.quadraticCurveTo(1.74*d,0,1.98*d,.72);c.lineTo(1.16*d,.16)});for(const x of[-.42,0,.42])tube(YEL,()=>{const h=.55-Math.abs(x)*.35;c.beginPath();c.moveTo(x-h*.35,-h);c.quadraticCurveTo(x+.12,0,x+h*.35,h)},7)};
  const cone=()=>{tube(ORG,()=>{c.beginPath();c.moveTo(-.68,.1);c.lineTo(0,1.7);c.lineTo(.68,.1);c.closePath()});tube(ORG,()=>{c.beginPath();c.moveTo(-.38,.8);c.lineTo(.3,.14);c.moveTo(.38,.8);c.lineTo(-.3,.14)},5);tube(PINK,()=>{c.beginPath();c.moveTo(-.86,.02);c.bezierCurveTo(-1.05,-1.25,1.05,-1.25,.86,.02);c.quadraticCurveTo(.62,.3,.42,.02);c.quadraticCurveTo(.2,.32,0,.02);c.quadraticCurveTo(-.2,.32,-.42,.02);c.quadraticCurveTo(-.62,.3,-.86,.02)});tube(CYAN,()=>{c.beginPath();c.arc(.1,-1.14,.17,0,TAU)},7)};
  const cherry=()=>{tube(PINK,()=>{c.beginPath();c.arc(-.55,.6,.5,0,TAU)});tube(PINK,()=>{c.beginPath();c.arc(.6,.75,.5,0,TAU)});tube('#3dff9a',()=>{c.beginPath();c.moveTo(-.5,.06);c.quadraticCurveTo(-.3,-.6,.3,-1);c.quadraticCurveTo(.5,-.4,.62,.2)});tube('#3dff9a',()=>{c.beginPath();c.moveTo(.3,-1);c.quadraticCurveTo(.8,-1.35,1.25,-1);c.quadraticCurveTo(.85,-.68,.3,-1)})};
  const pop=()=>{tube(CYAN,()=>{c.beginPath();c.moveTo(-.6,.95);c.lineTo(-.6,-.5);c.bezierCurveTo(-.6,-1.35,.6,-1.35,.6,-.5);c.lineTo(.6,.95);c.closePath()});tube(YEL,()=>{c.beginPath();c.moveTo(-.16,1.1);c.lineTo(-.16,1.6);c.quadraticCurveTo(0,1.76,.16,1.6);c.lineTo(.16,1.1)},7);tube(VIO,()=>{c.beginPath();c.moveTo(-.22,-.5);c.lineTo(-.22,.55);c.moveTo(.22,-.5);c.lineTo(.22,.55)},7)};
  if(wide()){for(const l of[[.16,.24,620,PINK,.34],[.86,.3,560,ORG,.3],[.82,.82,560,PINK,.26],[.12,.8,560,CYAN,.26],[.5,.05,500,VIO,.2]])lightOn(...l);sign(.16,.24,-14,105,candy);sign(.88,.26,8,110,cone);sign(.84,.8,-8,100,cherry);sign(.1,.78,10,105,pop)}
  else{for(const l of[[.3,.17,640,PINK,.36],[.82,.4,520,ORG,.3],[.2,.62,520,CYAN,.28],[.74,.84,600,PINK,.32]])lightOn(...l);sign(.33,.17,-14,125,candy);sign(.82,.4,10,125,cone);sign(.19,.61,-10,118,pop);sign(.72,.84,-6,135,cherry)}
  c.fillStyle=radg(W/2,H/2,Math.hypot(W,H)*.62,[[0,'rgba(8,5,16,0)'],[.6,'rgba(8,5,16,.1)'],[1,'rgba(6,4,12,.6)']]);c.fillRect(0,0,W,H);
},
light(){bg(['#5fa8ee','#93c6f6','#c9e2fa','#fde9e0']);glow(W*.86,H*.05,760*U,'#fff1c4',.8);
  const L=wide()?[[.2,.24,460,.75,21],[.6,.16,330,.6,5],[.9,.42,560,.85,7],[.03,.6,600,.85,33],[.45,.56,430,.7,14],[.72,.8,900,1,3],[.16,1.0,1050,1,17],[.98,1.02,860,1,9],[.52,1.1,900,1,40]]
    :[[.74,.17,430,.75,21],[.14,.27,560,.85,5],[.93,.38,520,.8,7],[.42,.47,330,.6,33],[.08,.6,640,.9,14],[.86,.68,720,.95,3],[.14,.83,860,1,17],[.88,.93,940,1,9],[.3,1.03,1000,1,40]];
  for(const[x,y,w,a,q]of L)if(y<1)mark('toys',x*W,y*H,Math.min(260,w*.36));
  for(const[x,y,w,a,q]of L)cloud(x*W,y*H,w*U*1.1,mix('#86b2e6','#dcb6c4',Math.min(1,y*.75)),a,q);
},
candy(){bg(['#ffe9f2','#ffd6e6','#ffc7dd'],.6,1);seed(6);
  blur(60,()=>{for(const[x,y,r,col]of[[.1,.2,300,'#fff6ee'],[.9,.45,340,'#ffb8d6'],[.2,.8,360,'#ffe0ec']]){c.fillStyle=hex(col,.8);circle(x*W,y*H,r*U);c.fill()}});
  const sh=f=>shadow('rgba(196,60,120,.3)',34,10,22,f);
  const put=(x,y,a,s,f)=>sh(()=>{const o=document.createElement('canvas');o.width=W;o.height=H;const k=c;c=o.getContext('2d');at(x*W,y*H,a,s*U,f);c=k;c.drawImage(o,0,0)});
  const P=['#f2438f','#ff7db3','#ffb347','#7fd8be','#a98bf0'];
  // посыпка
  for(let i=0;i<(wide()?110:120);i++){const x=rnd()*W,y=rnd()*H;c.save();c.translate(x,y);c.rotate(rnd()*TAU);c.fillStyle=hex(pick(P),.62);c.beginPath();c.roundRect(-15*U,-4.6*U,30*U,9.2*U,4.6*U);c.fill();c.fillStyle='rgba(255,255,255,.45)';c.beginPath();c.roundRect(-10*U,-3*U,16*U,2.4*U,1.2*U);c.fill();c.restore()}
  const A=()=>lollipop('#fff4f7','#f2438f'),B=()=>lollipop('#ffe6b8','#ff8a3d'),D=()=>lollipop('#e9fff7','#4fc9a4'),V=()=>lollipop('#f6efff','#9b77ee');
  const w1=()=>wrapped('#f2438f','#f2438f','#fff2f6'),w2=()=>wrapped('#7fd0bb','#57c2a5','#f3fffb'),w3=()=>wrapped('#ffb04a','#ff9330','#fff6e2'),w4=()=>wrapped('#a98bf0','#9271e6','#f8f4ff');
  if(wide()){put(.08,.2,-24,130,A);put(.93,.72,28,140,V);put(.86,.14,-18,82,w1);put(.1,.82,16,86,w3);put(.34,.94,-20,68,w2);put(.66,.05,24,64,w4);put(.27,.1,30,58,w2);put(.7,.9,12,66,w1);put(.985,.36,-14,64,w3)}
  else{put(.17,.12,-24,150,A);put(.86,.8,26,165,V);put(.84,.13,-20,92,w1);put(.12,.42,68,84,w3);put(.9,.4,-30,118,D);put(.16,.72,-18,100,w2);put(.24,.94,20,120,B);put(.52,.27,18,62,w4);put(.55,.6,-36,60,w1);put(.62,.95,-12,72,w3)}
},
caramel(){bg(['#fff3df','#ffe6c2','#fcd6a2'],.4,1);seed(2);
  // мягкие волны ириса
  for(let i=0;i<5;i++){const y=H*(.38+i*.14);c.fillStyle=hex(i%2?'#fff1d8':'#f6c98d',.32);c.beginPath();c.moveTo(-10,y);c.bezierCurveTo(W*.3,y-150*U,W*.6,y+150*U,W+10,y-60*U);c.lineTo(W+10,H+10);c.lineTo(-10,H+10);c.closePath();c.fill()}
  const cube=(x,y,s,a)=>{const o=document.createElement('canvas');o.width=W;o.height=H;const k=c;c=o.getContext('2d');at(x*W,y*H,a,s*U,()=>{
      const face=(p,g)=>{c.fillStyle=g;c.strokeStyle=g;c.lineJoin='round';c.lineWidth=.16;c.beginPath();p.forEach(([a,b],i)=>i?c.lineTo(a,b):c.moveTo(a,b));c.closePath();c.fill();c.stroke()};
      face([[-.9,-.36],[0,.1],[0,1.06],[-.9,.58]],lin(-.9,0,0,.6,['#d98a3c','#b9661f']));face([[.9,-.36],[0,.1],[0,1.06],[.9,.58]],lin(0,0,.9,.6,['#a9581a','#8c430f']));face([[0,-.84],[.9,-.36],[0,.1],[-.9,-.36]],lin(-.9,-.8,.9,.1,['#f7be74','#e2933f']));
      c.fillStyle='rgba(255,255,255,.32)';c.beginPath();c.moveTo(-.62,-.38);c.lineTo(-.02,-.7);c.lineTo(.12,-.63);c.lineTo(-.48,-.31);c.closePath();c.fill();
      for(let i=0;i<9;i++){const u=R(-.75,.75),v=R(-.8,.8)*(1-Math.abs(u)),z=R(.035,.065);c.save();c.translate(u*.9,-.37+v*.42);c.rotate(rnd()*3);c.fillStyle='rgba(255,252,244,.95)';c.fillRect(-z,-z,2*z,2*z);c.fillStyle='rgba(190,130,70,.35)';c.fillRect(-z,z*.4,2*z,z*.6);c.restore()}});c=k;shadow('rgba(130,66,14,.36)',36,6,24,()=>c.drawImage(o,0,0))};
  if(wide()){cube(.9,.8,135,-8);cube(.79,.93,105,12);cube(.97,.6,80,16);cube(.07,.86,125,10);cube(.17,.96,85,-14);cube(.52,.97,58,8)}
  else{cube(.84,.86,170,-8);cube(.56,.96,125,12);cube(.93,.7,96,16);cube(.14,.93,140,10);cube(.1,.66,82,-14);cube(.9,.47,66,-10)}
  const L=wide()?[[.965,78*U,360*U],[.9,56*U,150*U],[.8,66*U,240*U],[.68,48*U,80*U],[.36,52*U,90*U],[.22,64*U,220*U],[.12,52*U,110*U],[.04,78*U,330*U]]:[[.94,88*U,330*U],[.78,74*U,520*U],[.58,58*U,120*U],[.4,68*U,230*U],[.22,82*U,410*U],[.06,64*U,170*U]];
  drips((wide()?80:170)*U,L,'#f0ab5a','#d17f2e',hex('#97500f',.62),hex('#fff1d6',.82),'rgba(140,72,14,.38)',true);
},
mint(){bg(['#effcf3','#d9f6e4','#bfecd2'],.5,1);seed(7);
  blur(50,()=>{for(const[x,y,a,s]of[[.15,.45,30,420],[.8,.62,-40,460],[.5,.1,100,380],[.6,.95,-10,400]]){c.globalAlpha=.4;at(x*W,y*H,a,s*U,()=>leaf('#8fdcbd','#5fc39d','rgba(0,0,0,0)',.38))}});
  const sprig=(x,y,ang,s)=>{const g=[['#8fe3a6','#36a566'],['#a4ebb4','#47b574'],['#7bd796','#2a9458']];mark('toys',x*W,y*H,s*1.1);c.save();c.translate(x*W,y*H);c.rotate(rad(ang));c.scale(s*U,s*U);
    c.strokeStyle=lin(0,.6,0,-1.5,['#3f9c63','#7fd79a']);c.lineWidth=.045;c.lineCap='round';c.beginPath();c.moveTo(0,1.6);c.quadraticCurveTo(.06,.3,0,-1.1);c.stroke();
    const row=[[.92,1.22,84],[.12,1.08,68],[-.52,.8,50]];row.forEach(([y,l,a],i)=>{for(const d of[-1,1]){const[p,q]=g[(i+(d>0))%3];c.save();c.shadowColor='rgba(20,96,70,.34)';c.shadowBlur=30*U;c.shadowOffsetY=14*U;c.translate(.01*d,y);c.rotate(rad(d*a+R(-5,5)));c.scale(l,l);leafPath(.43,8);c.fillStyle=q;c.fill();c.shadowColor='transparent';leaf(p,q,hex('#efffee',.5),.43,8,true);c.restore()}});
    for(const[a,l]of[[-26,.52],[26,.52],[0,.5]]){c.save();c.translate(0,-1);c.rotate(rad(a));c.scale(l,l);leaf('#c4f5cb','#6dd08e',hex('#ffffff',.5),.42,7,true);c.restore()}c.restore()};
  if(wide()){sprig(.06,.93,34,230);sprig(.95,.1,-148,220);sprig(.93,.97,-32,190);sprig(.09,.04,150,170)}
  else{sprig(.1,.9,30,265);sprig(.94,.12,-148,255);sprig(.98,.62,-62,190);sprig(.02,.38,98,165)}
  // капли росы
  for(let i=0;i<(wide()?26:28);i++){const x=rnd()*W,y=rnd()*H,r=R(5,17)*U;c.save();c.shadowColor='rgba(25,110,82,.3)';c.shadowBlur=9*U;c.shadowOffsetY=5*U;c.fillStyle=lin(x-r,y-r,x+r,y+r,['rgba(150,220,192,.9)','rgba(240,255,249,.95)']);circle(x,y,r);c.fill();c.restore();c.fillStyle='rgba(255,255,255,.95)';c.beginPath();c.ellipse(x-r*.35,y-r*.4,r*.26,r*.17,-.7,0,TAU);c.fill();if(r>8*U)mark('stars',x-r*.35,y-r*.4,r/U*.17,'#ffffff')}
},
peach(){bg(['#fff3e6','#ffe3d0','#ffcdb4'],.5,1);seed(11);
  blur(55,()=>{for(const[x,y,r,col]of[[.75,.3,300,'#ffc09a'],[.2,.62,340,'#fff0dc'],[.6,.92,320,'#ffb193']]){c.fillStyle=hex(col,.6);circle(x*W,y*H,r*U);c.fill()}});
  const put=(x,y,a,s,f)=>{const o=document.createElement('canvas');o.width=W;o.height=H;const k=c;c=o.getContext('2d');at(x*W,y*H,a,s*U,f);c=k;shadow('rgba(190,76,44,.34)',44,8,26,()=>c.drawImage(o,0,0))};
  const lf=(a,b)=>()=>leaf(a,b,hex('#eaffd8',.45),.24);
  const whole=()=>{at(.06,-.98,62,1.25,lf('#9ccf7e','#4f9a5c'));at(.02,-.98,-40,.95,lf('#86c274','#3f8a55'));peach()};
  if(wide()){put(.93,.8,-10,185,whole);put(.79,.95,20,125,peachHalf);put(.06,.16,14,165,whole);put(.055,.92,-24,120,peachHalf);put(.95,.08,24,84,()=>blossom());put(.86,.18,-10,52,()=>blossom());put(.21,.05,0,50,()=>blossom());put(.17,.95,18,58,()=>blossom());put(.68,.97,40,40,()=>blossom())}
  else{put(.82,.84,-10,235,whole);put(.4,.95,22,155,peachHalf);put(.14,.16,14,205,whole);put(.93,.44,-24,140,peachHalf);put(.86,.1,24,100,()=>blossom());put(.7,.17,-10,58,()=>blossom());put(.08,.55,0,88,()=>blossom());put(.2,.63,30,50,()=>blossom());put(.09,.86,18,64,()=>blossom())}
  for(let i=0;i<14;i++){const x=rnd()*W,y=rnd()*H;at(x,y,rnd()*360,R(16,30)*U,()=>{c.fillStyle=lin(0,0,0,-1,['#f7a0a8','#ffe3e2']);c.globalAlpha=.8;c.beginPath();c.moveTo(0,0);c.bezierCurveTo(-.6,-.4,-.45,-1,0,-.9);c.bezierCurveTo(.45,-1,.6,-.4,0,0);c.fill()})}
}};
function paint(ctx,name,w,h){LIVE={};c=ctx;W=w;H=h;U=Math.min(w,h)/1080;seed(1);c.save();SCENES[name]();c.restore()}

// ------------------------------------------------------------ живой слой
// Чего на картинке нет, а в чате движется: n — сколько, size — размер, speed — пикселей в секунду, spin — градусов в секунду
const LIFE={
  newyear:{fall:{n:40,cells:[0,0,0,1],size:[7,24],speed:[42,96],sway:26,spin:18,alpha:.85}},
  space:{meteor:{every:11}},
  blueberry:{flies:{n:16,size:[3,5.5],color:'#ffdf8a'}},
  light:{drift:{n:4,cells:[0,1],size:[230,400],speed:[9,20],y:[.04,.72],alpha:.86}},
  candy:{fall:{n:12,cells:[0,1,2,3,4],size:[30,40],speed:[24,46],sway:18,spin:34,alpha:.8}},
  mint:{fall:{n:7,cells:[0,1],size:[44,72],speed:[30,52],sway:70,spin:44,alpha:.95}},
  peach:{fall:{n:12,cells:[0,1],size:[30,52],speed:[32,60],sway:56,spin:52,alpha:.95}},
};
// Рисунки для живого слоя одной лентой: [что рисуем, ширина, высота], начало координат в середине
const PARTS={
  newyear:[[64,64,()=>{c.fillStyle=radg(0,0,30,[[0,'rgba(255,255,255,1)'],[.35,'rgba(255,255,255,.75)'],[1,'rgba(255,255,255,0)']]);circle(0,0,30);c.fill()}],
    [96,96,()=>{c.strokeStyle='#fff';c.lineWidth=5;c.lineCap='round';for(let i=0;i<6;i++){c.save();c.rotate(i*TAU/6);c.beginPath();c.moveTo(0,0);c.lineTo(0,-41);c.moveTo(0,-19);c.lineTo(10,-29);c.moveTo(0,-19);c.lineTo(-10,-29);c.moveTo(0,-31);c.lineTo(7,-38);c.moveTo(0,-31);c.lineTo(-7,-38);c.stroke();c.restore()}}]],
  light:[5,33].map(q=>[660,430,()=>{const m=c.getTransform();c.setTransform(1,0,0,1,0,0);cloud(m.e,m.f+90,440,'#8db8ea',1,q);c.setTransform(m)}]),
  candy:['#f2438f','#ff9f3d','#57c2a5','#9271e6','#ff7db3'].map(col=>[76,28,()=>{c.fillStyle=lin(0,-11,0,11,[mix(col,'#ffffff',.25),col,mix(col,'#000000',.1)]);c.beginPath();c.roundRect(-36,-11,72,22,11);c.fill();c.fillStyle='rgba(255,255,255,.6)';c.beginPath();c.roundRect(-26,-7,40,5,2.5);c.fill()}]),
  mint:[['#8fe3a6','#36a566'],['#a4ebb4','#2a9458']].map(([p,q])=>[92,132,()=>{c.translate(0,58);c.scale(116,116);leaf(p,q,hex('#efffee',.5),.36,8,true)}]),
  peach:[['#f79aa8','#ffe3e2'],['#ffab8f','#ffeadb']].map(([p,q])=>[88,96,()=>{c.translate(0,42);c.scale(84,84);c.fillStyle=lin(0,0,0,-1,[p,q]);c.beginPath();c.moveTo(0,0);c.bezierCurveTo(-.62,-.4,-.5,-1,-.06,-.96);c.quadraticCurveTo(0,-.88,.06,-.96);c.bezierCurveTo(.5,-1,.62,-.4,0,0);c.fill();c.strokeStyle='rgba(225,95,105,.3)';c.lineWidth=.022;c.beginPath();c.moveTo(0,-.06);c.quadraticCurveTo(.03,-.45,0,-.8);c.stroke()}]),
};
const DROPS={dark:['#8a583a','#5b3320','#2a140a','#ffd9b5'],caramel:['#eda24d','#d17f2e','#97500f','#fff1d6']};
// Падающая капля: ширина 1, острый хвост вверх
function drop([a,b,e,s]){const body=()=>{c.beginPath();c.moveTo(0,-1);c.bezierCurveTo(.12,-.55,.5,-.3,.5,.12);c.bezierCurveTo(.5,.42,.27,.62,0,.62);c.bezierCurveTo(-.27,.62,-.5,.42,-.5,.12);c.bezierCurveTo(-.5,-.3,-.12,-.55,0,-1);c.closePath()};
  body();c.fillStyle=radg(0,.1,.85,[a,b,mix(b,e,.6)],-.16,-.02);c.fill();c.save();body();c.clip();c.filter='blur(3px)';c.strokeStyle=hex(e,.6);c.lineWidth=.12;body();c.stroke();c.restore();c.fillStyle=hex(s,.85);c.beginPath();c.ellipse(-.2,.04,.07,.17,.25,0,TAU);c.fill()}
// ------------------------------------------------------------ украшения у чатов на главном экране: по четыре на тему, радиус 1
const STICKER=192;
const star=(n,r,q)=>{c.beginPath();for(let i=0;i<n*2;i++){const a=-Math.PI/2+i*Math.PI/n,k=i%2?q:r;c.lineTo(Math.cos(a)*k,Math.sin(a)*k)}c.closePath()};
const heart=()=>{c.beginPath();c.moveTo(0,.92);c.bezierCurveTo(-1.5,-.1,-.95,-1.15,0,-.42);c.bezierCurveTo(.95,-1.15,1.5,-.1,0,.92);c.closePath()};
const puffs=(list,col)=>{c.fillStyle=col;c.beginPath();for(const[x,y,r]of list){c.moveTo(x+r,y);c.arc(x,y,r,0,TAU)}c.fill()};
const smallCloud=()=>{const L=[[-.55,.22,.4],[-.12,-.1,.55],[.45,.1,.45],[.05,.3,.4],[.7,.32,.3],[-.8,.38,.26]];puffs(L.map(([x,y,r])=>[x,y+.06,r+.035]),'#5f9fdf');puffs(L,lin(0,-.6,0,.75,['#ffffff','#e6f2fe','#a9d0f6']));puffs([[-.2,-.22,.34],[.38,.02,.26],[-.6,.14,.22]],'rgba(255,255,255,.75)')};
const tubed=(col,path)=>{c.lineCap=c.lineJoin='round';for(const[w,a,q]of[[.5,.22,col],[.3,.45,col],[.17,1,col],[.07,1,mix(col,'#ffffff',.85)]]){c.globalAlpha=a;c.strokeStyle=q;c.lineWidth=w;path();c.stroke()}c.globalAlpha=1};
const shine=(x,y,a,b,r=-35,al=.65)=>{c.fillStyle=`rgba(255,255,255,${al})`;c.beginPath();c.ellipse(x,y,a,b,rad(r),0,TAU);c.fill()};
const mould=(x,y,w,h)=>{const b=.11,P=(p,col)=>{c.fillStyle=col;c.beginPath();p.forEach(([u,v])=>c.lineTo(u,v));c.closePath();c.fill()};
  P([[x,y],[x+w,y],[x+w-b,y+b],[x+b,y+b]],'#b57a4d');P([[x,y],[x+b,y+b],[x+b,y+h-b],[x,y+h]],'#8f5a36');P([[x+w,y],[x+w,y+h],[x+w-b,y+h-b],[x+w-b,y+b]],'#4d2a18');P([[x,y+h],[x+b,y+h-b],[x+w-b,y+h-b],[x+w,y+h]],'#3b1f11');c.fillStyle=lin(x,y,x+w,y+h,['#87542f','#683c20']);c.fillRect(x+b,y+b,w-2*b,h-2*b)};
const STICKERS={
  newyear:[()=>{seed(3);at(0,.12,0,.86,mandarin)},()=>at(.16,-.78,14,.68,()=>bulb('#f0263c')),()=>at(-.72,-.42,0,1.36,()=>gift(1.06,.9,'#c42a45','#f3c04a')),
    ()=>{star(5,1,.46);c.lineJoin='round';c.lineWidth=.14;c.strokeStyle=c.fillStyle=lin(-.6,-1,.6,1,['#ffe9a0','#ffc93d','#ea9a17']);c.fill();c.stroke();shine(-.2,-.3,.2,.08,-60)}],
  space:[()=>{c.save();c.rotate(rad(-18));const ring=(a,b)=>{for(const[q,w,col]of[[1.02,.17,'#f7a7c4'],[1.2,.08,'#c99bff']]){c.strokeStyle=col;c.lineWidth=w;c.beginPath();c.ellipse(0,0,q,q*.3,0,a,b);c.stroke()}};ring(Math.PI,TAU);c.save();circle(0,0,.68);c.clip();c.fillStyle='#f3a6bd';c.fillRect(-1,-1,2,2);for(const[y,h,q]of[[-.7,.3,'#9a68de'],[-.28,.16,'#ffd6b8'],[.02,.2,'#ef7fa8'],[.34,.4,'#8f5bd6']]){c.fillStyle=q;c.fillRect(-1,y,2,h)}c.fillStyle=radg(0,0,.75,[[0,'rgba(255,245,230,.4)'],[.5,'rgba(60,10,90,0)'],[1,'rgba(25,5,60,.6)']],-.3,-.35);c.fillRect(-1,-1,2,2);c.restore();ring(0,Math.PI);c.restore()},
    ()=>{c.fillStyle=radg(0,0,1,['#ffffff','#fff1c9','#ffc95c']);c.beginPath();for(let i=0;i<4;i++){const a=i*Math.PI/2-Math.PI/2;c.lineTo(Math.cos(a),Math.sin(a));c.quadraticCurveTo(0,0,Math.cos(a+Math.PI/2),Math.sin(a+Math.PI/2))}c.fill();at(.66,-.62,0,.3,()=>{c.beginPath();for(let i=0;i<4;i++){const a=i*Math.PI/2-Math.PI/2;c.lineTo(Math.cos(a),Math.sin(a));c.quadraticCurveTo(0,0,Math.cos(a+Math.PI/2),Math.sin(a+Math.PI/2))}c.fill()})},
    ()=>{c.fillStyle=radg(0,0,1,['#fff4dc','#f1d7b8','#c9a8c8'],-.4,-.4);c.beginPath();c.arc(0,0,.92,rad(50),rad(310));c.bezierCurveTo(-.1,-.5,-.1,.5,Math.cos(rad(50))*.92,Math.sin(rad(50))*.92);c.fill();c.fillStyle='rgba(150,120,160,.4)';for(const[x,y,r]of[[-.6,-.1,.13],[-.4,.45,.1],[-.35,-.5,.09]]){circle(x,y,r);c.fill()}},
    ()=>{c.save();c.rotate(rad(38));c.fillStyle='#ff8a4c';c.beginPath();c.moveTo(-.18,.62);c.quadraticCurveTo(0,1.35,.18,.62);c.fill();c.fillStyle='#ffd76a';c.beginPath();c.moveTo(-.09,.62);c.quadraticCurveTo(0,1,.09,.62);c.fill();for(const d of[-1,1]){c.fillStyle=d<0?'#e2557f':'#b93a66';c.beginPath();c.moveTo(.3*d,.12);c.quadraticCurveTo(.72*d,.35,.66*d,.78);c.lineTo(.26*d,.55);c.fill()}c.fillStyle=lin(-.4,0,.4,0,['#ffffff','#f1ecff','#b9aee0']);c.beginPath();c.moveTo(0,-1.08);c.bezierCurveTo(.5,-.6,.46,.2,.26,.64);c.lineTo(-.26,.64);c.bezierCurveTo(-.46,.2,-.5,-.6,0,-1.08);c.fill();c.fillStyle='#e2557f';c.beginPath();c.moveTo(0,-1.08);c.quadraticCurveTo(.24,-.84,.33,-.58);c.lineTo(-.33,-.58);c.quadraticCurveTo(-.24,-.84,0,-1.08);c.fill();c.fillStyle='#5a3bb8';circle(0,-.2,.2);c.fill();c.fillStyle='#8fe0f2';circle(0,-.2,.14);c.fill();c.restore()}],
  sunset:[()=>{c.save();circle(0,0,.95);c.clip();c.fillStyle=lin(0,-1,0,1,['#ffe08a','#ffab4f','#f2604f','#c23a6a']);c.fillRect(-1,-1,2,2);c.globalCompositeOperation='destination-out';for(const[y,h]of[[.08,.06],[.3,.09],[.54,.12]])c.fillRect(-1,y,2,h);c.restore()},
    ()=>{c.fillStyle='#ff8a3a';circle(0,0,.95);c.fill();c.fillStyle='#ffe6b8';circle(0,0,.83);c.fill();for(let i=0;i<8;i++){c.save();c.rotate(i*TAU/8);c.fillStyle=lin(0,-.1,0,-.76,['#ffc65e','#ff9a3d']);c.beginPath();c.moveTo(0,-.1);c.lineTo(.26,-.66);c.quadraticCurveTo(0,-.84,-.26,-.66);c.closePath();c.fill();c.restore()}shine(-.36,-.42,.2,.09)},
    ()=>at(0,.05,10,.98,()=>blossom('#ff9d8a')),
    ()=>{c.strokeStyle=lin(-.1,0,.2,0,['#a5673f','#6d3b2a']);c.lineWidth=.17;c.lineCap='round';c.beginPath();c.moveTo(.12,1);c.quadraticCurveTo(-.12,.3,.02,-.32);c.stroke();for(const[a,l]of[[-118,.95],[-78,.98],[-28,.8],[28,.8],[74,.98],[116,.9]])at(.02,-.34,a,l,()=>{c.fillStyle=lin(-.2,0,.2,0,['#58c48a','#1f7a5c']);c.beginPath();c.moveTo(0,0);c.quadraticCurveTo(-.34,-.55,0,-1);c.quadraticCurveTo(.16,-.5,0,0);c.fill()});c.fillStyle='#8a5130';for(const[x,y]of[[-.1,-.24],[.14,-.2]]){circle(x,y,.12);c.fill()}}],
  dark:[()=>{c.save();c.rotate(rad(-12));for(const x of[-.94,.02])for(const y of[-.82,.02])mould(x,y,.92,.8);c.restore()},
    ()=>{c.fillStyle=radg(0,0,1,['#a56b42','#6d3f23','#3a1e10'],-.35,-.4);circle(0,0,.94);c.fill();c.save();circle(0,0,.94);c.clip();c.strokeStyle='#f3d9b8';c.lineWidth=.11;c.lineCap='round';c.beginPath();for(let i=-3;i<=3;i++)c.quadraticCurveTo(i*.3+.32,-1.1*(i%2?1:-1),i*.3+.15,1.0*(i%2?1:-1));c.stroke();c.restore();shine(-.42,-.48,.2,.1)},
    ()=>{c.fillStyle=radg(0,0,1,['#f0c489','#d99a58','#a86a34'],-.3,-.35);c.beginPath();for(let i=0;i<=36;i++){const a=i*TAU/36,r=.93+.035*Math.sin(i*2.3);c.lineTo(Math.cos(a)*r,Math.sin(a)*r)}c.fill();for(const[x,y,r]of[[-.4,-.35,.19],[.32,-.45,.16],[.05,.08,.2],[-.5,.3,.15],[.5,.2,.18],[.02,.6,.16],[-.02,-.72,.11]]){c.fillStyle='#4a2715';circle(x,y,r);c.fill();shine(x-r*.3,y-r*.35,r*.35,r*.2,-35,.4)}},
    ()=>{heart();c.fillStyle=radg(0,0,1.15,['#a4683f','#704024','#3f2112'],-.4,-.45);c.fill();shine(-.52,-.42,.24,.12);c.strokeStyle='#f6dcc2';c.lineWidth=.08;c.lineCap='round';c.beginPath();c.moveTo(-.55,.12);c.quadraticCurveTo(-.2,-.2,.1,.14);c.quadraticCurveTo(.36,.4,.66,.06);c.stroke()}],
  blueberry:[()=>at(0,0,0,.94,()=>berry(0)),()=>{at(.1,-.2,38,1.05,()=>leaf('#6cc49a','#2a7a68',hex('#dfffe9',.5),.34));at(-.36,.28,0,.6,()=>berry(0));at(.42,.34,20,.54,()=>berry(0))},
    ()=>{at(-.46,.34,0,.52,()=>berry(0));at(.46,.36,30,.52,()=>berry(0));at(0,-.4,-20,.56,()=>berry(0))},
    ()=>{at(-.1,.9,-24,1.6,()=>leaf('#7fd3a8','#2c7f6c',hex('#eafff1',.55),.34));at(.1,.92,34,1.35,()=>leaf('#5cb890','#1f6658',hex('#dfffe9',.45),.34))}],
  neon:[()=>tubed('#ff3d9a',()=>{c.save();c.scale(.82,.82);heart();c.restore()}),()=>tubed('#ffc531',()=>star(5,.88,.42)),()=>tubed('#18e6e0',()=>{c.beginPath();c.moveTo(.2,-.88);c.lineTo(-.5,.12);c.lineTo(-.02,.12);c.lineTo(-.2,.88);c.lineTo(.5,-.16);c.lineTo(.02,-.16);c.closePath()}),
    ()=>{tubed('#b06bff',()=>circle(0,0,.52));for(const d of[-1,1])tubed('#18e6e0',()=>{c.beginPath();c.moveTo(.62*d,-.08);c.lineTo(.96*d,-.42);c.lineTo(.96*d,.42);c.lineTo(.62*d,.08);c.closePath()})}],
  light:[()=>at(0,.02,0,1,smallCloud),()=>{c.strokeStyle='#ffc23d';c.lineWidth=.11;c.lineCap='round';for(let i=0;i<9;i++){const a=i*TAU/9+.2;c.beginPath();c.moveTo(.3+Math.cos(a)*.62,-.32+Math.sin(a)*.62);c.lineTo(.3+Math.cos(a)*.78,-.32+Math.sin(a)*.78);c.stroke()}c.fillStyle=radg(.3,-.32,.5,['#fff0a8','#ffc93d']);circle(.3,-.32,.48);c.fill();at(-.14,.36,0,.78,smallCloud)},
    ()=>{['#ff7a7a','#ffb347','#ffe066','#7bd88f','#6db3f2','#a98bea'].forEach((q,i)=>{c.strokeStyle=q;c.lineWidth=.13;c.beginPath();c.arc(0,.5,.98-i*.115,Math.PI,TAU);c.stroke()});for(const d of[-1,1])at(.66*d,.52,0,.42,smallCloud)},
    ()=>{c.strokeStyle='#8d6a4d';c.lineWidth=.045;for(const d of[-1,1]){c.beginPath();c.moveTo(.34*d,.3);c.lineTo(.17*d,.66);c.stroke()}c.fillStyle='#c98c55';c.beginPath();c.roundRect(-.2,.64,.4,.32,.07);c.fill();c.save();c.beginPath();c.moveTo(-.3,.4);c.bezierCurveTo(-1.05,-.1,-.8,-1.02,0,-1.02);c.bezierCurveTo(.8,-1.02,1.05,-.1,.3,.4);c.closePath();c.clip();for(let i=0;i<5;i++){c.fillStyle=i%2?'#ffffff':'#ff7d8c';c.fillRect(-.9+i*.36,-1.1,.37,1.6)}c.fillStyle=radg(0,0,1.1,[[0,'rgba(255,255,255,.35)'],[.6,'rgba(0,0,0,0)'],[1,'rgba(90,30,80,.28)']],-.3,-.6);c.fillRect(-1,-1.1,2,1.6);c.restore()}],
  candy:[()=>at(-.22,-.36,-22,.62,()=>{c.save();c.beginPath();c.rect(-2,-2,4,4.2);c.clip();lollipop('#fff4f7','#f2438f');c.restore()}),()=>at(0,0,-24,.54,()=>wrapped('#7fd0bb','#57c2a5','#f3fffb')),
    ()=>{c.fillStyle=radg(0,0,1,['#ffd9a8','#f0aa5e','#cf7f38'],-.2,-.2);circle(0,0,.95);c.fill();c.fillStyle='#ff7db3';c.beginPath();for(let i=0;i<=48;i++){const a=i*TAU/48,r=.82+.055*Math.sin(a*7);c.lineTo(Math.cos(a)*r,Math.sin(a)*r)}c.fill();[['#fff',-.5,-.35,30],['#ffe066',.1,-.62,80],['#7fd0bb',.55,-.3,-30],['#fff',.6,.25,60],['#9271e6',.2,.62,10],['#ffe066',-.35,.55,-50],['#7fd0bb',-.65,.12,90]].forEach(([q,x,y,a])=>at(x,y,a,1,()=>{c.fillStyle=q;c.beginPath();c.roundRect(-.12,-.04,.24,.08,.04);c.fill()}));c.save();c.globalCompositeOperation='destination-out';circle(0,0,.27);c.fill();c.restore();c.strokeStyle='#b9682f';c.lineWidth=.05;circle(0,0,.29);c.stroke()},
    ()=>at(0,0,18,.54,()=>wrapped('#f2438f','#f2438f','#fff2f6'))],
  caramel:[()=>{c.save();c.rotate(rad(-10));c.fillStyle='#8a4a10';c.beginPath();c.roundRect(-.82,-.62,1.64,1.5,.24);c.fill();c.fillStyle=lin(-.8,-.8,.8,.6,['#ffc875','#e59a3d','#c4741d']);c.beginPath();c.roundRect(-.82,-.84,1.64,1.46,.24);c.fill();c.strokeStyle='rgba(255,240,205,.6)';c.lineWidth=.06;c.beginPath();c.roundRect(-.64,-.67,1.28,1.12,.14);c.stroke();shine(-.4,-.46,.26,.09,-10,.75);c.restore()},
    ()=>at(0,0,-22,.54,()=>wrapped('#e7a23c','#c9781c','#fff1cf')),
    ()=>{c.save();c.translate(0,.32);c.scale(1.15,1.05);drop(['#ffc46a','#e0903a','#a55a12','#fff1d6']);c.restore()},
    ()=>{c.fillStyle='#f7ead6';c.beginPath();c.ellipse(0,.72,1,.22,0,0,TAU);c.fill();c.fillStyle=lin(0,-.4,0,.75,['#ffe3a0','#ffcf74']);c.beginPath();c.moveTo(-.52,-.42);c.lineTo(.52,-.42);c.lineTo(.78,.62);c.quadraticCurveTo(0,.92,-.78,.62);c.closePath();c.fill();c.fillStyle=lin(0,-.6,0,.1,['#c4701c','#8f4a0c']);c.beginPath();c.moveTo(-.54,-.42);c.quadraticCurveTo(0,-.66,.54,-.42);c.lineTo(.6,-.1);c.quadraticCurveTo(.46,.22,.32,-.06);c.quadraticCurveTo(.16,.3,-.04,-.02);c.quadraticCurveTo(-.24,.24,-.36,-.06);c.quadraticCurveTo(-.5,.14,-.61,-.1);c.closePath();c.fill();shine(-.2,-.42,.2,.05,0,.6)}],
  mint:[()=>{for(const[a,l]of[[-62,1.05],[62,1.05],[0,1.62]])at(0,.8,a,l,()=>leaf('#8fe3a6','#2f9a5e',hex('#efffee',.55),.38,8,true))},
    ()=>{c.fillStyle='#ffffff';circle(0,0,.94);c.fill();c.save();circle(0,0,.94);c.clip();c.fillStyle='#38b277';for(let i=0;i<6;i++){c.save();c.rotate(i*TAU/6);c.beginPath();c.moveTo(0,0);c.quadraticCurveTo(.62,-.3,1.05,.1);c.lineTo(.95,.62);c.quadraticCurveTo(.5,.1,0,0);c.fill();c.restore()}c.fillStyle=radg(0,0,1,[[0,'rgba(255,255,255,.5)'],[.5,'rgba(255,255,255,0)'],[1,'rgba(0,70,40,.3)']],-.3,-.35);c.fillRect(-1,-1,2,2);c.restore()},
    ()=>at(-.45,.72,32,1.85,()=>leaf('#a4ebb4','#2a9458',hex('#efffee',.55),.4,8,true)),
    ()=>{const dome=(y,d)=>{c.save();c.translate(0,y);c.scale(1,d);c.fillStyle=lin(0,-.62,0,.1,['#b6f0cb','#5cc78c']);c.beginPath();c.moveTo(-.94,.04);c.bezierCurveTo(-.94,-.62,-.5,-.72,0,-.72);c.bezierCurveTo(.5,-.72,.94,-.62,.94,.04);c.quadraticCurveTo(0,.2,-.94,.04);c.fill();c.restore()};dome(.26,-1);c.fillStyle='#ffedb0';c.beginPath();c.roundRect(-.86,-.14,1.72,.34,.17);c.fill();dome(-.16,1);shine(-.4,-.62,.24,.08,-14)}],
  peach:[()=>{at(.1,-.62,62,.85,()=>leaf('#9ed36a','#3f8a3a',hex('#f4ffe0',.5),.32));at(0,.12,0,.84,peach)},()=>{seed(5);at(0,0,0,.94,peachHalf)},()=>at(0,.04,0,.98,()=>blossom()),
    ()=>{at(-.36,.3,-10,.6,peach);at(.4,-.3,24,.56,()=>blossom('#ffe0d4'))}],
};
/** Лента из четырёх украшений; ободок цвета фона отделяет украшение от аватарки. */
function stickers(name,edge){
  const v=document.createElement('canvas'),q=STICKER;v.width=q*4;v.height=q;const g=v.getContext('2d');
  STICKERS[name].forEach((draw,i)=>{const o=document.createElement('canvas');o.width=o.height=q;c=o.getContext('2d');W=H=q;U=1;c.translate(q/2,q/2);c.scale(q*.38,q*.38);c.save();draw();c.restore();
    const rim=document.createElement('canvas');rim.width=rim.height=q;const r=rim.getContext('2d');for(let a=0;a<32;a++)r.drawImage(o,Math.cos(a*TAU/32)*9,Math.sin(a*TAU/32)*9);r.globalCompositeOperation='source-in';r.fillStyle=edge;r.fillRect(0,0,q,q);
    for(let n=0;n<3;n++)g.drawImage(rim,i*q,0);g.drawImage(o,i*q,0)});
  return v.toDataURL('image/webp',.92)}
/** Лента рисунков темы и её точки: {tall, wide, cells, …LIFE}. */
function alive(name){
  const paintAt=(w,h)=>{const v=document.createElement('canvas');v.width=w;v.height=h;paint(v.getContext('2d'),name,w,h);return v};
  const out={};paintAt(1080,2400);out.tall=LIVE;paintAt(1920,1200);out.wide=LIVE;
  // из кучи листьев качается верхний крупный: соседей ближе половины размера пропускаем
  for(const[k,w,h]of[['tall',1080,2400],['wide',1920,1200]]){const l=out[k].toys;if(l)out[k].toys=l.sort((a,b)=>b[2]-a[2]).filter((p,i,a)=>!a.slice(0,i).some(q=>Math.hypot((p[0]-q[0])*w,(p[1]-q[1])*h)<q[2]*.55)).slice(0,36)}
  const strip=[],cell=(w,h,f)=>{const v=document.createElement('canvas');v.width=Math.ceil(w);v.height=Math.ceil(h);f(v.getContext('2d'),v);strip.push(v)};
  if(DROPS[name]){for(const[w,h]of[[1080,2400],[1920,1200]]){TIPS=[];const v=paintAt(w,h);for(const[x,y,a,b]of TIPS)cell(a,b,g=>g.drawImage(v,-x,-y));TIPS=null}
    cell(66,104,g=>{c=g;U=1;c.translate(33,63);c.scale(60,60);drop(DROPS[name])})}
  for(const[w,h,f]of PARTS[name]||[])cell(w,h,(g,v)=>{c=g;W=w;H=h;U=1;c.translate(w/2,h/2);f()});
  if(strip.length){const v=document.createElement('canvas');v.width=strip.reduce((n,q)=>n+q.width+4,0);v.height=Math.max(...strip.map(q=>q.height));let x=0;const g=v.getContext('2d');out.cells=strip.map(q=>{g.drawImage(q,x,0);const r=[x,0,q.width,q.height];x+=q.width+4;return r});out.strip=v.toDataURL('image/webp',.9)}
  for(const k of['tall','wide'])if(!Object.keys(out[k]).length)delete out[k];
  return Object.assign(out,LIFE[name])}
