#!/bin/bash
# 不需要 Gradle／Android Studio 的編譯方式（Debian/Ubuntu）：
#   apt install default-jdk-headless aapt apksigner zipalign dalvik-exchange android-sdk-platform-23
set -e
cd "$(dirname "$0")"
VC=1; VN=1.0
JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
B=build-cli; S=app/src/main
rm -rf $B; mkdir -p $B/cls $B/gen
aapt2 compile --dir $S/res -o $B/res.zip
sed 's/<manifest /<manifest package="tw.meow.zhuyin" /' $S/AndroidManifest.xml > $B/AndroidManifest.xml
aapt2 link -I "$JAR" --manifest $B/AndroidManifest.xml -A $S/assets --java $B/gen \
  --min-sdk-version 26 --target-sdk-version 34 --version-code $VC --version-name $VN -o $B/base.apk $B/res.zip
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath "$JAR" -d $B/cls $(find $S/java $B/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=$B/classes.dex $B/cls
(cd $B && zip -q base.apk classes.dex && zipalign -f 4 base.apk aligned.apk)
apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
  --v1-signing-enabled true --v2-signing-enabled true --out MeowZhuyin.apk $B/aligned.apk
apksigner verify MeowZhuyin.apk && ls -la MeowZhuyin.apk
