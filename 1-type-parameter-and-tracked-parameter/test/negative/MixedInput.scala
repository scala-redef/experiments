// expect: No given instance of type
package lab1.probe

import lab1.app.Policy.Parser

val text = Parser.Field[String, Int](_.toIntOption)
val number = Parser.Field[Int, String](i => Some(i.toString))
val invalid = Parser.run(Parser.Zip(text, number))("7")
