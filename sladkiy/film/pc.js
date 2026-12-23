const {chromium}=require('playwright-core'),c=require('./chats.js'),{spawn,execFileSync}=require('child_process');
const wait=ms=>new Promise(r=>setTimeout(r,ms));const shot=n=>execFileSync('ffmpeg',['-v','error','-y','-f','gdigrab','-draw_mouse','0','-i','desktop','-frames:v','1',`out/${n}.png`]);
(async()=>{let b;for(let i=0;i<40&&!b;i++){try{b=await chromium.connectOverCDP('http://127.0.0.1:9222')}catch{await wait(1000)}}
 const p=b.contexts()[0].pages()[0];console.log(p.url());shot('pc0');
 // сервер Telegram в съёмке не нужен
 await p.routeWebSocket(/./,()=>{}).catch(e=>console.log('ws',e.message));
 const k=5;await c.before(p,{theme:'tokyo',cfg:{home:1},slow:k});await p.reload();await wait(6000);await c.fill(p);await p.evaluate(()=>getActions().openChat({id:'2'}));await wait(4000);console.log(await p.evaluate(()=>[innerWidth,innerHeight,devicePixelRatio,document.querySelectorAll('.Chat').length]));shot('pc1');
 const s=await p.context().newCDPSession(p);await s.send('Animation.enable');await s.send('Animation.setPlaybackRate',{playbackRate:1/k});await p.evaluate(k=>window.__pace(k),k);
 const f=spawn('ffmpeg',['-v','error','-y','-f','gdigrab','-framerate','15','-draw_mouse','0','-t','16','-i','desktop','-c:v','libx264','-preset','ultrafast','-crf','12','-pix_fmt','yuv420p','out/pc.mp4'],{stdio:'inherit'});
 await wait(2500);await c.msg(p,300,false,'У меня теперь Токио за окном');await wait(4000);await c.msg(p,301,true,'И на компьютере тоже?');await wait(4000);await c.msg(p,302,false,'Конечно');await new Promise(r=>f.on('close',r));shot('pc2');process.exit(0)})().catch(e=>{console.log('СБОЙ',e.message);try{shot('pcfail')}catch{}process.exit(1)});
