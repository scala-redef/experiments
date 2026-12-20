package lab1.typeparam.typeclass

trait Parser[P]:
  type Input
  type Output
  def parse(p: P, input: Input): Option[Output]

object Parser:
  type Aux[P, I, O] = Parser[P] { type Input = I; type Output = O }
  final case class Field[I, O](read: I -> Option[O])
  final case class Zip[A, B](left: A, right: B)

  given fieldParser: [I, O] => Parser[Field[I, O]]:
    type Input = I
    type Output = O
    def parse(p: Field[I, O], input: I): Option[O] = p.read(input)

  given zipParser: [A, B, I, X, Y] => (a: Aux[A, I, X], b: Aux[B, I, Y]) => Parser[Zip[A, B]]:
    type Input = I
    type Output = (X, Y)
    def parse(p: Zip[A, B], input: Input): Option[Output] =
      a.parse(p.left, input).flatMap(x => b.parse(p.right, input).map(y => (x, y)))

  def run[P: Parser](p: P)(input: P.Input): Option[P.Output] = P.parse(p, input)
