// expect: Required: B
package lab1.probe

import lab1.app.Policy.Codec

def cross[A, B](left: Codec[A], right: Codec[B])(s: String) =
  left.parse(s).map(a => right.render(a))
