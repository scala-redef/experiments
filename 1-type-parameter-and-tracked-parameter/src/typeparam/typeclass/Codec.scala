package lab1.typeparam.typeclass

trait Codec[A]:
  type Error
  def parse(s: String): Either[Error, A]
  def render(a: A): String

object Codec:
  def normalize(c: Codec[?])(s: String): Either[c.Error, String] =
    val parsed = c.parse(s)
    parsed.map(a => c.render(a))

  def decode[A](c: Codec[A])(s: String): Either[c.Error, A] = c.parse(s)
