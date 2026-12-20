package lab1.app

import Policy.{Result, Semigroup, given}

final case class Total(units: Int, cents: Long):
  def +(other: Total): Total = Total(units + other.units, cents + other.cents)

object Checkout:
  type Checked[A] = Result[A, Vector[String]]

  def positive(field: String, n: Int): Checked[Int] =
    Result.cond(n > 0, n, Vector(field))

  def line(units: Int, price: Int): Checked[Total] =
    positive("units", units).map2(positive("price", price))((n, p) => Total(n, n.toLong * p))

  def validate(units: Int, price: Int, stock: Int): Checked[Total] =
    Result.accumulate[Total, Vector[String]]:
      val n = positive("units", units).acc
      val p = positive("price", price).acc
      val available = positive("stock", stock).acc
      Result.accumulate.ensure(n.ok <= available.ok, Vector("insufficient stock"))
      Total(n.ok, n.ok.toLong * p.ok)

  def batch(quantities: List[Int]): Checked[List[Total]] =
    Result.traverse(quantities)(line(_, 125))

  def subtotal(lines: List[Total]): Option[Total] = Semigroup[Total].combineAllOption(lines)

  def main(args: Array[String]): Unit =
    val n = args.headOption.fold(2)(_.toInt)
    val order = batch(List(n, 3, 4)).map(subtotal)
    val merged = Policy.merge(Total(n, 100), Total(3, 200))
    println((order, merged, validate(n, 125, 8), validate(0, 0, 0), batch(List(0, -1))))
    import OrderImport.*
    println((combinedUnits(Result.Ok(n), Result.Ok(5)), combinedUnits(Result.Err("first"), Result.Err("second")),
      skuCodes("Az"), minimumOrder(Vector(n, 5), 3), quantity("007"), normalize("007", "TRUE"), normalize("x", "bad")))
    import Catalog.*
    println((parse(Row("tea", n.toString, "true")), parse(Row("tea", "0", "false")),
      price("milk"), quote(Request("tea", n)), quote(Request("missing", n))))
