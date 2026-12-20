// expect: No given instance of type
package lab1.probe

import lab1.app.Policy.Parser

object DependentZip:
  final case class Both[A, B](left: A, right: B)
  given bothParser: [A, B] => (a: Parser[A], b: Parser[B] { type Input = a.Input }) => Parser[Both[A, B]]:
    type Input = a.Input
    type Output = (a.Output, b.Output)
    def parse(p: Both[A, B], in: Input): Option[Output] =
      a.parse(p.left, in).flatMap(x => b.parse(p.right, in).map(y => (x, y)))

  val field = Parser.Field[String, Int](_.toIntOption)
  val nested: Option[((Int, Int), Int)] = Parser.run(Both(Both(field, field), field))("7")
