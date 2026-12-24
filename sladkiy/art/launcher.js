// Иконка приложения под тему: конфета SladkiyGram из материала темы на её рисунке. Подключается после pets.js.
// Два слоя адаптивной иконки Android по 108 dp: видна только середина (72 dp), края нужны для сдвига при касании.
/** Окно рисунка для фона: середина по ширине и высоте, доля стороны. */
const VIEW={autumn:[.5,.31,.62],caramel:[.5,.5,1],peach:[.5,.5,1],space:[.56,.56,.88],cotton:[.5,.5,1],jungle:[.5,.5,1],park:[.5,.48,.95],strawberry:[.5,.5,1],candy:[.5,.5,1]};
SHAPE.launcher=()=>{c.save();c.rotate(rad(-27));for(const d of[-1,1])P0(()=>{c.moveTo(d*.42,-.12);c.lineTo(d*.9,-.42);c.quadraticCurveTo(d*.99,-.46,d*1.02,-.35);c.quadraticCurveTo(d*1.12,0,d*1.02,.35);c.quadraticCurveTo(d*.99,.46,d*.9,.42);c.lineTo(d*.42,.12);c.closePath()}),FILL();CUT(()=>dot(0,0,.63));dot(0,0,.57);c.restore()};
let BARE=false; // без мелочи в углу: там у конфеты хвостик
function candyFace(theme,size){const s=size*2;Q=s;U=1;W=H=Q;DEEP=9;K=.252;BARE=true;MASK=fresh(()=>{c.fillStyle=c.strokeStyle='#ffffff';SHAPE.launcher()});const v=fresh(()=>SKIN[theme]());BARE=false;DEEP=0;
  const rim=theme==='pixel'?grow(v,.12):grow(MASK,.088),o=document.createElement('canvas');o.width=o.height=s;const k=c;c=o.getContext('2d');
  c.save();c.filter=`blur(${s*.014}px)`;c.globalAlpha=.42;c.drawImage(tint(rim,'#12081c'),0,s*.012);c.restore();
  c.drawImage(tint(rim,'#ffffff'),0,0);c.drawImage(v,0,0);c=k;K=.41;return shrink(o,size)}
function candyBack(theme,size){const s=size*3,v=document.createElement('canvas');v.width=v.height=s;paint(v.getContext('2d'),theme,s,s);
  const[x,y,k]=VIEW[theme]||[.5,.5,.8],o=document.createElement('canvas');o.width=o.height=size;const g=o.getContext('2d');g.imageSmoothingQuality='high';g.filter=`blur(${size*.004}px)`;const m=size*.02;
  g.drawImage(v,(x-k/2)*s,(y-k/2)*s,k*s,k*s,-m,-m,size+2*m,size+2*m);return o}
/** bg и fg — слои, ic — готовая картинка для Android 7, где слоёв ещё нет. */
function launcher(theme,size){const b=candyBack(theme,size),f=candyFace(theme,size),o=document.createElement('canvas');o.width=o.height=144;const g=o.getContext('2d');g.imageSmoothingQuality='high';g.beginPath();g.roundRect(6,6,132,132,34);g.clip();for(const q of[b,f])g.drawImage(q,size/6,size/6,size*2/3,size*2/3,0,0,144,144);
  return{bg:b.toDataURL('image/webp',.86),fg:f.toDataURL('image/webp',.92),ic:o.toDataURL('image/webp',.9)}}
