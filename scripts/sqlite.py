import sqlite3
import tempfile
from pathlib import Path
from contextlib import closing

with tempfile.TemporaryDirectory() as root:
    path = Path(root) / "probe.db"
    with closing(sqlite3.connect(path)) as db:
        db.executescript("""
            CREATE TABLE item(id INTEGER PRIMARY KEY);
            PRAGMA user_version=1;
        """)
        db.executescript("""
            BEGIN;
            CREATE TABLE outbox(id INTEGER PRIMARY KEY REFERENCES item);
            PRAGMA user_version=2;
            COMMIT;
        """)
        with db:
            db.execute("INSERT INTO item VALUES (1)")
            db.execute("INSERT INTO outbox VALUES (1)")
        try:
            with db:
                db.execute("INSERT INTO item VALUES (2)")
                db.execute("INSERT INTO outbox VALUES (1)")
        except sqlite3.IntegrityError:
            pass
        else:
            raise AssertionError("Expected rollback")
    with closing(sqlite3.connect(path)) as db:
        assert db.execute("PRAGMA user_version").fetchone() == (2,)
        for table in ("item", "outbox"):
            assert db.execute(f"SELECT * FROM {table}").fetchall() == [(1,)]
        print("PASS SQLite", sqlite3.sqlite_version, "migration, atomic outbox, rollback, reopen")
