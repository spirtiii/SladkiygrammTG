#!/bin/bash
set -x
P=com.spirtiii.sladkiygram.web
adb shell pm list packages | grep -i sladk
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 >/dev/null; sleep 12
adb exec-out screencap -p > out/a1.png; adb shell pidof $P
adb shell "nohup /data/local/tmp/fs -D >/dev/null 2>&1 &"; sleep 2
cat > t.py <<'X'
import frida,sys,time
d=frida.get_usb_device(10); pid=[p for p in d.enumerate_processes() if 'ladki' in p.name]; print(pid)
s=d.attach(pid[0].pid); sc=s.create_script("""
Java.perform(()=>{ try{ const U=Java.use('org.telegram.messenger.UserConfig'); console.log('selected',U.selectedAccount.value);
 const C=Java.use('org.telegram.messenger.SladkiyVpn'); console.log('vpn state',C.state()); console.log('ART ok') }catch(e){console.log('ERR '+e)} });
"""); sc.on('message',lambda m,_:print(m)); sc.load(); time.sleep(3)
X
python3 t.py; adb shell pidof $P
adb shell screenrecord --bit-rate 20000000 --time-limit 8 /sdcard/r.mp4 & sleep 1; for i in 1 2 3 4; do adb shell input swipe 900 1200 100 1200 300; sleep 1; done; wait $!
adb pull /sdcard/r.mp4 out/; ffprobe -v error -select_streams v -show_entries stream=width,height,avg_frame_rate,nb_frames,duration -of default=nw=1 out/r.mp4
adb exec-out screencap -p > out/a2.png; adb shell dumpsys gfxinfo $P | head -30; adb logcat -d | tail -4000 > out/log.txt; adb shell dumpsys media.camera | grep -iE "camera id|facing|Device [0-9]" | head
