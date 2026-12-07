#!/bin/bash
# Runs GiantChessMonsterModel.setupAnim outside the game and prints the posed cubes (used by preview_boss.py).
# usage: run.sh <out-file> PHASE:time:emerge:yRot:xRot ...
# Needs ./gradlew compileClientJava (build/classes) and the Loom caches of a previous build.
H="$(cd "$(dirname "$0")" && pwd)"
W="$(cd "$H/../../.." && pwd)"
C="$W/build/boss_harness"
L=$W/.gradle/loom-cache/minecraftMaven/net/minecraft
M=$HOME/.gradle/caches/modules-2/files-2.1
CP="$W/build/classes/java/main:$W/build/classes/java/client"
CP="$CP:$(ls $L/minecraft-common-*/*/*.jar | head -1):$(ls $L/minecraft-clientOnly-*/*/*.jar | head -1)"
for j in $(find $M/org.joml $M/it.unimi.dsi $M/org.jspecify $M/org.slf4j $M/com.mojang $M/io.netty \
               $M/org.apache.logging.log4j $M/org.apache.commons $M/net.fabricmc/fabric-loader \
               -name "*.jar" ! -name "*-sources.jar" 2>/dev/null) \
         $(ls $M/com.google.guava/guava/33*/*/*.jar $M/com.google.code.gson/gson/2.13*/*/*.jar | grep -v sources) \
         $(find $W/.gradle/loom-cache/remapped_mods -name "*.jar" ! -name "*-sources.jar"); do
  CP="$CP:$j"
done
mkdir -p "$C"
javac -proc:none -nowarn -d "$C" -cp "$CP" "$H/BossHarness.java" 2>&1 | grep -v "Picked up\|EnvType\|^warning\|reason:\|warnings$"
OUT=$1
shift
java -cp "$CP:$C" BossHarness "$@" 2>&1 | grep -v "Picked up" > "$OUT"
