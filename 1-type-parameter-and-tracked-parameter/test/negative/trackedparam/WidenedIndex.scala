// expect: Required: lab1.probe.index.keys.Key
package lab1.probe

import lab1.app.Catalog
import lab1.app.Policy.Keyed

val index: Keyed.Index[Catalog.Product] = Catalog.index(Vector.empty)
val missingRefinement = index.get("tea")
