"""Hold the given declaration constant across encodings, then vary it within each."""
import json
import os
from pathlib import Path
import tempfile

from export import compiler_args, run, write


def probe(variant, evidence):
    module = Path('out', variant, 'raw/jvm')
    flags = json.loads((module / 'scalacOptions.json').read_text())['value']
    compiler = compiler_args(module)
    cp = compiler[-1] + os.pathsep + str(module / 'compile.dest/classes')
    source = f'''package lab1.probe
import lab1.{variant}.data.Result
import lab1.{variant}.typeclass.Semigroup

object Dispatch:
  given concrete: {evidence}:
    def combine(x: Vector[String], y: Vector[String]): Vector[String] = x ++ y

  def widened: {evidence} = concrete
  type R = Result[String, Vector[String]]
  def named(a: R, b: R): R = a.map2(b)(_ + _)(using concrete)
  def abstracted(a: R, b: R): R = a.map2(b)(_ + _)(using widened)
'''
    with tempfile.TemporaryDirectory() as tmp:
        file = Path(tmp, 'Dispatch.scala')
        file.write_text(source)
        run(*compiler, 'dotty.tools.dotc.Main', *flags, '-classpath', cp, '-d', tmp, file)
        text = run('javap', '-p', '-c', Path(tmp, 'lab1/probe/Dispatch$.class'))
        dest = Path('jvm', variant, 'dispatch')
        write(dest / 'Dispatch.scala', source)
        write(dest / 'instructions.txt', text)
        print(variant, *(s.strip() for s in text.splitlines() if '.combine:' in s), sep='\n')


probe('typeparam', 'Semigroup[Vector[String]]')
probe('trackedparam', 'Vector[String] is Semigroup')
