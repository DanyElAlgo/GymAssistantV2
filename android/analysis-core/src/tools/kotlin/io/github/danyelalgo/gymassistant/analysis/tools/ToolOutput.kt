package io.github.danyelalgo.gymassistant.analysis.tools

import java.io.FileDescriptor
import java.io.FileOutputStream
import java.io.PrintStream

/** Standard output in UTF-8, whatever the console's code page, so the tools' tables keep their `°`. */
internal val utf8Out = PrintStream(FileOutputStream(FileDescriptor.out), true, Charsets.UTF_8)
