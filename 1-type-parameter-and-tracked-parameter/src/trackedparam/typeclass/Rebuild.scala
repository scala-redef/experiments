package lab1.trackedparam.typeclass

trait Rebuild:
  type Self
  type Item
  type Out[B]
  def map[B](c: Self)(f: Item => B): Out[B]

object Rebuild:
  given text: String is Rebuild:
    type Item = Char
    type Out[B] = Vector[B]
    def map[B](c: String)(f: Char => B): Vector[B] = c.iterator.map(f).toVector

  given vector: [A] => Vector[A] is Rebuild:
    type Item = A
    type Out[B] = Vector[B]
    def map[B](c: Vector[A])(f: A => B): Vector[B] = c.map(f)

  def map[C: Rebuild, B](c: C)(f: C.Item => B): C.Out[B] = C.map(c)(f)

  def atLeast[C: Rebuild](c: C)(min: C.Item)(using ord: Ordering[C.Item]): C.Out[C.Item] =
    C.map(c)(x => ord.max(x, min))
