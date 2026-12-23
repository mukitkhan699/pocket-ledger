#!/usr/bin/env python3
"""CI-only SQLite migration verification for Pocket Ledger.

Run by GitHub Actions only; local Gradle/Android builds are prohibited.
This script builds an in-memory version-1 database, applies the exact SQL
extracted from DatabaseHelper.migrateToVersion2() and
DatabaseHelper.migrateToVersion3(), and verifies that financial data is
preserved through the local-only migration while sync tables and sync
columns are removed. It also applies the exact fresh-schema SQL from
DatabaseHelper.onCreate().
"""

import re
import sqlite3
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HELPER = ROOT / "app/src/main/java/com/zunari/pocketledger/database/DatabaseHelper.java"


def extract_sql(method_name):
    source = HELPER.read_text(encoding="utf-8")
    match = re.search(r"void " + method_name + r"\([^)]*\)\s*\{", source)
    if not match:
        raise SystemExit("method not found: " + method_name)
    start = match.end()
    depth = 1
    index = start
    while index < len(source) and depth:
        if source[index] == "{":
            depth += 1
        elif source[index] == "}":
            depth -= 1
        index += 1
    if depth:
        raise SystemExit("unbalanced braces in method: " + method_name)
    body = source[start:index - 1]
    calls = re.findall(r"db\.execSQL\((.*?)\);", body, re.S)
    statements = []
    for call in calls:
        parts = re.findall(r'"((?:[^"\\]|\\.)*)"', call, re.S)
        statements.append("".join(p.replace('\\"', '"').replace("\\\\", "\\") for p in parts))
    if not statements:
        raise SystemExit("no SQL statements extracted from method: " + method_name)
    return statements


def rows(cursor, query):
    return cursor.execute(query).fetchall()


