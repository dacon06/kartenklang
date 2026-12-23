#!/bin/bash
# Baut und signiert die APK ohne Gradle. Aufruf im Projektordner: bash app/bauen.sh <Version, z. B. 1.0> <Versionsnummer, z. B. 1>
set -e
[ -d sdk/tools ] || { echo "Bitte im Projektordner mit dem Ordner sdk ausfuehren"; exit 1; }
export MSYS2_ARG_CONV_EXCL='*'
V=${1:?Version fehlt}; C=${2:?Versionsnummer fehlt}
S="/c/Program Files/Android/Android Studio"; J="$S/jbr/bin"; T=sdk/tools/android-14; L=sdk/platform/android-34/android.jar
Z=app/build/zxing.jar; B=app/build/apk; K=app/signatur
rm -rf $B; mkdir -p $B/classes $B/dex $K
cp "$S/plugins/android/lib/core-3.5.0.jar" $Z
if [ ! -f $K/kartenklang.jks ]; then
  [ "$C" = 1 ] || { echo "Signaturschluessel fehlt: Updates brauchen den alten Schluessel"; exit 1; }
  head -c 24 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' > $K/passwort.txt
  "$J/keytool" -genkeypair -keystore $K/kartenklang.jks -storepass:file $K/passwort.txt -alias app -keyalg RSA -keysize 3072 -validity 20000 -dname "CN=Kartenklang"
fi
sed 's/^\xef\xbb\xbf//' Songliste.csv > app/assets/songs.csv
$T/aapt2 compile --dir app/res -o $B/res.zip
$T/aapt2 link -o $B/raw.apk -I $L --manifest app/AndroidManifest.xml -A app/assets --min-sdk-version 26 --target-sdk-version 34 --version-code $C --version-name $V $B/res.zip
"$J/javac" -nowarn -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath "$L;$T/core-lambda-stubs.jar" -cp $Z -d $B/classes app/src/de/kartenklang/*.java
"$J/jar" cf $B/app.jar -C $B/classes .
# Bewusst D8 ohne Verkleinern: R8 entfernte Enum-Methoden, die ZXing braucht, und kein QR-Code wurde mehr erkannt.
"$J/java" -cp $T/lib/d8.jar com.android.tools.r8.D8 --release --min-api 26 --lib $L --output $B/dex $B/app.jar $Z
$T/dexdump.exe $B/dex/classes.dex > $B/dex.txt
have=$(grep -c "Class descriptor  : 'Lcom/google/zxing/" $B/dex.txt); want=$(unzip -l $Z | grep -c "zxing/.*\.class$")
[ "$have" = "$want" ] || { echo "Klassen der QR-Bibliothek fehlen: $have statt $want"; exit 1; }
grep -A3 "in Lcom/google/zxing/ResultMetadataType;" $B/dex.txt | grep -q "'values'" || { echo "QR-Bibliothek unvollstaendig"; exit 1; }
echo "QR-Bibliothek vollstaendig: $have Klassen"
(cd $B/dex && "$J/jar" uf ../raw.apk classes.dex)
$T/zipalign -f 4 $B/raw.apk $B/aligned.apk
"$J/java" -jar $T/lib/apksigner.jar sign --ks $K/kartenklang.jks --ks-pass file:$K/passwort.txt --out Kartenklang-$V.apk $B/aligned.apk
rm -f Kartenklang-$V.apk.idsig
ls -l Kartenklang-$V.apk
