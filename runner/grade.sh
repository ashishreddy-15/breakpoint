#!/bin/sh
set -eu
cd /work

case "${1:-}" in
    GUIDED|BLANK|CURVEBALL) ;;
    *) exit 70 ;;
esac

cat > Solution.java
mkdir submission
if ! javac -J-XX:ActiveProcessorCount=1 -J-Xmx96m -J-Djava.io.tmpdir=/work \
        --release 21 -proc:none -encoding UTF-8 -Xmaxerrs 8 -Xmaxwarns 8 -d submission Solution.java; then
    exit 21
fi

status=0
java -XX:ActiveProcessorCount=1 -Xmx64m -Djava.io.tmpdir=/work \
    -cp /opt/runner/junit.jar:/opt/runner/classes:/work/submission CollectorsGrade "$1" || status=$?
case "$status" in
    0|22|137) exit "$status" ;;
    *) exit 23 ;;
esac
