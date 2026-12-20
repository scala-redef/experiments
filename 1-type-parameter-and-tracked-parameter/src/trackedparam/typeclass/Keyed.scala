package lab1.trackedparam.typeclass

trait Keyed:
  type Self
  type Key
  def key(value: Self): Key

object Keyed:
  final class Index[A](tracked val keys: A is Keyed, rows: Vector[A]):
    private val entries = rows.iterator.map(row => keys.key(row) -> row).toMap
    def get(key: keys.Key): Option[A] = entries.get(key)
    def join[B: Keyed { type Key = keys.Key }](b: B): Option[A] = get(B.key(b))
