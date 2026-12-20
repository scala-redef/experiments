package lab1.probe

import lab1.app.Policy.{Keyed, Parser, products}
import lab1.app.Catalog.Product

object Tracking:
  final class Inferred[A](val keys: Keyed[A]):
    def extract(row: A): keys.Key = keys.key(row)

  val sku: String = new Inferred(products).extract(Product("tea", 125))

  // A type lambda lets a parameterized class use a refined context bound too.
  type Same[I] = [P] =>> Parser[P] { type Input = I }
  final case class Both[A, B](left: A, right: B)
  given bothParser: [A: Parser, B: Same[A.Input]] => Parser[Both[A, B]]:
    type Input = A.Input
    type Output = (A.Output, B.Output)
    def parse(p: Both[A, B], in: Input): Option[Output] =
      A.parse(p.left, in).flatMap(x => B.parse(p.right, in).map(y => (x, y)))

  val field = Parser.Field[String, Int](_.toIntOption)
  val nested: Option[((Int, Int), Int)] = Parser.run(Both(Both(field, field), field))("7")
