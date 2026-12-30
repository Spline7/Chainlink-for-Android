#!/bin/sh
# Builds Chainlink.apk on Ubuntu/Debian. Needs:
#   apt install default-jdk aapt apksigner dalvik-exchange zipalign libandroid-23-java
set -e
cd "$(dirname "$0")"
JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
[ -f "$JAR" ] || JAR=/usr/share/java/com.android.android-23.jar
rm -rf build; mkdir -p build/gen build/classes build/test
aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -I "$JAR"
javac -nowarn -source 8 -target 8 -bootclasspath "$JAR" -d build/classes $(find src build/gen -name '*.java')
javac -nowarn -d build/test src/com/spline7/chainlink/Rules.java src/com/spline7/chainlink/Recovery.java $(find test -name '*.java')
java -cp build/test com.spline7.chainlink.RulesTest
java -cp build/test com.spline7.chainlink.RecoveryTest
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
aapt package -f -0 arsc -M AndroidManifest.xml -S res -I "$JAR" -F build/raw.apk
(cd build && aapt add raw.apk classes.dex >/dev/null)
zipalign -f -p 4 build/raw.apk build/aligned.apk
# Updates only install over the old version if signed with the same key, so keep signing.jks.
[ -f signing.jks ] || keytool -genkeypair -keystore signing.jks -storepass chainlink -alias chainlink \
    -keyalg RSA -keysize 3072 -validity 20000 -dname "CN=Chainlink personal build"
apksigner sign --ks signing.jks --ks-pass pass:chainlink --out Chainlink.apk build/aligned.apk
apksigner verify --verbose Chainlink.apk | head -4
