package lab1.typeparam.typeclass

trait Keyed[A]:
  type Key
  def key(value: A): Key

object Keyed:
  type Aux[A, K] = Keyed[A] { type Key = K }

  final class Index[A, K](val keys: Aux[A, K], rows: Vector[A]):
    private val entries = rows.iterator.map(row => keys.key(row) -> row).toMap
    def get(key: K): Option[A] = entries.get(key)
    def join[B](b: B)(using other: Aux[B, K]): Option[A] = get(other.key(b))
