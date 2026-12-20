package lab1.bench

import java.util.concurrent.TimeUnit
import org.openjdk.jmh.annotations.*
import lab1.app.{Checkout, Policy, Total}
import Policy.given

@State(Scope.Thread)
@BenchmarkMode(Array(Mode.AverageTime))
@OutputTimeUnit(TimeUnit.NANOSECONDS)
class CheckoutBench:
  var left = Total(2, 250)
  var right = Total(3, 375)
  var lines = List.tabulate(32)(i => Total(i + 1, 125L * (i + 1)))
  var quantities = List.tabulate(32)(i => if i % 4 == 3 then 0 else i + 1)
  var invalid = -1

  @Benchmark def merge() = Policy.merge(left, right)
  @Benchmark def subtotal32() = Checkout.subtotal(lines)
  @Benchmark def twoErrors() = Checkout.line(invalid, invalid)
  @Benchmark def threeErrors() = Checkout.validate(invalid, invalid, invalid)
  @Benchmark def valid() = Checkout.validate(left.units, 125, 8)
  @Benchmark def batch32() = Checkout.batch(quantities)
