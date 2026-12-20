package lab1.bench

import java.util.concurrent.TimeUnit
import org.openjdk.jmh.annotations.*
import lab1.app.OrderImport.*
import lab1.app.Policy.Result

@State(Scope.Thread)
@BenchmarkMode(Array(Mode.AverageTime))
@OutputTimeUnit(TimeUnit.NANOSECONDS)
class ImportBench:
  var left: Result[Int, String] = Result.Ok(200)
  var right: Result[Int, String] = Result.Ok(300)
  var failed: Result[Int, String] = Result.Err("invalid")
  var sku = "Az-12345"
  var units = Vector.tabulate(32)(_ - 8)
  var count = "00200"
  var express = "TRUE"

  @Benchmark def branchSuccess() = combinedUnits(left, right)
  @Benchmark def branchFailure() = combinedUnits(failed, right)
  @Benchmark def rebuildText() = skuCodes(sku)
  @Benchmark def rebuildVector() = minimumOrder(units, 3)
  @Benchmark def codecTyped() = quantity(count)
  @Benchmark def codecRegistry() = normalize(count, express)
