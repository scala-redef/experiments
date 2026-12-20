package lab1.app

import Policy.{Keyed, Parser, products, requests}

object Catalog:
  final case class Product(sku: String, cents: Int)
  final case class Request(sku: String, units: Int)
  final case class Row(sku: String, units: String, express: String)

  private val sku = Parser.Field[Row, String](r => Option.when(r.sku.nonEmpty)(r.sku))
  private val units = Parser.Field[Row, Int](_.units.toIntOption.filter(_ > 0))
  private val express = Parser.Field[Row, Boolean](_.express.toBooleanOption)
  private val order = Parser.Zip(Parser.Zip(sku, units), express)

  def parse(row: Row): Option[((String, Int), Boolean)] = Parser.run(order)(row)

  def index(rows: Vector[Product]) = new Keyed.Index(products, rows)

  private val prices = index(Vector(Product("tea", 125), Product("milk", 200)))
  def price(sku: String): Option[Product] = prices.get(sku)
  def quote(request: Request): Option[Long] = prices.join(request).map(_.cents.toLong * request.units)
