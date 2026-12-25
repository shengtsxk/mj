#!/bin/bash
set -e
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
cd "$ROOT"
export JAVA_HOME=/home/user/inkrealm_dl/jdk17
export PATH="$JAVA_HOME/bin:$PATH"
VERSION="$(grep -E '^version=' core/src/main/resources/version.properties | cut -d= -f2 | tr -d '\r ')"
[ -z "$VERSION" ] && VERSION="1.9.0"
rm -f desktop/target/lib/inkrealm-core-*.jar desktop/target/lib/inkrealm-sdk-*.jar
/home/user/inkrealm_dl/maven/bin/mvn -o -q -DskipTests package "$@"
find desktop/target/lib -maxdepth 1 -name 'inkrealm-core-*.jar' ! -name "inkrealm-core-$VERSION.jar" -delete
find desktop/target/lib -maxdepth 1 -name 'inkrealm-sdk-*.jar' ! -name "inkrealm-sdk-$VERSION.jar" -delete
mkdir -p server/target/lib
cp -f /home/user/.m2/repository/com/badlogicgames/gdx/gdx/1.14.2/gdx-1.14.2.jar server/target/lib/
JN=$(find /home/user/.m2/repository -name 'gdx-jnigen-loader-*.jar' | head -1)
if [ -n "$JN" ]; then cp -f "$JN" server/target/lib/; fi
echo BUILD_OK