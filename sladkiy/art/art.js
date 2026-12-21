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
function at(x,y,ang,s,f){c.save();c.translate(x,y);c.rotate(rad(ang));c.scale(s,s);f();c.restore()}
function glow(x,y,r,col,a,op='screen'){c.save();c.globalCompositeOperation=op;c.fillStyle=radg(x,y,r,[[0,hex(col,a)],[.45,hex(col,a*.38)],[1,hex(col,0)]]);c.fillRect(x-r,y-r,2*r,2*r);c.restore()}
function shadow(col,b,dx,dy,f){c.save();c.shadowColor=col;c.shadowBlur=b*U;c.shadowOffsetX=dx*U;c.shadowOffsetY=dy*U;f();c.restore()}
const circle=(x,y,r)=>{c.beginPath();c.arc(x,y,r,0,TAU)};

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
function leaf(col1,col2,vein,w=.36,serr=0,crinkle=false){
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
function drips(base,list,top,mid,edge,shine,sh){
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

// ------------------------------------------------------------ сцены
const wide=()=>W>H;
const SCENES={
space(){bg(['#05071a','#0d0b2c','#1d1145','#2b1650']);
  blur(90,()=>{c.globalCompositeOperation='screen';for(const[x,y,rx,ry,a,col,al]of[[.2,.3,520,150,-32,'#5b3bd0',.42],[.62,.16,460,110,-30,'#20629c',.34],[.55,.5,640,130,-33,'#a43aa8',.26],[.95,.38,420,120,-28,'#c2508c',.24],[.1,.72,420,140,-30,'#2a4fa8',.3]]){c.fillStyle=hex(col,al);c.beginPath();c.ellipse(x*W,y*H,rx*U*(wide()?1.4:1),ry*U,rad(a),0,TAU);c.fill()}});
  seed(5);const n=W*H/4200/U/U;for(let i=0;i<n;i++){const s=Math.pow(rnd(),6)*2.6+.55;c.fillStyle=hex(pick(['#ffffff','#ffffff','#cfd8ff','#ffe2c4','#f3c9ff']),R(.25,.95));circle(rnd()*W,rnd()*H,s*U);c.fill()}
  for(let i=0;i<9;i++){const x=rnd()*W,y=rnd()*H*.8;glow(x,y,26*U,'#cdd6ff',.7);c.fillStyle='#fff';circle(x,y,2.6*U);c.fill()}
  // луна
  {const x=W*(wide()?.13:.2),y=H*.17,r=78*U;glow(x,y,r*2.6,'#8f8cff',.28);c.fillStyle=radg(x,y,r,[[0,'#f6ead9'],[.55,'#cdb9c9'],[1,'#6d5a92']],x-r*.4,y-r*.4);circle(x,y,r);c.fill();c.save();circle(x,y,r);c.clip();for(const[dx,dy,q]of[[-.2,-.1,.2],[.3,.25,.26],[.1,-.5,.13],[-.45,.4,.16],[.45,-.25,.1]]){c.fillStyle=hex('#7d6a96',.4);circle(x+dx*r,y+dy*r,q*r);c.fill();c.fillStyle=hex('#fff3e2',.22);circle(x+dx*r+q*r*.12,y+dy*r+q*r*.14,q*r*.86);c.fill()}c.restore()}
  // карамельная планета с кольцом
  {const x=W*(wide()?.83:.76),y=H*(wide()?.7:.73),r=(wide()?270:285)*U,tilt=-20;glow(x,y,r*2,'#c56bff',.34);
    const ring=(a0,a1)=>{for(const[q,w,col,al]of[[1.42,.05,'#ffd9b0',.55],[1.55,.13,'#f7a7c4',.72],[1.72,.09,'#c99bff',.6],[1.86,.035,'#8fa4ff',.5]]){c.strokeStyle=hex(col,al);c.lineWidth=r*w*.55;c.beginPath();c.ellipse(0,0,r*q,r*q*.27,0,a0,a1);c.stroke()}};
    c.save();c.translate(x,y);c.rotate(rad(tilt));ring(Math.PI,TAU);
    c.save();circle(0,0,r);c.clip();c.fillStyle='#f3a6bd';c.fillRect(-r,-r,2*r,2*r);let yy=-r*1.15;for(const[h,col]of[[.3,'#8f5bd6'],[.16,'#c983e2'],[.2,'#f3a6bd'],[.12,'#ffd6b8'],[.26,'#ef7fa8'],[.13,'#ffd6b8'],[.22,'#c86fcf'],[.16,'#8f5bd6'],[.4,'#5e3bb0']]){c.fillStyle=col;c.beginPath();c.ellipse(0,yy,r*1.3,r*.32,0,0,Math.PI);c.lineTo(-r*1.3,yy+r*2);c.lineTo(r*1.3,yy+r*2);c.closePath();c.fill();yy+=h*r}
    c.fillStyle=radg(0,0,r*1.02,[[0,'rgba(255,240,220,.35)'],[.45,'rgba(60,10,90,0)'],[.8,'rgba(25,5,60,.5)'],[1,'rgba(8,3,30,.86)']],-r*.45,-r*.5);c.fillRect(-r,-r,2*r,2*r);c.restore();
    ring(0,Math.PI);c.restore()}
  {const x=W*(wide()?.62:.9),y=H*(wide()?.2:.3),r=26*U;c.fillStyle=radg(x,y,r,['#9fe3e8','#2f7f9c','#0d2f4f'],x-r*.4,y-r*.4);circle(x,y,r);c.fill()}
},
sunset(){const hz=H*(wide()?.64:.6);c.fillStyle=lin(0,0,0,hz,['#21113a','#43184f','#8b2a55','#d84f4e','#ff8f4e','#ffbf6b']);c.fillRect(0,0,W,hz+2);
  const sx=W*(wide()?.68:.6),sr=(wide()?170:190)*U,sy=hz-sr*.35;glow(sx,sy,sr*4.2,'#ff9a4a',.5);
  c.fillStyle=lin(0,sy-sr,0,sy+sr,['#fff0bd','#ffcf74','#ff8d4b']);circle(sx,sy,sr);c.fill();
  // облака полосами
  seed(12);const bands=[[.16,.2,.5,'#5b2160','#8f3560'],[.75,.13,.6,'#4c1d5a','#7d2d5e'],[.35,.34,.75,'#8a2f5c','#d2565a'],[.9,.42,.55,'#a03a59','#ef7355'],[.12,.52,.5,'#b8434f','#ff9558'],[.62,.6,.42,'#c9504c','#ffa65e'],[.86,.74,.5,'#d2604c','#ffbe72'],[.3,.8,.36,'#d8654d','#ffc679']];
  for(const[x,y,w,d,l]of bands){const cw=w*Math.max(W,900*U),ch=26*U+w*38*U,cx=x*W,cy=y*hz;blur(2.2,()=>{c.fillStyle=lin(0,cy-ch,0,cy+ch*.8,[d,l]);c.beginPath();c.moveTo(cx-cw/2,cy+ch*.35);const n=9;for(let i=0;i<=n;i++){const t=i/n,h=Math.sin(Math.PI*t)*ch*R(.5,1.1);c.quadraticCurveTo(cx-cw/2+cw*(t-.5/n),cy-h*1.15,cx-cw/2+cw*t,cy-h*.75+ch*.2)}c.quadraticCurveTo(cx+cw*.3,cy+ch*.6,cx,cy+ch*.52);c.quadraticCurveTo(cx-cw*.3,cy+ch*.62,cx-cw/2,cy+ch*.35);c.fill()})}
  // море
  c.fillStyle=lin(0,hz,0,H,['#c04c55','#6f2350','#33143f','#170a26']);c.fillRect(0,hz,W,H-hz);
  seed(3);for(let i=0;i<150;i++){const t=Math.pow(rnd(),1.5),y=hz+4*U+t*(H-hz)*.95,sp=(sr*.7+t*sr*1.1),x=sx+(rnd()+rnd()-1)*sp,w=R(24,90)*U*(.5+t*1.4);c.fillStyle=hex(pick(['#ffd08a','#ffab66','#ff8a5a']),R(.18,.75)*(1-t*.72));c.beginPath();c.ellipse(x,y,w,(1.6+t*5)*U,0,0,TAU);c.fill()}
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
  drips((wide()?70:150)*U,L,'#7a4a2f','#5b3320',hex('#2a140a',.75),hex('#ffd9b5',.5),'rgba(0,0,0,.6)');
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
  const sign=(x,y,ang,s,f)=>{K=s*U;at(x*W,y*H,ang,s*U,f);K=1};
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
  drips((wide()?80:170)*U,L,'#f0ab5a','#d17f2e',hex('#97500f',.62),hex('#fff1d6',.82),'rgba(140,72,14,.38)');
},
mint(){bg(['#effcf3','#d9f6e4','#bfecd2'],.5,1);seed(7);
  blur(50,()=>{for(const[x,y,a,s]of[[.15,.45,30,420],[.8,.62,-40,460],[.5,.1,100,380],[.6,.95,-10,400]]){c.globalAlpha=.4;at(x*W,y*H,a,s*U,()=>leaf('#8fdcbd','#5fc39d','rgba(0,0,0,0)',.38))}});
  const sprig=(x,y,ang,s)=>{const g=[['#8fe3a6','#36a566'],['#a4ebb4','#47b574'],['#7bd796','#2a9458']];c.save();c.translate(x*W,y*H);c.rotate(rad(ang));c.scale(s*U,s*U);
    c.strokeStyle=lin(0,.6,0,-1.5,['#3f9c63','#7fd79a']);c.lineWidth=.045;c.lineCap='round';c.beginPath();c.moveTo(0,1.6);c.quadraticCurveTo(.06,.3,0,-1.1);c.stroke();
    const row=[[.92,1.22,84],[.12,1.08,68],[-.52,.8,50]];row.forEach(([y,l,a],i)=>{for(const d of[-1,1]){const[p,q]=g[(i+(d>0))%3];c.save();c.shadowColor='rgba(20,96,70,.34)';c.shadowBlur=30*U;c.shadowOffsetY=14*U;c.translate(.01*d,y);c.rotate(rad(d*a+R(-5,5)));c.scale(l,l);leafPath(.43,8);c.fillStyle=q;c.fill();c.shadowColor='transparent';leaf(p,q,hex('#efffee',.5),.43,8,true);c.restore()}});
    for(const[a,l]of[[-26,.52],[26,.52],[0,.5]]){c.save();c.translate(0,-1);c.rotate(rad(a));c.scale(l,l);leaf('#c4f5cb','#6dd08e',hex('#ffffff',.5),.42,7,true);c.restore()}c.restore()};
  if(wide()){sprig(.06,.93,34,230);sprig(.95,.1,-148,220);sprig(.93,.97,-32,190);sprig(.09,.04,150,170)}
  else{sprig(.1,.9,30,265);sprig(.94,.12,-148,255);sprig(.98,.62,-62,190);sprig(.02,.38,98,165)}
  // капли росы
  for(let i=0;i<(wide()?26:28);i++){const x=rnd()*W,y=rnd()*H,r=R(5,17)*U;c.save();c.shadowColor='rgba(25,110,82,.3)';c.shadowBlur=9*U;c.shadowOffsetY=5*U;c.fillStyle=lin(x-r,y-r,x+r,y+r,['rgba(150,220,192,.9)','rgba(240,255,249,.95)']);circle(x,y,r);c.fill();c.restore();c.fillStyle='rgba(255,255,255,.95)';c.beginPath();c.ellipse(x-r*.35,y-r*.4,r*.26,r*.17,-.7,0,TAU);c.fill()}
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
function paint(ctx,name,w,h){c=ctx;W=w;H=h;U=Math.min(w,h)/1080;seed(1);c.save();SCENES[name]();c.restore()}
