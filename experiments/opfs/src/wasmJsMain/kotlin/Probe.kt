import app.cash.sqldelight.Query
import app.cash.sqldelight.SuspendingTransacterImpl
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.worker.WebWorkerDriver
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import org.w3c.dom.Worker

private fun backend(): Worker = js("globalThis.dbWorker")
private fun receive(callback: (String) -> Unit): Unit = js("globalThis.receive(callback)")
private fun reply(value: String): Unit = js("globalThis.reply(value)")
private fun publish(): Unit = js("globalThis.publish()")
private fun changed(): Unit = js("globalThis.changed()")

private class Probe(private val db: WebWorkerDriver) : SuspendingTransacterImpl(db) {
    private suspend fun exec(sql: String) { db.execute(null, sql, 0).await() }
    private suspend fun scalar(sql: String) = db.executeQuery(null, sql, {
        check(it.next().value)
        QueryResult.Value(it.getString(0)!!)
    }, 0).await()

    init {
        db.addListener("item", listener = Query.Listener { changed() })
    }

    private suspend fun migrate() = transaction {
        exec("ALTER TABLE item ADD COLUMN bought INTEGER NOT NULL DEFAULT 0")
        exec("CREATE TABLE outbox(id INTEGER PRIMARY KEY REFERENCES item(id))")
        exec("PRAGMA user_version=2")
    }

    private suspend fun write(id: Int, mode: String) {
        transaction {
            exec("INSERT INTO item(id,name) VALUES($id,'item$id')")
            if (mode == "interrupt") {
                exec("UPDATE item SET name=zeroblob(524288) WHERE id=$id")
                reply("pending")
                suspendCoroutine<Unit> { }
            }
            exec("INSERT INTO outbox VALUES($id)")
            if (mode == "rollback") rollback()
            afterCommit {
                db.notifyListeners("item")
                publish()
            }
        }
    }

    suspend fun run(command: String): String {
        when (command.substringBefore(':')) {
            "seed" -> transaction {
                exec("CREATE TABLE item(id INTEGER PRIMARY KEY,name TEXT NOT NULL)")
                exec("INSERT INTO item VALUES(0,'seed')")
                exec("PRAGMA user_version=1")
            }
            "migrate" -> migrate()
            "version" -> return scalar("PRAGMA user_version")
            "notify" -> db.notifyListeners("item")
            "write", "rollback", "interrupt" -> write(command.substringAfter(':').toInt(),command.substringBefore(':'))
            "check" -> {
                check(scalar("PRAGMA integrity_check") == "ok")
                check(scalar("PRAGMA user_version") == "2")
                check(scalar("SELECT name FROM item WHERE id=0 AND bought=0") == "seed")
                val items = scalar("SELECT coalesce(group_concat(id,','),'') FROM (SELECT id FROM item WHERE id>0 ORDER BY id)")
                val queue = scalar("SELECT coalesce(group_concat(id,','),'') FROM (SELECT id FROM outbox ORDER BY id)")
                check(items == queue)
                return "ids=$items"
            }
            else -> error("Invalid command")
        }
        return "ok"
    }
}

suspend fun main() {
    val probe = Probe(WebWorkerDriver(backend()))
    while (true) {
        val command = suspendCoroutine<String> { continuation -> receive { continuation.resume(it) } }
        val value = try {
            probe.run(command)
        } catch (failure: Throwable) {
            "error: ${failure.message}"
        }
        reply(value)
    }
}
