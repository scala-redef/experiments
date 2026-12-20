package lab1.app

object Policy:
  export lab1.trackedparam.data.Result
  export lab1.trackedparam.typeclass.{Branch, Codec, Keyed, Parser, Rebuild, Semigroup}

  import Catalog.{Product, Request}
  given products: Product is Keyed:
    type Key = String
    def key(p: Product): String = p.sku
  given requests: Request is Keyed:
    type Key = String
    def key(r: Request): String = r.sku

  object Count extends Codec:
    type Self = Int
    type Error = String
    def parse(s: String): Either[String, Int] = s.toIntOption.toRight("invalid count")
    def render(a: Int): String = a.toString

  object Flag extends Codec:
    type Self = Boolean
    type Error = Int
    def parse(s: String): Either[Int, Boolean] = s.toBooleanOption.toRight(s.length)
    def render(a: Boolean): String = a.toString

  val fields: List[Codec { type Error <: String | Int }] = List(Count, Flag)

  given totals: Total is Semigroup = Semigroup.instance[Total](_ + _)
  def merge[A: Semigroup](a: A, b: A): A = A.combine(a, b)
