package lab1.typeparam.typeclass

import lab1.typeparam.data.Result
import scala.util.boundary.{Label, break}

trait Branch[M]:
  type Value
  type Error
  def read(m: M)(using Label[Error]): Value

object Branch:
  given result: [A, E] => Branch[Result[A, E]]:
    type Value = A
    type Error = E
    def read(m: Result[A, E])(using Label[E]): A = m match
      case Result.Ok(a) => a
      case Result.Err(e) => break(e)

  def read[M: Branch](m: M)(using Label[M.Error]): M.Value = M.read(m)
