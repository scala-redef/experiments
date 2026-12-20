package lab1

import lab1.app.Policy.{Result, Semigroup}
import lab1.app.{Catalog, OrderImport, Policy}
import Policy.{Codec, Count, Flag, Parser, Rebuild, requests}
import Result.{Err, Ok}
import Semigroup.{|+|, given}
import org.scalacheck.{Arbitrary, Prop, Properties}
import org.scalacheck.Prop.forAll

object Laws extends Properties("lab1"):
  private object Rules extends org.typelevel.discipline.Laws:
    def parser: RuleSet = new SimpleRuleSet("Parser",
      "nested zip preserves field types and order" -> forAll { (sku: String, n: Int, b: Boolean) =>
        val row = Catalog.Row(sku, n.toString, b.toString)
        Catalog.parse(row) == Option.when(sku.nonEmpty && n > 0)(((sku, n), b))
      },
      "each invalid field rejects the row" -> Prop {
        import Catalog.{Row, parse}
        List(Row("", "1", "true"), Row("a", "2147483648", "true"), Row("b", "2", "?")).forall(r => parse(r).isEmpty)
      },
      "left failure skips the right parser" -> Prop {
        val left = Parser.Field[String, Int](_ => None)
        val right = Parser.Field[String, Boolean](_ => sys.error("unexpected right parser"))
        Parser.run(Parser.Zip(left, right))("bad").isEmpty
      }
    )

    def keyed: RuleSet = new SimpleRuleSet("Keyed",
      "lookup and join select the last matching row" -> forAll { (xs: Vector[Int], n: Int) =>
        val rows = xs.map(i => Catalog.Product((i % 5).toString, i))
        val index = Catalog.index(rows)
        val key = (n % 5).toString
        val expected = rows.reverseIterator.find(_.sku == key)
        index.get(key) == expected && index.join(Catalog.Request(key, 2)) == expected
      },
      "empty and duplicate keys" -> Prop {
        val p = Catalog.Product("tea", 200)
        Catalog.index(Vector.empty).get("tea").isEmpty &&
        Catalog.index(Vector(p.copy(cents = 1), p)).get("tea") == Some(p)
      },
      "quote widens before multiplying and misses stay empty" -> forAll { (n: Int) =>
        Catalog.quote(Catalog.Request("milk", n)) == Some(200L * n) &&
        Catalog.quote(Catalog.Request("unknown", n)).isEmpty
      }
    )

    def semigroup[A: Semigroup](name: String)(expected: (A, A) => A)(using Arbitrary[A]): RuleSet =
      val sg = Semigroup[A]
      new SimpleRuleSet(name,
        "combine and syntax" -> forAll { (x: A, y: A) =>
          sg.combine(x, y) == expected(x, y) && (x |+| y) == expected(x, y)
        },
        "associativity" -> forAll { (x: A, y: A, z: A) =>
          sg.combine(sg.combine(x, y), z) == sg.combine(x, sg.combine(y, z))
        },
        "builder and combineAllOption agree with left fold" -> forAll { (first: A, rest: List[A]) =>
          val builder = sg.newBuilder(first)
          rest.foreach(builder.addOne)
          val folded = rest.foldLeft(first)(sg.combine)
          builder.result() == folded &&
          sg.combineAllOption((first :: rest).iterator) == Some(folded) &&
          sg.combineAllOption(Iterator.empty).isEmpty
        }
      )

    def branch: RuleSet = new SimpleRuleSet("Branch",
      "success yields both values" -> forAll { (x: Int, y: Int) =>
        OrderImport.combinedUnits(Ok(x), Ok(y)) == x + y
      },
      "failure exits at the first error" -> forAll { (s: String, x: Int) =>
        OrderImport.combinedUnits(Err(s), Err(s + "!")) == s &&
        OrderImport.combinedUnits(Ok(x), Err(s)) == s
      }
    )

    def rebuild: RuleSet = new SimpleRuleSet("Rebuild",
      "text maps UTF-16 units in order" -> forAll { (s: String) =>
        OrderImport.skuCodes(s) == s.indices.map(i => s.charAt(i).toInt).toVector &&
        Rebuild.atLeast(s)('Z') == s.iterator.map(c => if c < 'Z' then 'Z' else c).toVector
      },
      "vector identity and composition" -> forAll { (xs: Vector[Int]) =>
        Rebuild.map(xs)(identity) == xs &&
        Rebuild.map(Rebuild.map(xs)(_.toLong))(_.toString) == Rebuild.map(xs)(_.toString)
      },
      "minimum is pointwise and idempotent" -> forAll { (xs: Vector[Int], min: Int) =>
        val ys = OrderImport.minimumOrder(xs, min)
        ys == xs.map(x => if x < min then min else x) && OrderImport.minimumOrder(ys, min) == ys
      }
    )

    def codec: RuleSet = new SimpleRuleSet("Codec",
      "typed round trips" -> forAll { (n: Int, b: Boolean) =>
        val flag: Either[Int, Boolean] = Codec.decode(Flag)(Flag.render(b))
        OrderImport.quantity(Count.render(n)) == Right(n) && flag == Right(b)
      },
      "registry normalizes both fields" -> forAll { (n: Int, b: Boolean) =>
        OrderImport.normalize(n.toString, if b then "TRUE" else "FALSE") ==
          List(Right(n.toString), Right(b.toString))
      },
      "errors retain field order and type" -> Prop {
        OrderImport.normalize("2147483648", "bad") == List(Left("invalid count"), Left(3)) &&
        OrderImport.normalize("007", "") == List(Right("7"), Left(0))
      }
    )

    private type R = Result[String, List[Int]]
    private def sample(n: Int): R = if n < 0 then Err(List(n)) else Ok(n.toString)

    val result = new SimpleRuleSet("Result",
      "combine, findOk and product associate" -> forAll { (x: Int, y: Int, z: Int) =>
        val a = sample(x)
        val b = sample(y)
        val c = sample(z)
        a.combine(b).combine(c) == a.combine(b.combine(c)) &&
        a.findOk(b).findOk(c) == a.findOk(b.findOk(c)) &&
        a.product(b).product(c).map { case ((i, j), k) => (i, (j, k)) } == a.product(b.product(c))
      },
      "applicative operations preserve left-to-right errors" -> forAll { (x: Int, y: Int) =>
        val a = sample(x)
        val b = sample(y)
        val errors = List(x, y).filter(_ < 0)
        val pair = if errors.isEmpty then Ok((x.toString, y.toString)) else Err(errors)
        val combined = pair.map((i, j) => i + j)
        a.product(b) == pair && b.ap(a.map(i => (j: String) => (i, j))) == pair &&
        a.map2(b)(_ + _) == combined && Result.map2(a, b)(_ + _) == combined &&
        a.combine(b) == combined && a.findOk(b) == (if errors.size == 2 then Err(errors) else a.orElse(b))
      },
      "record, acc and traverse preserve 0, 1, 2, 3 and subsequent errors" -> Prop {
        (0 to 5).forall { count =>
          val errors = (1 to count).toList.map(i => -i)
          val inputs = 0 :: errors.flatMap(i => List(i, 1))
          val expected = if errors.isEmpty then Ok(inputs.map(_.toString)) else Err(errors)
          val recorded = Result.accumulate[List[String], List[Int]] {
            errors.foreach(i => Result.accumulate.record(List(i)))
            inputs.map(_.toString)
          }
          val handles = Result.accumulate[List[String], List[Int]] {
            val pending = inputs.map(i => sample(i).acc)
            pending.map(_.ok)
          }
          val visited = List.newBuilder[Int]
          val traversed = Result.traverse(inputs.iterator) { i =>
            visited += i
            sample(i)
          }
          recorded == expected && handles == expected && traversed == expected &&
          visited.result() == inputs && Result.sequence(inputs.map(sample)) == expected
        }
      },
      "checkpoint stops after all errors recorded so far" -> Prop {
        val checked = Result.accumulate[Unit, List[Int]] {
          Result.accumulate.checkpoint[List[Int]]
          Result.accumulate.record(List(1))
          Result.accumulate.ensure(false, List(2))
          Result.accumulate.checkpoint[List[Int]]
          Result.accumulate.record(List(3))
        }
        checked == Err(List(1, 2))
      },
      "fail-fast scope and andThen skip work after the first error" -> Prop {
        val first = sample(-1)
        val direct = Result[String, List[Int]] {
          val value = first.bind
          sys.error(s"unexpected success: $value")
        }
        direct == first && first.andThen(_ => sys.error("unexpected continuation")) == first
      },
      "traverse and sequence preserve shape, iterator falls back to List" -> forAll { (xs: List[Int]) =>
        def success(i: Int): Result[Int, String] = Ok(i + 1)
        val expected = xs.map(_ + 1)
        val list: Result[List[Int], String] = Result.traverse(xs)(success)
        val vector: Result[Vector[Int], String] = Result.sequence(xs.toVector.map(success))
        val seq: Result[Seq[Int], String] = Result.traverse(xs: Seq[Int])(success)
        val set: Result[Set[Int], String] = Result.traverse(xs.toSet)(success)
        val iterator: Result[List[Int], String] = Result.traverse(xs.iterator)(success)
        list == Ok(expected) && vector == Ok(expected.toVector) && seq == Ok(expected) &&
        set == Ok(expected.toSet) && iterator == list
      },
      "traverseAll preserves vector shape on either branch" -> forAll { (xs: Vector[Int]) =>
        val errors = xs.filter(_ < 0)
        val result: Result[Vector[Int], Vector[Int]] = Result.traverseAll(xs) { i =>
          if i < 0 then Err(i) else Ok(i)
        }
        result == (if errors.isEmpty then Ok(xs) else Err(errors))
      }
    )

  include(Rules.semigroup[List[Int]]("List")(_ ++ _).all)
  include(Rules.semigroup[Vector[Int]]("Vector")(_ ++ _).all)
  include(Rules.semigroup[Seq[Int]]("Seq")(_ ++ _).all)
  include(Rules.semigroup[Set[Int]]("Set")(_ ++ _).all)
  include(Rules.semigroup[String]("String")(_ + _).all)
  include(Rules.semigroup[Unit]("Unit")((_, _) => ()).all)
  include(Rules.result.all)
  include(Rules.branch.all)
  include(Rules.rebuild.all)
  include(Rules.codec.all)
  include(Rules.parser.all)
  include(Rules.keyed.all)

  property("checkout combines totals and reports independent failures in order") = Prop {
    import lab1.app.{Checkout, Total}
    Checkout.batch(List(2, 3, 4)).map(Checkout.subtotal) == Ok(Some(Total(9, 1125))) &&
    Checkout.validate(0, -1, 0) == Err(Vector("units", "price", "stock")) &&
    Checkout.validate(9, 125, 8) == Err(Vector("insufficient stock")) &&
    Checkout.validate(8, 125, 8) == Ok(Total(8, 1000))
  }

  property("instance default builder preserves operand order") = forAll: (first: String, rest: List[String]) =>
    val sg = Semigroup.instance[String]((x, y) => y + x)
    val builder = sg.newBuilder(first)
    rest.foreach(builder.addOne)
    val expected = (first :: rest).reverse.mkString
    builder.result() == expected && sg.combineAllOption(first :: rest) == Some(expected)
