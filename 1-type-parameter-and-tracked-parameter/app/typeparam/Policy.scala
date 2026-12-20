package lab1.app

object Policy:
  export lab1.typeparam.data.Result
  export lab1.typeparam.typeclass.{Branch, Codec, Keyed, Parser, Rebuild, Semigroup}

  import Catalog.{Product, Request}
  given products: Keyed[Product]:
    type Key = String
    def key(p: Product): String = p.sku
  given requests: Keyed[Request]:
    type Key = String
    def key(r: Request): String = r.sku

  object Count extends Codec[Int]:
    type Error = String
    def parse(s: String): Either[String, Int] = s.toIntOption.toRight("invalid count")
    def render(a: Int): String = a.toString

  object Flag extends Codec[Boolean]:
    type Error = Int
    def parse(s: String): Either[Int, Boolean] = s.toBooleanOption.toRight(s.length)
    def render(a: Boolean): String = a.toString

  val fields: List[Codec[?] { type Error <: String | Int }] = List(Count, Flag)

  given totals: Semigroup[Total] = Semigroup.instance[Total](_ + _)
  def merge[A](a: A, b: A)(using sg: Semigroup[A]): A = sg.combine(a, b)
