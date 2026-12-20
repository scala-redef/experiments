package lab1.trackedparam.typeclass

import lab1.trackedparam.data.Result
import scala.util.boundary.{Label, break}

trait Branch:
  type Self
  type Value
  type Error
  def read(m: Self)(using Label[Error]): Value

object Branch:
  given result: [A, E] => Result[A, E] is Branch:
    type Value = A
    type Error = E
    def read(m: Result[A, E])(using Label[E]): A = m match
      case Result.Ok(a) => a
      case Result.Err(e) => break(e)

  def read[M: Branch](m: M)(using Label[M.Error]): M.Value = M.read(m)
