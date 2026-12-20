// expect: Found:    (42 : Int)
package lab1.probe

import lab1.app.Catalog

val wrong = Catalog.index(Vector.empty).get(42)
