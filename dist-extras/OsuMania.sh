#!/bin/sh
cd "$(dirname "$0")"
OPTS=""
[ "$(uname)" = "Darwin" ] && OPTS="-XstartOnFirstThread"
if [ -x runtime/bin/java ]; then JAVA=runtime/bin/java; else JAVA=java; fi
exec "$JAVA" $OPTS -cp "lib/*" com.osumania.core.Main
