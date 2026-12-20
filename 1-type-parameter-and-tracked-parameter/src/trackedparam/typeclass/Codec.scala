package lab1.trackedparam.typeclass

trait Codec:
  type Self
  type Error
  def parse(s: String): Either[Error, Self]
  def render(a: Self): String

object Codec:
  def normalize(c: Codec)(s: String): Either[c.Error, String] =
    val parsed = c.parse(s)
    parsed.map(a => c.render(a))

  def decode(c: Codec)(s: String): Either[c.Error, c.Self] = c.parse(s)
