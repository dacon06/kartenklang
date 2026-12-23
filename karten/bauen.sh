#!/bin/bash
# Aufruf im Projektordner: bash karten/bauen.sh <Name ohne .pdf> [Nr,Nr,...]
export MSYS2_ARG_CONV_EXCL='*'
J="/c/Program Files/Android/Android Studio/jbr/bin"; Z="C:/Program Files/Android/Android Studio/plugins/android/lib/core-3.5.0.jar"
W=$(pwd -W); B=karten/build; mkdir -p $B
"$J/javac" -encoding UTF-8 -cp "$Z" -d $B karten/Karten.java karten/Pruefen.java || exit 1
"$J/java" -Dfile.encoding=UTF-8 -cp "$B;$Z" Karten Songliste.csv "$B/$1.html" $2 || exit 1
"/c/Program Files (x86)/Microsoft/Edge/Application/msedge.exe" --headless --disable-gpu --user-data-dir="$W/$B/edge" --no-pdf-header-footer --print-to-pdf="$W/$1.pdf" "file:///$W/$B/$1.html" 2>/dev/null
pdfinfo "$1.pdf" | grep -E 'Pages|Page size'
rm -f $B/$1-*.png; pdftoppm -r 150 -png "$1.pdf" "$B/$1"
"$J/java" -cp "$B;$Z" Pruefen 150 $B/$1-*.png
