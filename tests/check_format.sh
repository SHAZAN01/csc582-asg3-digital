#!/bin/sh
# Exit 0 if Add.java and Sub.java are already formatted with Astyle (.astylerc).
cd "$(dirname "$0")/.." || exit 2
rm -rf build/format && mkdir -p build/format
cp src/main/java/de/neemann/digital/core/arithmetic/*.java build/format/
astyle --options=.astylerc -q build/format/*.java
for f in build/format/*.java; do
    if ! cmp -s "$f" "src/main/java/de/neemann/digital/core/arithmetic/$(basename "$f")"; then
        echo "not Astyle-formatted: $(basename "$f")"; exit 1
    fi
done
echo "Astyle: production files formatted ($(astyle --version))"
