#!/bin/bash
# Makes the ready-to-use packs (Windows and Linux, x64) in dist/. Usage: pack/make-pack.sh <version>
# Needs what build.sh needs (JDK 17, Android SDK), plus curl, unzip, tar, python. Runs on Windows (Git Bash) or Linux.
set -e
VERSION=${1:?usage: pack/make-pack.sh <version>}
cd "$(dirname "$0")/.."
B=pack/build; DL=$B/dl; N=rpgmaker-mv-ouya-pack
JDK=https://github.com/adoptium/temurin17-binaries/releases/download/jdk-17.0.21.1%2B2/OpenJDK17U-jdk_x64_
get() {   # file url sha256
    [ -f "$DL/$1" ] || curl -sSfL -o "$DL/$1" "$2"
    echo "$3  $DL/$1" | sha256sum -c --quiet
}
mkdir -p $DL dist
get apksig.jar https://dl.google.com/android/maven2/com/android/tools/build/apksig/7.4.2/apksig-7.4.2.jar 6d6a13a51ac3806c11af5f0967092055e35a67df6a74bff1544d9f5518c5ad55 &
get jdk-windows.zip ${JDK}windows_hotspot_17.0.21.1_2.zip eafba0944f777abdc74d5aad16049c9b5a1275b6ce99e2939ba9f7f3e6f08c87 & W=$!
get jdk-linux.tar.gz ${JDK}linux_hotspot_17.0.21.1_2.tar.gz 0b0ac5eab6db6abaec68c9913bcddb31321e5da411c45073d520d9c125e6f7b4 & L=$!
wait $W; wait $L; wait
for os in windows linux; do   # only the modules are used
    [ -d $B/jmods-$os ] && continue
    rm -rf $B/x; mkdir -p $B/x
    if [ $os = windows ]; then unzip -q $DL/jdk-windows.zip '*/jmods/*' -d $B/x; else tar -xzf $DL/jdk-linux.tar.gz -C $B/x --wildcards '*/jmods/*'; fi
    mv $B/x/*/jmods $B/jmods-$os
done

./gradlew -q assembleRelease -Ptemplate
rm -rf $B/classes; mkdir -p $B/classes
"$JAVA_HOME/bin/javac" --release 11 -cp $DL/apksig.jar -d $B/classes pack/src/MakeApk.java
"$JAVA_HOME/bin/jar" --create --file $B/make-apk.jar -C $B/classes .

for os in windows linux; do
    P=$B/$os/$N; rm -rf $B/$os; mkdir -p $P/lib
    "$JAVA_HOME/bin/jlink" --module-path $B/jmods-$os --add-modules java.base,jdk.crypto.ec --compress=2 --strip-java-debug-attributes \
        --no-header-files --no-man-pages --output $P/runtime
    cp $B/make-apk.jar $DL/apksig.jar $P/lib/
    cp app/build/outputs/apk/release/app-release-unsigned.apk $P/lib/template.apk
    cp -r pack/files/licenses pack/files/README.txt pack/files/game.properties $P/
    echo "$VERSION" > $P/version.txt
done
sed 's/\r*$/\r/' pack/files/make-apk.bat > $B/windows/$N/make-apk.bat
tr -d '\r' < pack/files/make-apk.sh > $B/linux/$N/make-apk.sh

python - $B $N $VERSION <<'P'
import os, sys, tarfile, zipfile
b, n, v = sys.argv[1:]
def files(d):
    for r, _, fs in os.walk(d):
        for f in sorted(fs):
            p = os.path.join(r, f); yield p, os.path.relpath(p, os.path.dirname(d)).replace(os.sep, '/')
with zipfile.ZipFile(f'dist/{n}-{v}-windows.zip', 'w', zipfile.ZIP_DEFLATED) as z:
    for p, a in files(f'{b}/windows/{n}'): z.write(p, a)
with tarfile.open(f'dist/{n}-{v}-linux.tar.gz', 'w:gz') as t:
    for p, a in files(f'{b}/linux/{n}'):
        i = t.gettarinfo(p, a); i.uid = i.gid = 0; i.uname = i.gname = ''
        i.mode = 0o755 if '/runtime/bin/' in a or a.endswith(('.sh', '/jspawnhelper')) else 0o644
        t.addfile(i, open(p, 'rb'))
P
ls -la dist
