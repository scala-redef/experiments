package lab1.probe
import lab1.trackedparam.data.Result
import lab1.trackedparam.typeclass.Semigroup

object Dispatch:
  given concrete: Vector[String] is Semigroup:
    def combine(x: Vector[String], y: Vector[String]): Vector[String] = x ++ y

  def widened: Vector[String] is Semigroup = concrete
  type R = Result[String, Vector[String]]
  def named(a: R, b: R): R = a.map2(b)(_ + _)(using concrete)
  def abstracted(a: R, b: R): R = a.map2(b)(_ + _)(using widened)
