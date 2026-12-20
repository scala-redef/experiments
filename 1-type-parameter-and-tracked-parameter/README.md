# Lab 1: Type parameters versus `Self` in Scala 3

Compare the same abstractions through separately compiled [checkout](app/src/Checkout.scala), [order import](app/src/OrderImport.scala) and [catalog](app/src/Catalog.scala) code. `trackedparam` names the `Self` encoding. Both variants use experimental modularity, which can infer tracking. The member-style `Keyed.Index` also declares `tracked val` explicitly. See [measurements](metrics.md) for the combined run.

| Question | Type parameter | Self member | Client workloads |
| --- | --- | --- | --- |
| Does a binary operation need a named carrier? | [Semigroup[A]](src/typeparam/typeclass/Semigroup.scala) | [A is Semigroup](src/trackedparam/typeclass/Semigroup.scala) | Merge totals, build subtotals, accumulate errors in `Result` |
| Can one witness supply a success type and an exit label? | [Branch[M]](src/typeparam/typeclass/Branch.scala) | [M is Branch](src/trackedparam/typeclass/Branch.scala) | Add two quantities, return the first error |
| Can a fixed input type determine an output family? | [Rebuild[C]](src/typeparam/typeclass/Rebuild.scala) | [C is Rebuild](src/trackedparam/typeclass/Rebuild.scala) | Convert SKU text to UTF-16 units, enforce a minimum quantity |
| Can a registry hide the carrier while preserving error types? | [Codec[A]](src/typeparam/typeclass/Codec.scala) | [Codec with Self](src/trackedparam/typeclass/Codec.scala) | Parse one count, normalize count and express-shipping fields |
| Can a nested parser prove two inputs equal? | [Parser.Aux](src/typeparam/typeclass/Parser.scala) | [Refined parser bound](src/trackedparam/typeclass/Parser.scala) | Parse SKU, units and shipping from one row; fail early or late |
| Can a class retain its instance's key type? | [Keyed.Aux](src/typeparam/typeclass/Keyed.scala) | [Tracked index](src/trackedparam/typeclass/Keyed.scala) | Build a price index and join a request to a product |

The two Mill modules compile `lab1.typeparam.{data,typeclass}` and `lab1.trackedparam.{data,typeclass}` separately. Each has `raw` and `app` targets for `jvm`, `js` and `native`, plus JVM `test` and `bench` targets. The two clients share `lab1.app` and must run on separate classpaths. Only [Policy](app/typeparam/Policy.scala) and its [Self counterpart](app/trackedparam/Policy.scala) choose the imports, declare the custom instance and spell the generic call. The [shared suite](test/src/Laws.scala) uses Discipline rules and ScalaCheck properties.

## Reproduce from this directory

Use Mill 1.4.1, a JDK with `javap`, Python 3.9+, Scala CLI, Node and the Scala Native toolchain. Export uses macOS `otool` and `size`; the instruction counter expects Apple ARM64 output. `MILL` overrides the `mill` executable. If using a custom Coursier cache, export `COURSIER_CACHE` too.

```sh
mill '_.test'
python3 tools/export.py
python3 -B tools/dispatch.py
./benchmark.sh
python3 tools/compare.py > metrics.md
```

`export.py` runs JVM tests, compiles the [tracking controls](test/controls), checks the expected diagnostics of [invalid clients](test/negative), builds both apps, checks all three output lines on all three platforms and exports the products. Inspect `jvm/<variant>/tracking.txt` and `jvm/<variant>/negative/` for the compiler evidence. `dispatch.py` isolates the static type of a `Semigroup` given in a second JVM client.

`benchmark.sh` runs [checkout](bench/src/CheckoutBench.scala), [import](bench/src/ImportBench.scala) and [catalog](bench/src/CatalogBench.scala) workloads serially in opposite variant orders. Run it on an otherwise quiet machine. The scripts overwrite the corresponding generated measurements. The [checkout baseline](baseline-semigroup/metrics.md), [associated-type baseline](baseline-associated/metrics.md) and `jmh-common-package` files are historical and excluded from `compare.py`.

The current run includes a longer follow-up for two noisy parser workloads. To rerun that subset without replacing the main samples:

```sh
for v in trackedparam typeparam; do
  d="$PWD/jvm/$v/app/jmh"
  "${MILL:-mill}" "$v.bench.runJmh" '.*(parseLastFailure|parseOrder)$' \
    -foe true -prof gc -t 1 -f 2 -wi 5 -i 5 -w 500ms -r 500ms -jvmArgs '-Xms512m -Xmx512m' \
    -rf json -rff "$d/followup.json" >"$d/followup.log" 2>&1
done
```

## Where to inspect the compiler products

Each backend has `<variant>/raw/` and `<variant>/app/`. The `lab1/` subtree holds the exact compiled files. Final links include both modules and the reachable runtime, so only `app` has a standalone executable or bundle.

| Directory | Readable output | Binary or linked output |
| --- | --- | --- |
| `tasty` | `trees.txt` from `-from-tasty -Vprint:readTasty` | JVM `.tasty` |
| `jvm` | `backend.txt` from a diagnostic compile at erasure and genBCode; `instructions.txt` from `javap -p -s -c` | `.class`, `app/jmh/{1,2}.{json,log}`, `test-report.xml` |
| `js` | `.sjsir.txt` next to each serialized tree | `.sjsir`, `app/main.js` and source map from `fullLinkJS` |
| `native` | `.nir.txt`, linked LLVM definitions by owner in `functions.ll`, final disassembly by owner in `instructions.s` | `.nir`, `app/checkout`, complete `app/*.ll.gz` and `app/*.hnir.gz`, `app/sections.txt` |

`functions.ll` and `instructions.s` are excerpts for inspection, not independently linkable modules. Inlining moves work to the caller, and dead code disappears. `compare.py` groups JVM instructions by source file and Native symbols by owner, including companions and lambdas. Opcode comparisons ignore operands and metadata. SJS IR and NIR comparisons use readable dumps with variant names and their encoded length prefixes removed. `new` and native instruction counts are static sites, not dynamic allocation or execution counts. Use JMH's GC profiler for JVM bytes per operation.
