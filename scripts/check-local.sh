#!/usr/bin/env bash
# A bounded edit/test loop. Forward Gradle's --tests filters and other flags unchanged.
set -euo pipefail
cd "$(dirname "$0")/.."

# The worker limit alone doesn't constrain JVM-internal thread pools. Apply the
# processor count to the launcher, daemon and child test JVMs for this run.
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-XX:ActiveProcessorCount=3"
exec bash ./gradlew \
    --max-workers=2 --console=plain \
    '-Dorg.gradle.jvmargs=-Xmx2048m -XX:MaxMetaspaceSize=768m -Dfile.encoding=UTF-8 -XX:ActiveProcessorCount=3' \
    -Pkotlin.compiler.execution.strategy=in-process \
    :app:testDebugUnitTest "$@"
