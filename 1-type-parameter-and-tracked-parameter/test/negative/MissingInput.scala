// expect: Required: evidence$2.Input
package lab1.probe

import lab1.app.Policy.Parser

def unproved[A: Parser, B: Parser](b: B)(input: A.Input) = B.parse(b, input)