def main():
    fresh_sql = extract_sql("onCreate")
    migration_v2_sql = extract_sql("migrateToVersion2")
    migration_v3_sql = extract_sql("migrateToVersion3")
    print(f"fresh statements: {len(fresh_sql)}; "
          f"migration v2 statements: {len(migration_v2_sql)}; "
          f"migration v3 statements: {len(migration_v3_sql)}")

    # --- Version 1 seed schema (the schema a v1 database has) ---------------
    conn = sqlite3.connect(":memory:")
    conn.execute("PRAGMA foreign_keys=ON")
    cursor = conn.cursor()
    cursor.executescript("""
CREATE TABLE profiles (id TEXT PRIMARY KEY,user_id TEXT NOT NULL UNIQUE,email TEXT,full_name TEXT,created_at TEXT NOT NULL,updated_at TEXT NOT NULL,deleted INTEGER NOT NULL DEFAULT 0);
CREATE TABLE categories (id TEXT PRIMARY KEY,user_id TEXT NOT NULL,name TEXT NOT NULL,type TEXT NOT NULL CHECK(type IN ('income','expense')),icon TEXT,color TEXT,is_default INTEGER NOT NULL DEFAULT 0,is_food INTEGER NOT NULL DEFAULT 0,created_at TEXT NOT NULL,updated_at TEXT NOT NULL,deleted INTEGER NOT NULL DEFAULT 0,FOREIGN KEY(user_id) REFERENCES profiles(id) ON DELETE CASCADE);
CREATE UNIQUE INDEX ux_categories_user_name ON categories(user_id, name) WHERE deleted = 0;
CREATE INDEX ix_categories_user_type ON categories(user_id, type, deleted);
CREATE TABLE meal_settings (id TEXT PRIMARY KEY,user_id TEXT NOT NULL UNIQUE,morning_minor INTEGER NOT NULL DEFAULT 2750,lunch_minor INTEGER NOT NULL DEFAULT 5500,dinner_minor INTEGER NOT NULL DEFAULT 5500,auto_generate INTEGER NOT NULL DEFAULT 1,created_at TEXT NOT NULL,updated_at TEXT NOT NULL,deleted INTEGER NOT NULL DEFAULT 0,FOREIGN KEY(user_id) REFERENCES profiles(id) ON DELETE CASCADE);
CREATE TABLE meal_entries (id TEXT PRIMARY KEY,user_id TEXT NOT NULL,meal_date TEXT NOT NULL,meal_type TEXT NOT NULL CHECK(meal_type IN ('MORNING','LUNCH','DINNER')),amount_minor INTEGER NOT NULL CHECK(amount_minor >= 0),state TEXT NOT NULL CHECK(state IN ('PLANNED','CONSUMED','SKIPPED')),notes TEXT,created_at TEXT NOT NULL,updated_at TEXT NOT NULL,deleted INTEGER NOT NULL DEFAULT 0,FOREIGN KEY(user_id) REFERENCES profiles(id) ON DELETE CASCADE);
CREATE UNIQUE INDEX ux_meal_user_date_type ON meal_entries(user_id, meal_date, meal_type) WHERE deleted = 0;
CREATE INDEX ix_meal_user_date ON meal_entries(user_id, meal_date, deleted);
CREATE TABLE transactions (id TEXT PRIMARY KEY,user_id TEXT NOT NULL,type TEXT NOT NULL CHECK(type IN ('income','expense')),category_id TEXT,description TEXT,notes TEXT,amount_minor INTEGER NOT NULL CHECK(amount_minor > 0),occurred_at TEXT NOT NULL,meal_entry_id TEXT,created_at TEXT NOT NULL,updated_at TEXT NOT NULL,deleted INTEGER NOT NULL DEFAULT 0,FOREIGN KEY(user_id) REFERENCES profiles(id) ON DELETE CASCADE,FOREIGN KEY(category_id) REFERENCES categories(id) ON DELETE SET NULL,FOREIGN KEY(meal_entry_id) REFERENCES meal_entries(id) ON DELETE SET NULL);
CREATE INDEX ix_tx_user_date ON transactions(user_id, occurred_at, deleted);
CREATE INDEX ix_tx_user_type ON transactions(user_id, type, deleted);
CREATE INDEX ix_tx_category ON transactions(user_id, category_id, deleted);
CREATE UNIQUE INDEX ux_tx_meal ON transactions(meal_entry_id) WHERE meal_entry_id IS NOT NULL AND deleted = 0;
CREATE TABLE loans (id TEXT PRIMARY KEY,user_id TEXT NOT NULL,direction TEXT NOT NULL CHECK(direction IN ('BORROWED','LENT')),person_name TEXT NOT NULL,principal_minor INTEGER NOT NULL CHECK(principal_minor > 0),loan_date TEXT NOT NULL,description TEXT,created_at TEXT NOT NULL,updated_at TEXT NOT NULL,deleted INTEGER NOT NULL DEFAULT 0,FOREIGN KEY(user_id) REFERENCES profiles(id) ON DELETE CASCADE);
CREATE INDEX ix_loans_user ON loans(user_id, direction, deleted);
CREATE TABLE loan_repayments (id TEXT PRIMARY KEY,user_id TEXT NOT NULL,loan_id TEXT NOT NULL,amount_minor INTEGER NOT NULL CHECK(amount_minor > 0),repayment_date TEXT NOT NULL,notes TEXT,created_at TEXT NOT NULL,updated_at TEXT NOT NULL,deleted INTEGER NOT NULL DEFAULT 0,FOREIGN KEY(user_id) REFERENCES profiles(id) ON DELETE CASCADE,FOREIGN KEY(loan_id) REFERENCES loans(id) ON DELETE CASCADE);
CREATE INDEX ix_repayments_loan ON loan_repayments(loan_id, deleted);
CREATE INDEX ix_repayments_user ON loan_repayments(user_id, repayment_date, deleted);
CREATE TABLE user_settings (id TEXT PRIMARY KEY,user_id TEXT NOT NULL UNIQUE,theme TEXT NOT NULL DEFAULT 'dark',notifications_enabled INTEGER NOT NULL DEFAULT 1,auto_sync_enabled INTEGER NOT NULL DEFAULT 1,last_sync_at TEXT,created_at TEXT NOT NULL,updated_at TEXT NOT NULL,deleted INTEGER NOT NULL DEFAULT 0,FOREIGN KEY(user_id) REFERENCES profiles(id) ON DELETE CASCADE);
CREATE TABLE sync_metadata (id TEXT PRIMARY KEY,user_id TEXT NOT NULL,table_name TEXT NOT NULL,last_pulled_at TEXT,updated_at TEXT NOT NULL,UNIQUE(user_id, table_name));
CREATE TABLE sync_queue (id TEXT PRIMARY KEY,user_id TEXT NOT NULL,table_name TEXT NOT NULL,record_id TEXT NOT NULL,operation TEXT NOT NULL DEFAULT 'UPSERT',payload TEXT,attempts INTEGER NOT NULL DEFAULT 0,last_error TEXT,created_at TEXT NOT NULL,UNIQUE(table_name, record_id));
CREATE INDEX ix_queue_user ON sync_queue(user_id, created_at);
CREATE TABLE sync_conflicts (id TEXT PRIMARY KEY,user_id TEXT NOT NULL,table_name TEXT NOT NULL,record_id TEXT NOT NULL,local_payload TEXT,server_payload TEXT,created_at TEXT NOT NULL);
CREATE INDEX ix_conflicts_user ON sync_conflicts(user_id, created_at);
""")

    # Seed version-1 data across financial, meal, and sync tables.
    cursor.execute("INSERT INTO profiles VALUES ('u1','u1','a@example.com','A','t0','t0',0)")
    cursor.execute("INSERT INTO categories VALUES ('c1','u1','Food','expense','food','#fff',1,1,'t0','t0',0)")
    cursor.execute("INSERT INTO meal_settings VALUES ('ms1','u1',2750,5500,5500,1,'t0','t0',0)")
    cursor.execute("INSERT INTO meal_entries VALUES ('me1','u1','2026-01-01','LUNCH',5500,'CONSUMED','note','t0','t0',0)")
    cursor.execute("INSERT INTO transactions VALUES ('t1','u1','expense','c1','Lunch','n',5500,'2026-01-01T06:00:00.000Z','me1','t0','t0',0)")
    cursor.execute("INSERT INTO transactions VALUES ('t2','u1','income',NULL,'Salary',NULL,100000,'2026-01-05T06:00:00.000Z',NULL,'t0','t0',0)")
    cursor.execute("INSERT INTO loans VALUES ('l1','u1','LENT','Bob',10000,'2026-01-02',NULL,'t0','t0',0)")
    cursor.execute("INSERT INTO loan_repayments VALUES ('r1','u1','l1',5000,'2026-01-03',NULL,'t0','t0',0)")
    cursor.execute("INSERT INTO user_settings VALUES ('us1','u1','light',1,0,'t1','t0','t1',0)")
    for table in ("meal_settings", "meal_entries", "transactions", "user_settings"):
        cursor.execute("INSERT INTO sync_metadata VALUES (?,?,?,?,?)", ("sm-" + table, "u1", table, "t0", "t0"))
        cursor.execute("INSERT INTO sync_queue VALUES (?,?,?,?,?,?,?,?,?)", ("q-" + table, "u1", table, "x", "UPSERT", None, 0, None, "t0"))
        cursor.execute("INSERT INTO sync_conflicts VALUES (?,?,?,?,?,?,?)", ("cf-" + table, "u1", table, "x", "{}", "{}", "t0"))
    conn.commit()

    # Apply the full upgrade path: v1 -> v2 -> v3.
    conn.execute("BEGIN")
    for statement in migration_v2_sql:
        cursor.execute(statement)
    for statement in migration_v3_sql:
        cursor.execute(statement)
    conn.commit()

    expected_transactions = [
        ("t1", "u1", "expense", "c1", "Lunch", "n", 5500, "2026-01-01T06:00:00.000Z", "t0", "t0", 0),
        ("t2", "u1", "income", None, "Salary", None, 100000, "2026-01-05T06:00:00.000Z", "t0", "t0", 0),
    ]
    assert rows(cursor, "SELECT id,user_id,type,category_id,description,notes,amount_minor,occurred_at,created_at,updated_at,deleted FROM transactions ORDER BY id") == expected_transactions
    assert rows(cursor, "SELECT * FROM transactions ORDER BY id") == expected_transactions
    # Meal link column was dropped when transactions was rebuilt.
    assert [row[1] for row in rows(cursor, "PRAGMA table_info(transactions)")] == [
        "id", "user_id", "type", "category_id", "description", "notes",
        "amount_minor", "occurred_at", "created_at", "updated_at", "deleted",
    ]
    # user_settings keeps theme only; sync columns are gone.
    assert [row[1] for row in rows(cursor, "PRAGMA table_info(user_settings)")] == [
        "id", "user_id", "theme", "created_at", "updated_at", "deleted",
    ]
    assert rows(cursor, "SELECT id,user_id,theme,created_at,updated_at,deleted FROM user_settings") == [
        ("us1", "u1", "light", "t0", "t1", 0)
    ]
    # Retired meal tables and their indexes are gone.
    assert rows(cursor, "SELECT name FROM sqlite_master WHERE type='table' AND name IN ('meal_settings','meal_entries')") == []
    assert rows(cursor, "SELECT name FROM sqlite_master WHERE type='index' AND name IN ('ux_tx_meal','ux_meal_user_date_type','ix_meal_user_date')") == []
    indexes = [row[0] for row in rows(cursor, "SELECT name FROM sqlite_master WHERE type='index' AND name IN ('ix_tx_user_date','ix_tx_user_type','ix_tx_category')")]
    assert sorted(indexes) == ["ix_tx_category", "ix_tx_user_date", "ix_tx_user_type"]
    # All sync tables are dropped.
    assert rows(cursor, "SELECT name FROM sqlite_master WHERE type='table' AND name IN ('sync_metadata','sync_queue','sync_conflicts')") == []
    # Financial data survives.
    assert rows(cursor, "SELECT COUNT(*) FROM categories") == [(1,)]
    assert rows(cursor, "SELECT COUNT(*) FROM transactions") == [(2,)]
    assert rows(cursor, "SELECT COUNT(*) FROM loans") == [(1,)]
    assert rows(cursor, "SELECT COUNT(*) FROM loan_repayments") == [(1,)]
    assert rows(cursor, "SELECT COUNT(*) FROM profiles") == [(1,)]

    # Verify foreign keys still work after rebuilding transactions.
    try:
        cursor.execute("INSERT INTO transactions VALUES ('bad','missing-user','expense',NULL,'x',NULL,100,'t','t','t',0)")
        raise SystemExit("FK check did not fail")
    except sqlite3.IntegrityError:
        pass

    # Verify a fresh install creates the exact version-3 (local-only) schema.
    fresh_conn = sqlite3.connect(":memory:")
    fresh_conn.execute("PRAGMA foreign_keys=ON")
    fresh_cursor = fresh_conn.cursor()
    for statement in fresh_sql:
        fresh_cursor.execute(statement)
    fresh_conn.commit()
    tables = {row[0] for row in rows(fresh_cursor, "SELECT name FROM sqlite_master WHERE type='table'")}
    assert tables == {
        "profiles", "categories", "transactions", "loans", "loan_repayments",
        "user_settings",
    }, tables
    assert [row[1] for row in rows(fresh_cursor, "PRAGMA table_info(transactions)")] == [
        "id", "user_id", "type", "category_id", "description", "notes",
        "amount_minor", "occurred_at", "created_at", "updated_at", "deleted",
    ]
    assert [row[1] for row in rows(fresh_cursor, "PRAGMA table_info(user_settings)")] == [
        "id", "user_id", "theme", "created_at", "updated_at", "deleted",
    ]
    print("MIGRATION AND FRESH SCHEMA TESTS PASSED")


if __name__ == "__main__":
    try:
        main()
    except AssertionError as exc:
        print(f"MIGRATION TEST FAILED: {exc}", file=sys.stderr)
        raise
