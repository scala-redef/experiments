package lab1.probe
import lab1.typeparam.data.Result
import lab1.typeparam.typeclass.Semigroup

object Dispatch:
  given concrete: Semigroup[Vector[String]]:
    def combine(x: Vector[String], y: Vector[String]): Vector[String] = x ++ y

  def widened: Semigroup[Vector[String]] = concrete
  type R = Result[String, Vector[String]]
  def named(a: R, b: R): R = a.map2(b)(_ + _)(using concrete)
  def abstracted(a: R, b: R): R = a.map2(b)(_ + _)(using widened)
