# Test harness

I couldn't download Digital's Maven dependencies (XStream, JUnit) where I was working, so the tests don't use the full
`mvn package` build. Instead they compile `Add.java` and `Sub.java` together with the Digital classes they actually
need, copied from the baseline commit `a4789afc`.

- `digital-a4789afc/src/main/java/` has 29 upstream files (Node, Model, ObservableValue, ElementAttributes, Keys, ...).
  They are not modified.
- `stub/de/neemann/digital/lang/Lang.java` replaces Digital's translation class, which is the only one that needs XStream.
- `SOURCE-MAP.json` lists every file with its upstream path, commit and SHA-256. `tests/run_tests.sh` checks it before
  every run (`make_source_map.py --check`) and stops if anything changed.

To get the list of 29 files I ran `javac -verbose` on Add, Sub and Model against the upstream source tree and took every
file it parsed, so I didn't pick them by hand.

Why the stub is OK: Lang is only used to build message strings (the BitsException text in
`ObservableValue.checkBits` and a couple of errors in Model). It never affects a value, a bit width, a pin name or a
branch. With the stub the same exceptions are thrown from the same places, only the message is the key (for example
`err_needs_N0_bits_found_N2_bits`) instead of the English sentence. None of my tests look at message text.

To check a file against GitHub yourself:

    curl -s <verify_url from SOURCE-MAP.json> | shasum -a 256
