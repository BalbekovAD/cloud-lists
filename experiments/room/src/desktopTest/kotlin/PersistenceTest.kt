package app.lists.probe

import androidx.room.Room
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.produceIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

private val existing = Item(1, "existing")
private val saved = Item(2, "committed")
private val expected = listOf(existing, saved)

private suspend fun verify(store: Store) {
    assertEquals(expected, store.items())
    assertEquals(listOf(Outbox(10, saved.id)), store.pending())
}

private suspend fun migrateAndSave(store: Store) = withTimeout(15_000) {
    val events = store.watch().produceIn(this)
    try {
        assertEquals(listOf(existing), events.receive())
        store.save(saved, 10)
        assertEquals(expected, events.receive())
        verify(store)
        val error = assertFailsWith<SQLiteException> { store.save(Item(3, "rollback"), 10) }
        assertTrue(error.message.orEmpty().contains("Outbox.operation"), error.message)
        verify(store)
    } finally {
        events.cancel()
    }
}

object ProbeProcess {
    @JvmStatic
    fun main(args: Array<String>) = runBlocking<Unit> {
        val (phase, path) = args
        if (phase == "migrate") {
            val connection = BundledSQLiteDriver().open(path)
            try {
                connection.execSQL("CREATE TABLE Item (id INTEGER NOT NULL PRIMARY KEY, label TEXT NOT NULL)")
                connection.execSQL("INSERT INTO Item VALUES (1, 'existing')")
                connection.execSQL("PRAGMA user_version=1")
            } finally {
                connection.close()
            }
        }
        val db = Room.databaseBuilder<ProbeDatabase>(path).openProbe()
        try {
            when (phase) {
                "migrate" -> migrateAndSave(db.store())
                "afterCommit" -> {
                    verify(db.store())
                    db.store().save(Item(5, "durable"), 11)
                    Runtime.getRuntime().halt(74)
                }
                "reopen" -> {
                    assertEquals(expected + Item(5, "durable"), db.store().items())
                    assertEquals(listOf(Outbox(10, 2), Outbox(11, 5)), db.store().pending())
                }
                "crash" -> {
                    verify(db.store())
                    db.useWriterConnection { writer ->
                        writer.immediateTransaction {
                            usePrepared("INSERT INTO Item VALUES (4, 'interrupted')") { it.step() }
                            Runtime.getRuntime().halt(73)
                        }
                    }
                }
                "recover" -> verify(db.store())
                else -> error("Unknown phase")
            }
        } finally {
            db.close()
        }
    }
}

class PersistenceTest {
    @Test
    fun restartAndRecover() {
        val dir = Files.createTempDirectory("room-probe-").toFile()
        try {
            val phases = linkedMapOf("migrate" to 0, "crash" to 73, "recover" to 0, "afterCommit" to 74, "reopen" to 0)
            for ((phase, exitCode) in phases) {
                val process = ProcessBuilder(
                    System.getProperty("java.home") + "/bin/java",
                    "-cp", System.getProperty("probe.classpath"),
                    ProbeProcess::class.java.name, phase, dir.resolve("probe.db").absolutePath
                ).inheritIO().start()
                try {
                    assertTrue(process.waitFor(45, TimeUnit.SECONDS), "Timeout: $phase")
                    assertEquals(exitCode, process.exitValue(), phase)
                    println("PASS $phase")
                } finally {
                    if (process.isAlive) process.destroyForcibly().waitFor()
                }
            }
        } finally {
            dir.deleteRecursively()
        }
    }
}
