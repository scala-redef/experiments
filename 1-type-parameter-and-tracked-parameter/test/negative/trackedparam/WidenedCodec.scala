// expect: Required: Either[String, Int]
package lab1.probe

import lab1.app.Policy.{Codec, Count}

val widened: Int is Codec = Count
val count: Either[String, Int] = Codec.decode(widened)("007")
