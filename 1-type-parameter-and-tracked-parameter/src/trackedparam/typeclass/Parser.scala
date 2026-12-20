package lab1.trackedparam.typeclass

trait Parser:
  type Self
  type Input
  type Output
  def parse(p: Self, input: Input): Option[Output]

object Parser:
  final case class Field[I, O](read: I -> Option[O])
  final case class Zip[A, B](left: A, right: B)

  given fieldParser: [I, O] => Field[I, O] is Parser:
    type Input = I
    type Output = O
    def parse(p: Field[I, O], input: I): Option[O] = p.read(input)

  given zipParser: [A: Parser, B: Parser { type Input = A.Input }] => Zip[A, B] is Parser:
    type Input = A.Input
    type Output = (A.Output, B.Output)
    def parse(p: Zip[A, B], input: Input): Option[Output] =
      A.parse(p.left, input).flatMap(x => B.parse(p.right, input).map(y => (x, y)))

  def run[P: Parser](p: P)(input: P.Input): Option[P.Output] = P.parse(p, input)
