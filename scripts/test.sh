#!/usr/bin/env sh
# Requires JDK 17+; no network or Maven dependency needed.
set -eu
cd "$(dirname "$0")/.."
mkdir -p target/classes target/test-classes
find target/classes target/test-classes -type f -name '*.class' -delete
find src/main/java -name '*.java' | sort > target/main-sources.txt
find src/test/java -name '*.java' | sort > target/test-sources.txt
javac --release 17 -parameters -encoding UTF-8 -d target/classes @target/main-sources.txt
javac --release 17 -parameters -encoding UTF-8 -cp target/classes -d target/test-classes @target/test-sources.txt
case "$(uname -s)" in
    MINGW*|MSYS*|CYGWIN*) classpath='target/classes;target/test-classes' ;;
    *) classpath='target/classes:target/test-classes' ;;
esac
java -ea -cp "$classpath" ir.ac.aut.onlineshop.AcceptanceTests
java -ea -cp "$classpath" ir.ac.aut.onlineshop.service.DesignContractTests
java -ea -cp "$classpath" ir.ac.aut.onlineshop.repository.memory.RepositoryContractTests
java -ea -cp "$classpath" ir.ac.aut.onlineshop.service.ServiceLayerTests
java -ea -cp "$classpath" ir.ac.aut.onlineshop.ControllerLayerTests
java -ea -cp "$classpath" ir.ac.aut.onlineshop.LayerDependencyTests
