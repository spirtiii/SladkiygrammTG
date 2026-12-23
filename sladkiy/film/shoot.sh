#!/bin/bash
# готовит файлы для чатов и запускает съёмку: SCENES — какие сцены снимать
P=com.spirtiii.sladkiygram.web; F=/sdcard/Android/data/$P/files/film
adb shell cmd locale set-app-locales $P --locales ru-RU
adb push sladkiy/film/demo.dex /data/local/tmp/demo.dex; adb shell chmod 644 /data/local/tmp/demo.dex
adb shell "nohup /data/local/tmp/fs -D >/dev/null 2>&1 &"
ffmpeg -v error -y -f lavfi -i anullsrc=r=48000:cl=mono -t 14 -c:a libopus voice.ogg
curl -s -A Mozilla/5.0 -o song0.mp3 https://assets.mixkit.co/music/781/781.mp3; ffmpeg -v error -y -i song0.mp3 -map 0:a -c copy song.mp3; ls -la song.mp3 voice.ogg
adb shell mkdir -p $F; adb push voice.ogg $F/; adb push song.mp3 $F/; adb shell chmod -R 777 /sdcard/Android/data/$P/files
timeout 2400 python3 -u sladkiy/film/shoot.py; R=$?
adb pull $F out/parts >/dev/null; rm -f out/parts/song.mp3; adb logcat -d | grep -E "AndroidRuntime|FATAL|SladkiyG|sgfilm|DEBUG  " | tail -400 > out/crash.txt; adb logcat -d | tail -6000 > out/log.txt; exit $R
