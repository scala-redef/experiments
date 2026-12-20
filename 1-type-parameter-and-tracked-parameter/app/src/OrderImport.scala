package lab1.app

import Policy.{Branch, Codec, Count, Rebuild, Result, fields}
import scala.util.boundary

object OrderImport:
  def combinedUnits(a: Result[Int, String], b: Result[Int, String]): Int | String =
    boundary[Int | String](Branch.read(a) + Branch.read(b))

  def skuCodes(s: String): Vector[Int] = Rebuild.map(s)(_.toInt)

  def minimumOrder(units: Vector[Int], minimum: Int): Vector[Int] = Rebuild.atLeast(units)(minimum)

  def quantity(s: String): Either[String, Int] = Codec.decode(Count)(s)

  def normalize(count: String, express: String): List[Either[String | Int, String]] =
    fields.zip(List(count, express)).map((c, s) => Codec.normalize(c)(s))
