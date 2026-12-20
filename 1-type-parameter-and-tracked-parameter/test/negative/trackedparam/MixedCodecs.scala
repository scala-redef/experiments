// expect: Required: right.Self
package lab1.probe

import lab1.app.Policy.Codec

def cross(left: Codec, right: Codec)(s: String) =
  left.parse(s).map(a => right.render(a))
