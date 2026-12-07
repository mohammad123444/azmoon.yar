#!/bin/bash
# تست منطق Insights.kt روی JVM (بدون اندروید). از ریشهٔ پروژه اجرا شود. LIB مسیر کتابخانه‌های Gradle است.
LIB=${LIB:-/opt/gradle-8.14.3/lib}
S=app/src/main/java/com/example/quizapp
T=tools/jvm-tests/insights
OUT=$(mktemp -d)
{ echo "package com.example.quizapp"; sed -n '/^data class GStudent/,/^object GradeStore/p' $S/GradeStore.kt | sed '$d'; } > $OUT/models.kt
CP="$LIB/kotlin-compiler-embeddable-2.0.21.jar:$LIB/kotlin-stdlib-2.0.21.jar:$LIB/kotlin-script-runtime-2.0.21.jar:$LIB/kotlin-reflect-2.0.21.jar:$LIB/kotlin-daemon-embeddable-2.0.21.jar:$LIB/trove4j-1.0.20200330.jar:$LIB/annotations-24.0.1.jar:$LIB/kotlinx-coroutines-core-jvm-1.6.4.jar"
java -cp "$CP" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 17 \
  -cp "$LIB/kotlin-stdlib-2.0.21.jar" -d $OUT/out $T/shim.kt $OUT/models.kt $S/PersianSort.kt $S/Insights.kt $S/ReportCards.kt $T/Test.kt 2>&1 | grep -v "^Picked up"
java -Dfile.encoding=UTF-8 -cp "$OUT/out:$LIB/kotlin-stdlib-2.0.21.jar" com.example.quizapp.TestKt 2>&1 | grep -E "FAIL|ALL OK|FAILED|والدین"
