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
  if(CAMERA){ // запись кружка ждёт первый кадр 2 секунды: без видеокарты с маской это дольше, поэтому на съёмке не торопим
    const R='org.telegram.utils.recorder.round.RoundVideo', X=Java.use('java.lang.Exception'), say=(a,b)=>send(a+' '+b); let logs=0;
    const D=Java.use(R+'Diagnostics'); D.log.implementation=function(m){ if(logs++<60) say('кружок',m); return this.log(m) }; D.error.implementation=function(m,e){ say('кружок ОШИБКА '+m,e); return this.error(m,e) };
    const C=Java.use(R+'CameraController'); C.onFirstFrameTimeout.implementation=function(){ say('кружок','не торопим') }; C.reportError.implementation=function(e){ say('камера',e) };
    const G=Java.use(R+'GlProcessor'); G.reportError.implementation=function(e){ say('рисование',e) };
    const Dm=Java.use('sgfilm.Demo'), O=Java.use('org.telegram.messenger.SladkiyCamera$GlOverlay'), E=Java.use('org.telegram.messenger.SladkiyMaskEngine'), B=Java.use(R+'Session$Builder');
    O.copyFrame.implementation=function(w,h){ return Dm.copy(this,w,h) };
    E.render.implementation=function(i,t,w,h,time,to){ this.render(i,t,w,h,time,to); if(to===0) Dm.after(this,w,h) };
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
        p.wait()
        if not real: self.pace(0); self.k = 1; time.sleep(1.5)
        sh(f'adb pull /sdcard/{name}.mp4 {OUT}/{name}-x{k}.mp4; adb shell rm /sdcard/{name}.mp4')
        print('запись', name, sh(f'ffprobe -v error -count_packets -select_streams v -show_entries stream=nb_read_packets,duration,width,height -of csv=p=0 {OUT}/{name}-x{k}.mp4'), flush=True)

def clean_bar():
    adb('settings put global sysui_demo_allowed 1'); adb('settings put system time_12_24 24')
    for c in ('enter', 'clock -e hhmm ' + adb('date +%H%M'), 'battery -e level 100 -e plugged false', 'network -e wifi show -e level 4 -e fully true', 'network -e mobile hide', 'notifications -e visible false'): adb('am broadcast -a com.android.systemui.demo -e command ' + c)
