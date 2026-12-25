"""Пульт съёмки: запускает приложение, кладёт в него придуманные чаты (demo.dex) и пишет экран."""
import frida, os, re, subprocess, threading, time

P = 'com.spirtiii.sladkiygram.web'
OUT = os.path.abspath('out')
JS = r"""
let ONLINE=true; const CAMERA=%CAMERA%;
// Время внутри приложения можно замедлить: виртуальный телефон рисует медленно, а ускоренная потом запись получается плавной
const st=Memory.alloc(8*40), org=Memory.alloc(16);
const cm=new CModule(`
#include <stdint.h>
typedef struct { long s; long n; } ts; typedef struct { long s; long u; } tv;
extern int64_t st[]; extern void * org[];
static int64_t slow(int64_t t,int i){ int64_t k=st[0]; if(k<=0) return t; return st[8+i*2]+(t-st[9+i*2])/k; }
int my_clock(int id, ts * t){ int r=((int(*)(int,ts*))org[0])(id,t); if(r==0 && (id<2||(id>3&&id<8))){ int64_t v=slow(t->s*1000000000LL+t->n,id); t->s=v/1000000000LL; t->n=v%1000000000LL; } return r; }
int my_day(tv * t, void * z){ int r=((int(*)(tv*,void*))org[1])(t,z); if(r==0&&t){ int64_t v=slow(t->s*1000000000LL+t->u*1000LL,0); t->s=v/1000000000LL; t->u=(v%1000000000LL)/1000; } return r; }
void speed(int64_t k){ int i; ts t; int64_t raw[8], cur[8]; for(i=0;i<8;i++){ if(i==2||i==3) continue; ((int(*)(int,ts*))org[0])(i,&t); raw[i]=t.s*1000000000LL+t.n; cur[i]=slow(raw[i],i); } for(i=0;i<8;i++){ st[8+i*2]=cur[i]; st[9+i*2]=raw[i]; } st[0]=k; }
`,{st,org});
const C=Module.getExportByName('libc.so','clock_gettime'), G=Module.getExportByName('libc.so','gettimeofday'); let hooked=false;
const speed=new NativeFunction(cm.speed,'void',['int64']);
function pace(k){ if(!hooked){ hooked=true; st.writeS64(0); org.writePointer(Interceptor.replaceFast(C,cm.my_clock)); org.add(8).writePointer(Interceptor.replaceFast(G,cm.my_day)); } speed(k); return 'x'+k }
const ready=new Promise(ok=>Java.perform(()=>{
  Java.openClassFile('/data/local/tmp/demo.dex').load();
  const CM=Java.use('org.telegram.tgnet.ConnectionsManager'); CM.getConnectionState.implementation=function(){return ONLINE?3:this.getConnectionState()};
  const AL=Java.use('org.telegram.messenger.ApplicationLoader'); AL.isNetworkOnline.implementation=function(){return true};
  // Звук роняет виртуальный телефон целиком, поэтому на съёмке приложение играет молча, а место в песне идёт по его часам
  const Demo=Java.use('sgfilm.Demo'), VP=Java.use('org.telegram.ui.Components.VideoPlayer'), RUN='java.lang.Runnable';
  VP.play.implementation=function(){ Demo.tape(this,true) }; VP.pause.implementation=function(){ Demo.tape(this,false) }; VP.setPlayWhenReady.implementation=function(z){ Demo.tape(this,z) };
  VP.getCurrentPosition.implementation=function(){ return Demo.where(this) }; VP.isPlaying.implementation=function(){ return Demo.going(this) };
  VP.seekTo.overload('long','boolean',RUN).implementation=function(ms,f,r){ Demo.rewind(this,ms); this.seekTo(ms,f,r) };
  Java.use('android.media.AudioTrack').play.implementation=function(){}; Java.use('android.media.MediaPlayer').start.overload().implementation=function(){};
  const Cap=Java.use('org.telegram.messenger.SladkiyCaptions'), Live=Java.use('org.telegram.ui.Dictation.LiveCaptions'); Cap.available.implementation=function(){ return true }; Live.start.implementation=function(){};
  Java.use('android.media.SoundPool').play.implementation=function(){ return 0 };
  const Win=Java.use('android.view.Window'); Win.setFlags.implementation=function(f,m){ return this.setFlags(f&~0x2000,m) }; Win.setAttributes.implementation=function(a){ a.flags.value=a.flags.value&~0x2000; return this.setAttributes(a) };
  Java.use('org.telegram.messenger.MediaController').shouldUseAudioRecorderV2.implementation=function(){ return false };
  if(!CAMERA){ const AR=Java.use('android.media.AudioRecord'); AR.startRecording.overload().implementation=function(){}; AR.read.overload('java.nio.ByteBuffer','int').implementation=function(b,n){ return Demo.hear(b,n,this.getSampleRate()) } }
  if(CAMERA){ // запись кружка ждёт первый кадр 2 секунды: без видеокарты с маской это дольше, поэтому на съёмке не торопим
    const R='org.telegram.utils.recorder.round.RoundVideo', X=Java.use('java.lang.Exception'), say=(a,b)=>send(a+' '+b); let logs=0;
    const D=Java.use(R+'Diagnostics'); D.log.implementation=function(m){ if(logs++<60) say('кружок',m); return this.log(m) }; D.error.implementation=function(m,e){ say('кружок ОШИБКА '+m,e); return this.error(m,e) };
    const C=Java.use(R+'CameraController'); C.onFirstFrameTimeout.implementation=function(){ say('кружок','не торопим') }; C.reportError.implementation=function(e){ say('камера',e) };
    const G=Java.use(R+'GlProcessor'); G.reportError.implementation=function(e){ say('рисование',e) };
    const Dm=Java.use('sgfilm.Demo'), O=Java.use('org.telegram.messenger.SladkiyCamera$GlOverlay'), E=Java.use('org.telegram.messenger.SladkiyMaskEngine'), B=Java.use(R+'Session$Builder');
    O.copyFrame.implementation=function(w,h){ return Dm.copy(this,w,h) };
    E.render.implementation=function(i,t,w,h,time,to){ this.render(i,t,w,h,time,to); if(to===0) Dm.after(this,w,h) };
    let own=0; E.mesh.implementation=function(b){ if(own<3){ own++; const t=Date.now(); try{ const l=this.mesh(b); say('ML Kit','лиц '+l.size()+' за '+(Date.now()-t)+' мс') }catch(e){ say('ML Kit',e) } } const l=Dm.mesh(b); return Dm.line.value===null?this.mesh(b):l };
    B.build.implementation=function(){ this.maximumDurationMs.value=int64(3600000); return this.build() };
    const V=Java.use(R+'CodecRecorder'); V.reportError.implementation=function(e){ say('кодек',e) };
  }
  ok();
}));
rpc.exports={ pace, run:(c,a)=>ready.then(()=>new Promise(ok=>Java.perform(()=>{ const D=Java.use('sgfilm.Demo'); Java.scheduleOnMainThread(()=>{ let r; try{ r=D.run(c,a) }catch(e){ r='СБОЙ '+e } ok(r) }) }))) };
"""

