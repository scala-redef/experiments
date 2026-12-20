package lab1.probe

import lab1.app.Policy.{Keyed, products}
import lab1.app.Catalog.Product

object Tracking:
  final class Inferred[A](val keys: A is Keyed):
    def extract(row: A): keys.Key = keys.key(row)

  val sku: String = new Inferred(products).extract(Product("tea", 125))
