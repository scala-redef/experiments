//> using dep org.scala-js:scalajs-ir_2.13:1.23.0
//> using dep org.scala-native:nir_2.13:0.5.13

import java.nio.ByteBuffer
import java.nio.file.{Files, Path}
import org.scalajs.ir.Serializers
import scala.scalanative.io.VirtualDirectory
import scala.scalanative.nir.serialization.deserializeBinary
import scala.util.Using

@main def dump(directories: String*): Unit =
  require(directories.nonEmpty, "Usage: dump <directory> ...")
  for directory <- directories do
    val root = Path.of(directory)
    require(Files.isDirectory(root), s"Not a directory: $root")
    val source = VirtualDirectory.local(root)
    Using.resource(Files.walk(root)) { paths =>
      paths.filter(path => Files.isRegularFile(path)).forEach { path =>
        val name = path.getFileName.toString
        val output = path.resolveSibling(name + ".txt")
        if name.endsWith(".sjsir") then
          val tree = Serializers.deserialize(ByteBuffer.wrap(Files.readAllBytes(path)))
          Files.writeString(output, tree.show + "\n")
        else if name.endsWith(".nir") then
          val definitions = deserializeBinary(source, root.relativize(path))
          Files.writeString(output, definitions.map(_.show).mkString("\n\n") + "\n")
      }
    }
