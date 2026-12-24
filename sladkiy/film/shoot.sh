#!/bin/bash
# готовит файлы для чатов и запускает съёмку: SCENES — какие сцены снимать
P=com.spirtiii.sladkiygram.web; F=/sdcard/Android/data/$P/files/film
adb shell cmd locale set-app-locales $P --locales ru-RU
adb push sladkiy/film/demo.dex /data/local/tmp/demo.dex; adb shell chmod 644 /data/local/tmp/demo.dex
adb shell "nohup /data/local/tmp/fs -D >/dev/null 2>&1 &"
ffmpeg -v error -y -f lavfi -i anullsrc=r=48000:cl=mono -t 14 -c:a libopus voice.ogg
curl -s -A Mozilla/5.0 -o song0.mp3 https://assets.mixkit.co/music/781/781.mp3; printf ';FFMETADATA1\nlyrics=[00:00.50]Город гаснет за окном\\\n[00:05.00]Мы опять идём пешком\\\n[00:10.00]Подожди меня чуть-чуть\\\n[00:15.00]Я узнаю этот путь\\\n[00:20.00]Фонари горят не зря\\\n[00:25.00]Здесь начнётся с нас заря\\\n[00:30.00]Подожди меня чуть-чуть\\\n[00:35.00]Нам осталось лишь шагнуть\\\n[00:41.00]И пока играет свет\\\n[00:47.00]Лучше города нет\n' > m.txt; ffmpeg -v error -y -i song0.mp3 -i m.txt -map 0:a -map_metadata 1 -c copy song.mp3; ffprobe -v error -show_entries format_tags song.mp3; ls -la song.mp3 voice.ogg
adb shell mkdir -p $F; adb push voice.ogg $F/; adb push song.mp3 $F/; adb push sladkiy/film/photos $F/ph; adb shell chmod -R 777 /sdcard/Android/data/$P/files
[[ $GROUP == camera* ]] && { nohup python3 -u sladkiy/film/faces.py face.task > out/faces.log 2>&1 & for i in $(seq 40); do grep -q готов out/faces.log && break; sleep 1; done; adb reverse tcp:9777 tcp:9777; tail -3 out/faces.log; grep -q готов out/faces.log || exit 1; }
timeout 2100 python3 -u sladkiy/film/shoot.py $GROUP; R=$?
adb pull $F out/parts >/dev/null; rm -rf out/parts/song.mp3 out/parts/ph; adb logcat -d | grep -E "AndroidRuntime|FATAL|SladkiyG|sgfilm|DEBUG  " | tail -400 > out/crash.txt; adb logcat -d | tail -6000 > out/log.txt; exit $R
