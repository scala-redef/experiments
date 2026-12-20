package lab1.bench

import java.util.concurrent.TimeUnit
import org.openjdk.jmh.annotations.*
import lab1.app.Catalog.*

@State(Scope.Thread)
@BenchmarkMode(Array(Mode.AverageTime))
@OutputTimeUnit(TimeUnit.NANOSECONDS)
class CatalogBench:
  var valid = Row("tea", "200", "true")
  var early = Row("", "200", "true")
  var late = Row("tea", "200", "?")
  var rows = Vector.tabulate(32)(i => Product(i.toString, i + 1))
  var hit = Request("milk", 3)
  var miss = Request("coffee", 3)

  @Benchmark def parseOrder() = parse(valid)
  @Benchmark def parseFirstFailure() = parse(early)
  @Benchmark def parseLastFailure() = parse(late)
  @Benchmark def index32() = index(rows)
  @Benchmark def joinHit() = quote(hit)
  @Benchmark def joinMiss() = quote(miss)
