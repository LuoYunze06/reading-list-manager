package io.github.luoyunze.readinglist.cli

object Usage {
    val TEXT = """
        reading-list-manager - a command-line reading list

        Usage: reading-list-manager <command> [options]

        Commands:
          add     --isbn <isbn> --title <text> --author <text> [--rating 1-5] [--tags a,b]
          list    [--status to_read|reading|finished|abandoned] [--tag <tag>] [--sort rating]
          show    --id <id>
          update  --id <id> [--isbn <isbn>] [--title <text>] [--author <text>] [--rating 1-5]
                  [--tags a,b] [--status <status>]
          remove  --id <id>
          search  --text <text>
          stats
          help

        Data is kept in ./books.json next to the working directory.
        Exit codes: 0 success, 1 invalid request, 2 storage failure.
    """.trimIndent()
}
