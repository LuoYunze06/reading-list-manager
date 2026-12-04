package io.github.luoyunze.readinglist

import io.github.luoyunze.readinglist.cli.Cli
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    exitProcess(Cli().run(args))
}
