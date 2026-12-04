package io.github.luoyunze.readinglist.persistence

import io.github.luoyunze.readinglist.domain.ReadingList
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/** Any failure to read or replace the data file; mapped to exit code 2 by the command layer. */
class StorageException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Reads and replaces `books.json`.
 *
 * Two decisions worth defending at a demonstration: writes go to a temporary file in the
 * same directory and are then moved into place, so an interrupted save cannot leave a
 * half-written list; and a file that will not parse is moved aside and reported rather
 * than deleted, because a corrupt file is still the user's data.
 */
class BookStore(private val path: Path) {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = false
    }

    fun load(): ReadingList {
        if (Files.notExists(path)) return ReadingList()
        val stored = read()
        if (stored.schemaVersion != StoredList.SCHEMA_VERSION) {
            throw StorageException(
                "$path uses schema version ${stored.schemaVersion}, expected ${StoredList.SCHEMA_VERSION}"
            )
        }
        return ReadingList(stored.books.map { it.toBook() })
    }

    fun save(list: ReadingList) {
        val stored = StoredList(StoredList.SCHEMA_VERSION, list.all().map { StoredBook.from(it) })
        val directory = path.toAbsolutePath().parent ?: Path.of(".")
        try {
            Files.createDirectories(directory)
            val temporary = Files.createTempFile(directory, "books", ".json.tmp")
            Files.writeString(temporary, json.encodeToString(StoredList.serializer(), stored))
            replace(temporary, path)
        } catch (e: IOException) {
            throw StorageException("cannot write $path: ${e.message}", e)
        }
    }

    private fun read(): StoredList {
        val text = try {
            Files.readString(path)
        } catch (e: IOException) {
            throw StorageException("cannot read $path: ${e.message}", e)
        }
        return try {
            json.decodeFromString(StoredList.serializer(), text)
        } catch (e: SerializationException) {
            throw StorageException("$path is not valid JSON; the file was kept as ${quarantine()}", e)
        }
    }

    private fun quarantine(): Path {
        val backup = path.resolveSibling("${path.fileName}.corrupt-${System.currentTimeMillis()}")
        try {
            Files.move(path, backup, StandardCopyOption.REPLACE_EXISTING)
        } catch (e: IOException) {
            throw StorageException("cannot move $path aside: ${e.message}", e)
        }
        return backup
    }

    private fun replace(temporary: Path, target: Path) {
        val outcome = runCatching {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }
        val failure = outcome.exceptionOrNull() ?: return
        if (failure !is AtomicMoveNotSupportedException) {
            throw StorageException("cannot replace $target: ${failure.message}", failure)
        }
        // Some file systems (network shares, containers) cannot rename atomically.
        Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
    }
}
