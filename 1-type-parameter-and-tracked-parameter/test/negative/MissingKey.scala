// expect: Required: evidence$1.Key
package lab1.probe

import lab1.app.Policy.Keyed

def unproved[A: Keyed, B: Keyed](b: B): A.Key = B.key(b)
