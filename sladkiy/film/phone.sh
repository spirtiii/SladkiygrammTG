#!/bin/bash
# Поднимает виртуальный Android 14, ставит выпущенный APK и frida (через неё чаты попадают в приложение)
set -x
export ANDROID_AVD_HOME=$HOME/.android/avd; mkdir -p out $ANDROID_AVD_HOME
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm.rules
sudo udevadm control --reload-rules; sudo udevadm trigger --name-match=kvm; ls -la /dev/kvm; nproc; free -g | head -2
SDK=$ANDROID_HOME; M=$SDK/cmdline-tools/latest/bin; I='system-images;android-34;google_apis;x86_64'
(yes | $M/sdkmanager --licenses >/dev/null 2>&1; $M/sdkmanager emulator platform-tools "$I" >/dev/null) & A=$!
(curl -sL -o frida.xz https://github.com/frida/frida/releases/download/16.7.19/frida-server-16.7.19-android-x86_64.xz; xz -d frida.xz; pip install -q frida==16.7.19 frida-tools==13.7.1 numpy pillow) & B=$!
(curl -sL -o app.apk https://github.com/spirtiii/SladkiygrammTG/releases/latest/download/SladkiyGram.apk; ls -la app.apk) & C=$!
(sudo apt-get update -qq; sudo apt-get install -y -qq ffmpeg >apt.log 2>&1; [[ $GROUP == camera* ]] || exit 0; sudo apt-get install -y -qq "linux-headers-$(uname -r)" v4l2loopback-dkms v4l-utils >>apt.log 2>&1; tail -3 apt.log; find /lib/modules/$(uname -r) -name "videodev*" -o -name "v4l2loop*" | head; sudo modprobe v4l2loopback video_nr=0 card_label=Doll exclusive_caps=1 max_buffers=2; sudo udevadm settle; ls -la /dev/video*) & D=$!
[[ $GROUP == camera* ]] && (pip install -q mediapipe; sudo apt-get install -y -qq libgles2 libegl1 >/dev/null 2>&1; curl -sL -o face.task https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task; ls -la face.task) & E=$!
wait $A $B $C $D $E
echo no | $M/avdmanager create avd -n p -k "$I" -d pixel_6 --force
cat >> ~/.android/avd/p.avd/config.ini <<X
hw.lcd.width=${W:-1080}
hw.lcd.height=${H:-2160}
hw.lcd.density=${DPI:-420}
hw.ramSize=6144
hw.cpu.ncore=4
hw.keyboard=yes
hw.gpu.enabled=yes
hw.gpu.mode=swiftshader_indirect
disk.dataPartition.size=6G
showDeviceFrame=no
X
if [ -e /dev/video0 ]; then
  for i in $(seq 20); do sudo chmod 666 /dev/video0; sleep 1; [ -r /dev/video0 ] && [ -w /dev/video0 ] && break; done; ls -la /dev/video0
  [ $GROUP = camera-hd ] && Z='1280 960' || Z='640 480'; nohup python3 sladkiy/film/feed.py $Z 6 >cam.log 2>&1 &
  sleep 6; cat cam.log; pgrep -f feed.py || { echo 'КАМЕРА НЕ ПОШЛА'; exit 1; }; timeout 20 $SDK/emulator/emulator -webcam-list; CAM="-camera-front webcam0"
fi
# звук ведём мимо виртуальной звуковой карты: на ней телефон перезагружается, как только что-то заиграет
MUTE='-append-userspace-opt androidboot.audio.tinyalsa.ignore_output=true -append-userspace-opt androidboot.audio.tinyalsa.simulate_input=true'
phone() { nohup $SDK/emulator/emulator -avd p -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect $CAM "$@" > out/emulator.log 2>&1 & }
phone $MUTE; sleep 4; pgrep -f qemu-system >/dev/null || { cat out/emulator.log; phone; }
export PATH=$PATH:$SDK/platform-tools; echo "$SDK/platform-tools" >> $GITHUB_PATH
sleep 3; head -20 out/emulator.log; timeout 120 adb wait-for-device || { cat out/emulator.log; exit 1; }; for i in $(seq 150); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 2; done; date
adb root; sleep 3; adb wait-for-device; adb shell getprop ro.product.cpu.abilist; adb shell wm size; adb shell getprop ro.debuggable; adb shell getprop | grep -i tinyalsa
adb install -g app.apk; adb push frida-server* /data/local/tmp/fs || adb push frida /data/local/tmp/fs; adb shell chmod 755 /data/local/tmp/fs
adb shell settings put global hide_error_dialogs 1; adb shell settings put secure anr_show_background 0; adb shell settings put global window_animation_scale 1; adb shell settings put system screen_off_timeout 1800000; adb shell svc power stayon true
adb shell settings put secure immersive_mode_confirmations confirmed; adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural
# сеть выключит shoot.py, когда приложение скачает русский язык