def sh(c, **k):
    r = subprocess.run(c, shell=True, capture_output=True, text=True, **k); return (r.stdout + r.stderr).strip()

def adb(c): return sh('adb shell ' + "'" + c.replace("'", "'\\''") + "'")

class Phone:
    def __init__(self): self.s = None; self.stuck = False
    def alive(self): return subprocess.run(['adb', 'get-state'], capture_output=True, text=True).stdout.strip() == 'device' and adb('getprop sys.boot_completed') == '1' and 'uid=0' in adb('id') and bool(adb('pidof fs'))
    def revive(self):
        """Телефон сам перезагрузился: ждём его и снова ставим frida."""
        print('ТЕЛЕФОН ПЕРЕЗАГРУЗИЛСЯ', flush=True); sh('timeout 90 adb wait-for-device')
        if subprocess.run(['adb', 'get-state'], capture_output=True, text=True).stdout.strip() != 'device': raise SystemExit('телефон не вернулся')
        for _ in range(60):
            if adb('getprop sys.boot_completed') == '1': break
            time.sleep(2)
        sh('adb root'); time.sleep(4); sh('timeout 30 adb wait-for-device'); sh('adb shell "nohup /data/local/tmp/fs -D >/dev/null 2>&1 &"'); time.sleep(3); adb('input keyevent 82'); adb('cmd connectivity airplane-mode enable'); clean_bar()
    def start(self, wait=9):
        for go in range(4):
            if not self.alive(): self.revive()
            try:
                self.k = 1; adb(f'am force-stop {P}'); time.sleep(1); adb(f'monkey -p {P} -c android.intent.category.LAUNCHER 1'); time.sleep(wait)
                if P not in adb('dumpsys activity activities | grep -m1 topResumedActivity'): print('НЕ НА ЭКРАНЕ', adb('dumpsys activity activities | grep -m1 topResumedActivity'), flush=True); adb(f'monkey -p {P} -c android.intent.category.LAUNCHER 1'); time.sleep(5)
                self.attach(); self.stuck = False
                if self.do('stack', quiet=True) != 'НЕ ОТВЕТИЛО' and not self.broken: return True
            except Exception as e: print('НЕ ЗАПУСТИЛОСЬ', e, flush=True)
        raise SystemExit('приложение не запускается')
    def spawn(self):
        """Запуск с нуля: время замедляем до первой строчки приложения, чтобы попала заставка."""
        adb(f'am force-stop {P}'); d = frida.get_usb_device(10); self.pid = d.spawn(P); self.attach(self.pid); return d
    def gone(self, why, crash=None): print('ОТКЛЮЧИЛОСЬ', why, crash and crash.report, flush=True)
    def said(self, m, _):
        print('js', m, flush=True)
        if m.get('type') == 'error': self.broken = True
    def attach(self, pid=0):
        pid = pid or int(adb(f'pidof {P}').split()[0]); self.s = frida.get_usb_device(10).attach(pid); self.s.on('detached', self.gone); self.broken = False
        self.sc = self.s.create_script(JS.replace('%CAMERA%', 'true' if os.environ.get('GROUP', '').startswith('camera') else 'false')); self.sc.on('message', self.said); self.sc.load(); self.api = self.sc.exports_sync
    def do(self, cmd, arg='', quiet=False, wait=25):
        box = []; t = threading.Thread(target=lambda: box.append(self._run(cmd, arg)), daemon=True); t.start(); t.join(wait); r = box[0] if box else 'НЕ ОТВЕТИЛО'
        if r == 'НЕ ОТВЕТИЛО': # что делает главный поток: без этого зависание не понять
            self.stuck = True; pid = adb(f'pidof {P}').split(); print('ГЛАВНЫЙ ПОТОК', pid and sh(f"adb shell timeout 15 debuggerd -j {pid[0]} | grep -A 28 '^\"main\"'"), flush=True)
        if not quiet: print(f'> {cmd} {str(arg)[:70]} = {str(r)[:900]}', flush=True)
        return r
    def _run(self, cmd, arg):
        try: return self.api.run(cmd, str(arg))
        except Exception as e: return f'СБОЙ {e}'
    def shot(self, name): sh(f'adb exec-out screencap -p > {OUT}/{name}.png'); print('снимок', name, flush=True)
    def tap(self, x, y): adb(f'input tap {int(x)} {int(y)}')
    def swipe(self, x1, y1, x2, y2, ms=300): adb(f'input swipe {int(x1)} {int(y1)} {int(x2)} {int(y2)} {ms}')
    def press(self, text, n=0, hold=0):
        l = [x for x in self.do('find', text, True).split('\n') if x]
        if len(l) <= n: print('НЕ НАШЁЛ', text, flush=True); return False
        x, y, w, h = map(int, l[n].split(' ')[0].split(',')); cx, cy = x + w / 2, y + h / 2
        self.swipe(cx, cy, cx, cy, hold) if hold else self.tap(cx, cy); return True
    def pace(self, k): return self.api.pace(k)
    def rec(self, name, sec, acts=None, k=10, real=False):
        """Пишет экран sec секунд времени приложения, а acts — [(когда, что сделать)] — происходят во время записи. k — во сколько раз замедлить; real — часы не трогать, медленно всё идёт и так."""
        if not real and getattr(self, 'k', 1) != k: self.pace(k); self.k = k
        p = subprocess.Popen(['adb', 'shell', f'screenrecord --bit-rate 24000000 --time-limit {int(sec * k + 2)} /sdcard/{name}.mp4']); time.sleep(.7); t = time.time()
        for when, act in acts or []:
            time.sleep(max(0, when * k - (time.time() - t)))
            try: act()
            except Exception as e: print('СБОЙ', name, e, flush=True)
        try: p.wait(sec * k + 45)
        except subprocess.TimeoutExpired: p.kill(); self.stuck = True; print('ЗАПИСЬ ЗАВИСЛА', name, flush=True); return
        if not real: self.pace(0); self.k = 1; time.sleep(1.5)
        sh(f'adb pull /sdcard/{name}.mp4 {OUT}/{name}-x{k}.mp4; adb shell rm /sdcard/{name}.mp4')
        print('запись', name, sh(f'ffprobe -v error -count_packets -select_streams v -show_entries stream=nb_read_packets,duration,width,height -of csv=p=0 {OUT}/{name}-x{k}.mp4'), flush=True)

    def snaps(self, name, sec, acts=None, k=24):
        """То же, что rec, но кадрами: на экране планшета запись видео роняет телефон."""
        import numpy as np; from PIL import Image
        self.pace(k); self.k = k; t = time.time(); d = f'{OUT}/{name}-frames'; os.makedirs(d, exist_ok=True); todo = sorted(acts or [], key=lambda a: a[0]); got = []
        while time.time() - t < sec * k:
            while todo and time.time() - t > todo[0][0] * k: todo.pop(0)[1]()
            at = time.time() - t; raw = subprocess.run(['adb', 'exec-out', 'screencap'], capture_output=True).stdout; w, h = np.frombuffer(raw[:8], '<u4') if len(raw) > 16 else (0, 0)
            if w: got.append((at, raw[16:16 + int(w) * int(h) * 4], int(w), int(h)))
            if len(got) >= 12: self.save(d, got)
        self.pace(0); self.k = 1; self.save(d, got); l = sorted(os.listdir(d)); ts = [float(x[:-4]) for x in l]
        with open(f'{d}.txt', 'w') as f:
            for x, a, b in zip(l, ts, ts[1:] + [ts[-1] + .5]): f.write(f"file '{d}/{x}'\nduration {b - a:.4f}\n")
        sh(f'ffmpeg -v error -y -f concat -safe 0 -i {d}.txt -fps_mode vfr -c:v libx264 -crf 12 -preset fast -pix_fmt yuv420p {OUT}/{name}-x{k}.mp4; rm -r {d} {d}.txt'); print('кадры', name, len(l), flush=True); time.sleep(1.5)
    def save(self, d, got):
        import numpy as np; from PIL import Image
        for at, raw, w, h in got: Image.fromarray(np.frombuffer(raw, 'u1').reshape(h, w, 4)[..., :3]).save(f'{d}/{at:09.4f}.jpg', quality=95)
        got.clear()

def clean_bar():
    adb('settings put global sysui_demo_allowed 1'); adb('settings put system time_12_24 24')
    for c in ('enter', 'clock -e hhmm ' + adb('date +%H%M'), 'battery -e level 100 -e plugged false', 'network -e wifi show -e level 4 -e fully true', 'network -e mobile hide', 'notifications -e visible false'): adb('am broadcast -a com.android.systemui.demo -e command ' + c)
