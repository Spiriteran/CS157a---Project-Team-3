#!/bin/bash
# FR27-c file-level image checks (no database). Uses a throwaway IMAGE_DIR.
set -e
cd "$(dirname "$0")/.."
mvn -q -DskipTests test-compile
dir=$(mktemp -d)
IMAGE_DIR="$dir" java -Djava.awt.headless=true -cp target/classes:target/test-classes \
  com.cityrecreation.controller.ImageStoreCheck
rmdir "$dir"
