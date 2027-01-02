import contextlib
import io
import os
import re
import shutil
import sqlite3
import stat
import sys
import tempfile
import unittest
import uuid
from pathlib import Path
from unittest import mock

SCRIPT_DIR = Path(__file__).resolve().parent
sys.path.insert(0, str(SCRIPT_DIR))

import clearly_sync as sync  # noqa: E402

SCHEMA = sync.load_schema()
SCHEMA_V6 = sync.load_schema(version=6)
SCHEMA_V5 = sync.load_schema(version=5)
SCHEMA_V4 = sync.load_schema(version=4)
SCHEMA_V3 = sync.load_schema(version=3)
REMOTE_PATTERN = re.compile(r"cache/clearly-sync-[0-9a-f]+\.db")


def sample_rows(
    loan_remaining=900,
    card_balance=500,
    recurring_amount=100,
    payment_amount=50,
    total_installments=None,
    loan_bank=None,
    card_bank=None,
    card_closing_day=None,
    card_invoices=None,
    ledger_entries=None,
    ledger_accounts=None,
):
    loan = {
        "id": 1,
        "name": "Empréstimo",
        "type": "MORTGAGE",
        "principal": 1000,
        "remaining": loan_remaining,
        "apr": 0.05,
        "monthlyPayment": 100,
        "dueDay": 10,
        "termMonthsLeft": 9,
        "autopay": 0,
        "dueDate": 20000,
        "muted": 0,
        "trackedSince": None,
    }
    if total_installments is not None:
        loan["totalInstallments"] = total_installments
    if loan_bank is not None:
        loan["bank"] = loan_bank
    card = {
        "id": 1,
        "name": "Cartão",
        "network": "VISA",
        "last4": "1234",
        "balance": card_balance,
        "creditLimit": 2000,
        "minPayment": 50,
        "dueDate": 20010,
        "apr": 0.1,
        "dueDay": 5,
        "muted": 0,
        "trackedSince": None,
    }
    if card_bank is not None:
        card["bank"] = card_bank
    if card_closing_day is not None:
        card["closingDay"] = card_closing_day
    if card_invoices is not None:
        card["invoices"] = card_invoices
    rows = {
        "loans": [loan],
        "cards": [card],
        "recurring": [
            {
                "id": 1,
                "name": "Assinatura",
                "category": "Lazer",
                "amount": recurring_amount,
                "frequency": "MONTHLY",
                "nextDueDate": 20020,
                "active": 1,
                "anchorDay": 20,
                "muted": 0,
                "amountMode": "FIXED",
                "confirmedAmount": None,
            }
        ],
        "payments": [
            {
                "id": 1,
                "sourceType": "LOAN",
                "sourceId": 1,
                "amount": payment_amount,
                "date": 19990,
                "dueDate": 20000,
                "principalPaid": 40,
                "method": None,
                "cardId": None,
            }
        ],
        "setup": [{"id": 1}],
    }
    if ledger_entries is not None:
        rows[sync.LEDGER_TABLE] = ledger_entries
    if ledger_accounts is not None:
        rows[sync.LEDGER_ACCOUNTS_TABLE] = ledger_accounts
    return rows


def table_schema(name, schema=None):
    schema = schema or SCHEMA
    return next(table for table in schema.tables if table.name == name)


def make_table_rows(table_name, schema=SCHEMA, seed=1, count=1):
    table = table_schema(table_name, schema)
    column_types = {}
    for column in table.columns:
        match = re.search(
            rf"`{re.escape(column)}`\s+([A-Za-z]+)", table.create_sql
        )
        column_types[column] = match.group(1).upper() if match else "TEXT"
    rows = []
    for index in range(1, count + 1):
        row = {}
        for column in table.columns:
            if column == sync.LEDGER_ID_COLUMN:
                row[column] = index
            elif column_types[column] == "INTEGER":
                row[column] = seed * 100 + index
            elif column_types[column] == "REAL":
                row[column] = float(seed * 100 + index)
            elif column_types[column] == "BLOB":
                row[column] = f"ledger-{seed}-{index}".encode("ascii")
            else:
                row[column] = f"ledger-{seed}-{index}"
        rows.append(row)
    return rows


def make_ledger_rows(schema=SCHEMA, seed=1, count=1):
    return make_table_rows(sync.LEDGER_TABLE, schema, seed, count)


def make_ledger_account_rows(schema=SCHEMA, seed=1, count=1):
    return make_table_rows(sync.LEDGER_ACCOUNTS_TABLE, schema, seed, count)


def table_values(path, table_name, order_column):
    conn = sqlite3.connect(str(path))
    try:
        return conn.execute(
            f"SELECT * FROM {sync.quote_ident(table_name)} "
            f"ORDER BY {sync.quote_ident(order_column)}"
        ).fetchall()
    finally:
        conn.close()


def ledger_values(path):
    return table_values(path, sync.LEDGER_TABLE, "id")


def ledger_account_values(path):
    return table_values(path, sync.LEDGER_ACCOUNTS_TABLE, "name")


def make_db(
    path,
    rows=None,
    user_version=None,
    identity=None,
    table_overrides=None,
    schema=None,
):
    schema = schema or SCHEMA
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    if path.exists():
        path.unlink()
    conn = sqlite3.connect(str(path))
    try:
        for table in schema.tables:
            if table_overrides and table.name in table_overrides:
                create_sql = table_overrides[table.name]
            else:
                create_sql = table.create_sql.replace("${TABLE_NAME}", table.name)
            conn.execute(create_sql)
        conn.execute(
            "CREATE TABLE IF NOT EXISTS room_master_table "
            "(id INTEGER PRIMARY KEY, identity_hash TEXT)"
        )
        conn.execute(
            "INSERT OR REPLACE INTO room_master_table (id, identity_hash) VALUES (42, ?)",
            (identity or schema.identity_hash,),
        )
        conn.execute(f"PRAGMA user_version = {schema.version if user_version is None else user_version}")
        for table_name, table_rows in (rows or {}).items():
            for row in table_rows:
                columns = list(row)
                quoted = ", ".join(sync.quote_ident(column) for column in columns)
                placeholders = ", ".join("?" for _ in columns)
                conn.execute(
                    f"INSERT INTO {sync.quote_ident(table_name)} ({quoted}) VALUES ({placeholders})",
                    [row[column] for column in columns],
                )
        conn.commit()
    finally:
        conn.close()
    os.chmod(path, 0o600)
    return path


def replace_db(path, rows, schema=None):
    path = Path(path)
    if path.exists():
        path.unlink()
    return make_db(path, rows, schema=schema)


def update_db(path, sql, parameters=()):
    conn = sqlite3.connect(str(path))
    try:
        conn.execute(sql, parameters)
        conn.commit()
    finally:
        conn.close()


def db_info(path, schema=None):
    return sync.inspect_database(Path(path), schema or SCHEMA, SCHEMA_V3)


def loan_total_installments(path):
    conn = sqlite3.connect(str(path))
    try:
        return conn.execute("SELECT totalInstallments FROM loans WHERE id = 1").fetchone()[0]
    finally:
        conn.close()


def bank_value(path, table):
    conn = sqlite3.connect(str(path))
    try:
        return conn.execute(
            f"SELECT bank FROM {sync.quote_ident(table)} WHERE id = 1"
        ).fetchone()[0]
    finally:
        conn.close()


def card_billing_values(path):
    conn = sqlite3.connect(str(path))
    try:
        return conn.execute(
            "SELECT closingDay, invoices FROM cards WHERE id = 1"
        ).fetchone()
    finally:
        conn.close()


class FakeAndroid:
    def __init__(self, db_path, workdir, running=False):
        self.db_path = Path(db_path)
        self.workdir = Path(workdir)
        self.workdir.mkdir(parents=True, exist_ok=True)
        self.running = running
        self.apply_calls = []

    def pull_snapshot(self):
        destination = self.workdir / f"pull-{uuid.uuid4().hex}.db"
        sync.backup_database(self.db_path, destination)
        try:
            return destination.read_bytes()
        finally:
            if destination.exists():
                destination.unlink()

    def apply_snapshots(self, old_snapshot, new_snapshot, sql_builder):
        self.apply_calls.append((old_snapshot, new_snapshot))
        work = self.workdir / f"apply-{uuid.uuid4().hex}"
        work.mkdir()
        old_path = work / "old.db"
        new_path = work / "new.db"
        current_path = work / "current.db"
        old_path.write_bytes(old_snapshot)
        new_path.write_bytes(new_snapshot)
        shutil.copyfile(self.db_path, current_path)
        script = sql_builder(str(old_path), str(new_path))
        conn = sqlite3.connect(str(current_path))
        try:
            conn.executescript(script)
            conn.commit()
        except sqlite3.Error as exc:
            raise sync.SyncError(f"falha simulada ao aplicar no Android: {exc}") from exc
        finally:
            conn.close()
        shutil.copyfile(current_path, self.db_path)

    def is_app_running(self):
        return self.running


class FakeAdb:
    def __init__(self, devices_output, serialno="ABC123", getprop_rc=0):
        self.devices_output = devices_output
        self.serialno = serialno
        self.getprop_rc = getprop_rc
        self.calls = []

    def run(self, args, stdin=None):
        self.calls.append(list(args))
        if list(args) == ["devices", "-l"]:
            return sync.CommandResult(0, self.devices_output.encode("utf-8"), b"")
        if len(args) >= 3 and args[0] == "-s" and list(args[2:]) == ["shell", "getprop", "ro.serialno"]:
            return sync.CommandResult(
                self.getprop_rc, (self.serialno + "\n").encode("utf-8"), b""
            )
        return sync.CommandResult(1, b"", b"comando inesperado")


class FakeShellAdb:
    def __init__(self, snapshot=b"snapshot"):
        self.snapshot = snapshot
        self.calls = []

    def run(self, args, stdin=None):
        args = list(args)
        self.calls.append((args, stdin))
        if len(args) >= 3 and args[2] == "exec-out":
            return sync.CommandResult(0, self.snapshot, b"")
        if len(args) >= 3 and args[2] == "shell":
            return sync.CommandResult(0, b"", b"")
        return sync.CommandResult(1, b"", b"comando inesperado")


class TempDirTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)


class DiscoveryTest(TempDirTest):
    def test_prefers_usb_when_both_are_available(self):
        devices = (
            "List of devices attached\n"
            "ABC123\tdevice usb:1-1\n"
            "adb-ABC123-suffix._adb-tls-connect._tcp\tdevice\n"
        )
        adb = FakeAdb(devices)
        self.assertEqual(sync.discover_target("ABC123", adb), "ABC123")
        self.assertIn(["-s", "ABC123", "shell", "getprop", "ro.serialno"], adb.calls)

    def test_uses_paired_mdns_when_usb_is_absent(self):
        service = "adb-ABC123-suffix._adb-tls-connect._tcp"
        adb = FakeAdb(f"List of devices attached\n{service}\tdevice\n")
        self.assertEqual(sync.discover_target("ABC123", adb), service)

    def test_rejects_mismatched_hardware_serial(self):
        adb = FakeAdb("List of devices attached\nABC123\tdevice\n", serialno="OTHER")
        with self.assertRaises(sync.SyncError) as caught:
            sync.discover_target("ABC123", adb)
        self.assertTrue(caught.exception.fatal)

    def test_reports_missing_device_as_transient(self):
        adb = FakeAdb("List of devices attached\n")
        with self.assertRaises(sync.SyncError) as caught:
            sync.discover_target("ABC123", adb)
        self.assertFalse(caught.exception.fatal)

    def test_cli_requires_alphanumeric_serial(self):
        with contextlib.redirect_stderr(io.StringIO()):
            with self.assertRaises(SystemExit):
                sync.parse_args(["--serial", "ABC-123"])
            with self.assertRaises(SystemExit):
                sync.parse_args([])

    def test_cli_accepts_once_and_interval(self):
        args = sync.parse_args(["--serial", "ABC123", "--once", "--interval", "5"])
        self.assertTrue(args.once)
        self.assertEqual(args.interval, 5)


class AndroidSnapshotCleanupTest(TempDirTest):
    def shell_commands(self, adb):
        return [
            args[-1]
            for args, _ in adb.calls
            if len(args) >= 3 and args[2] == "shell"
        ]

    def test_pull_uses_readonly_and_cleans_remote_sidecars(self):
        adb = FakeShellAdb(b"conteudo")
        device = sync.AdbDevice(adb, "ABC123")
        self.assertEqual(device.pull_snapshot(), b"conteudo")
        commands = self.shell_commands(adb)
        backup_command = next(command for command in commands if ".backup" in command)
        self.assertIn("sqlite3 -readonly databases/clearly.db", backup_command)
        remote = REMOTE_PATTERN.search(backup_command).group(0)
        cleanup_command = commands[-1]
        for suffix in ("", "-wal", "-shm", "-journal"):
            self.assertIn(f"{remote}{suffix}", cleanup_command)

    def test_apply_cleans_both_remote_snapshots_and_sidecars(self):
        adb = FakeShellAdb()
        device = sync.AdbDevice(adb, "ABC123")
        device.apply_snapshots(b"antigo", b"novo", lambda old, new: "SELECT 1;\n")
        commands = self.shell_commands(adb)
        cleanup_commands = [
            command for command in commands if "run-as com.clearly rm -f " in command
        ]
        self.assertEqual(len(cleanup_commands), 2)
        remotes = [REMOTE_PATTERN.search(command).group(0) for command in cleanup_commands]
        self.assertEqual(len(set(remotes)), 2)
        for command, remote in zip(cleanup_commands, remotes):
            for suffix in ("", "-wal", "-shm", "-journal"):
                self.assertIn(f"{remote}{suffix}", command)

    def test_remove_database_files_does_not_touch_live_database(self):
        snapshot = self.root / "snapshot.db"
        snapshot.write_bytes(b"snapshot")
        for suffix in ("-wal", "-shm", "-journal"):
            Path(f"{snapshot}{suffix}").write_bytes(b"sidecar")
        live = self.root / "live.db"
        live.write_bytes(b"live")
        sync.remove_database_files(snapshot)
        self.assertFalse(snapshot.exists())
        for suffix in ("-wal", "-shm", "-journal"):
            self.assertFalse(Path(f"{snapshot}{suffix}").exists())
        self.assertTrue(live.exists())


class ValidationTest(TempDirTest):
    def test_accepts_valid_database(self):
        path = make_db(self.root / "valid.db", sample_rows())
        info = db_info(path)
        self.assertFalse(info.empty)

    def test_setup_only_database_is_empty(self):
        path = make_db(self.root / "setup-only.db", {"setup": [{"id": 1}]})
        self.assertTrue(db_info(path).empty)

    def test_inspection_uses_consistent_read_transaction(self):
        path = make_db(self.root / "wal.db", sample_rows(loan_remaining=900))
        conn = sqlite3.connect(str(path))
        try:
            conn.execute("PRAGMA journal_mode = WAL")
        finally:
            conn.close()
        before = db_info(path).logical_hash
        real_validate = sync.validate_database

        def validate_then_write(conn, schema):
            real_validate(conn, schema)
            update_db(path, "UPDATE loans SET remaining = ?", (700,))

        with mock.patch.object(sync, "validate_database", validate_then_write):
            info = sync.inspect_database(path, SCHEMA)
        self.assertEqual(info.logical_hash, before)

    def test_rejects_wrong_user_version(self):
        path = make_db(self.root / "version.db", sample_rows(), user_version=2)
        with self.assertRaises(sync.SyncError):
            db_info(path)

    def test_rejects_wrong_room_identity(self):
        path = make_db(self.root / "identity.db", sample_rows(), identity="outro-hash")
        with self.assertRaises(sync.SyncError):
            db_info(path)

    def test_rejects_wrong_columns(self):
        path = make_db(
            self.root / "columns.db",
            {},
            table_overrides={"loans": 'CREATE TABLE "loans" ("id" INTEGER PRIMARY KEY)'},
        )
        with self.assertRaises(sync.SyncError):
            db_info(path)

    def test_rejects_non_database_file(self):
        path = self.root / "broken.db"
        path.write_bytes(b"isto nao e um banco sqlite" * 100)
        with self.assertRaises(sync.SyncError):
            db_info(path)

    def test_loads_supported_schema_versions_and_v7_ledger_table(self):
        self.assertEqual(sync.SUPPORTED_SCHEMA_VERSIONS, (3, 4, 5, 6, 7))
        self.assertEqual(SCHEMA.version, 7)
        self.assertEqual(SCHEMA_V6.version, 6)
        self.assertEqual(SCHEMA_V5.version, 5)
        self.assertEqual(SCHEMA_V4.version, 4)
        self.assertEqual(SCHEMA_V3.version, 3)
        cards = table_schema("cards")
        self.assertEqual(cards.columns[-2:], ("closingDay", "invoices"))
        self.assertEqual(sync.load_schema(version=7), SCHEMA)
        ledger = table_schema(sync.LEDGER_TABLE)
        self.assertIn(sync.LEDGER_ID_COLUMN, ledger.columns)
        for column in sync.LEDGER_ENTRY_COLUMNS:
            self.assertIn(column, ledger.columns)
        self.assertGreaterEqual(len(ledger.columns), 2)
        accounts = table_schema(sync.LEDGER_ACCOUNTS_TABLE)
        self.assertEqual(accounts.columns, sync.LEDGER_ACCOUNT_COLUMNS)
        path = make_db(
            self.root / "v6-card-fields.db",
            sample_rows(card_closing_day=20, card_invoices='{"2027-01": 50000}'),
            schema=SCHEMA_V6,
        )
        self.assertFalse(db_info(path, SCHEMA_V6).empty)
        self.assertEqual(
            card_billing_values(path), (20, '{"2027-01": 50000}')
        )
        ledger_path = make_db(
            self.root / "v7-ledger-fields.db",
            sample_rows(
                ledger_entries=make_ledger_rows(SCHEMA),
                ledger_accounts=make_ledger_account_rows(SCHEMA),
            ),
        )
        self.assertFalse(db_info(ledger_path).empty)

    def test_rejects_v7_schema_without_ledger_tables(self):
        for missing in (sync.LEDGER_TABLE, sync.LEDGER_ACCOUNTS_TABLE):
            incompatible = sync.Schema(
                SCHEMA.version,
                SCHEMA.identity_hash,
                tuple(table for table in SCHEMA.tables if table.name != missing),
            )
            with self.assertRaises(sync.SyncError) as caught:
                sync.SchemaCatalog({SCHEMA.version: incompatible}).for_version(SCHEMA.version)
            self.assertTrue(caught.exception.fatal)

    def test_rejects_v7_schema_that_changes_v6_table(self):
        tables = tuple(
            sync.TableSchema(table.name, table.columns[:-1], table.create_sql)
            if table.name == "loans"
            else table
            for table in SCHEMA.tables
        )
        incompatible = sync.Schema(SCHEMA.version, SCHEMA.identity_hash, tables)
        path = make_db(
            self.root / "incompatible-v7.db", sample_rows(), schema=incompatible
        )
        with self.assertRaises(sync.SyncError) as caught:
            db_info(path, incompatible)
        self.assertTrue(caught.exception.fatal)


class LogicalHashTest(TempDirTest):
    def test_row_order_does_not_change_hash(self):
        rows = sample_rows()
        rows["loans"].append(
            {
                "id": 2,
                "name": "Segundo",
                "type": "PERSONAL",
                "principal": 500,
                "remaining": 400,
                "apr": 0.02,
                "monthlyPayment": 50,
                "dueDay": 15,
                "termMonthsLeft": 8,
                "autopay": 0,
                "dueDate": 20005,
                "muted": 0,
                "trackedSince": None,
            }
        )
        first = make_db(self.root / "a.db", rows)
        reversed_rows = {name: list(reversed(values)) for name, values in rows.items()}
        second = make_db(self.root / "b.db", reversed_rows)
        self.assertEqual(db_info(first).logical_hash, db_info(second).logical_hash)

    def test_data_change_changes_hash(self):
        first = make_db(self.root / "a.db", sample_rows(loan_remaining=900))
        second = make_db(self.root / "b.db", sample_rows(loan_remaining=800))
        self.assertNotEqual(db_info(first).logical_hash, db_info(second).logical_hash)

    def test_v6_projects_hash_without_card_billing_to_v5_then_v4_then_v3(self):
        rows_v4 = sample_rows(total_installments=12)
        v4 = make_db(self.root / "v4.db", rows_v4, schema=SCHEMA_V4)
        v6_with_installments = make_db(
            self.root / "v6-installments.db", rows_v4, schema=SCHEMA
        )
        self.assertEqual(
            db_info(v4, SCHEMA_V4).logical_hash,
            db_info(v6_with_installments).logical_hash,
        )

        rows_v3 = sample_rows()
        v3 = make_db(self.root / "v3.db", rows_v3, schema=SCHEMA_V3)
        v6 = make_db(self.root / "v6.db", rows_v3, schema=SCHEMA)
        self.assertEqual(db_info(v3, SCHEMA_V3).logical_hash, db_info(v6).logical_hash)

        v6_with_bank = make_db(
            self.root / "v6-bank.db", sample_rows(loan_bank="Nubank"), schema=SCHEMA
        )
        self.assertNotEqual(
            db_info(v6).logical_hash, db_info(v6_with_bank).logical_hash
        )

    def test_v6_without_card_billing_projects_to_v5_before_bank_rule(self):
        rows = sample_rows(
            total_installments=12, loan_bank="Nubank", card_bank="Itaú"
        )
        v5 = make_db(self.root / "v5-bank.db", rows, schema=SCHEMA_V5)
        v6 = make_db(self.root / "v6-bank.db", rows, schema=SCHEMA)
        self.assertEqual(
            db_info(v5, SCHEMA_V5).logical_hash, db_info(v6).logical_hash
        )

    def test_v6_card_billing_uses_full_v6_hash(self):
        rows = sample_rows(total_installments=12, loan_bank="Nubank")
        v5 = make_db(self.root / "v5-base.db", rows, schema=SCHEMA_V5)
        base = make_db(self.root / "v6-base.db", rows, schema=SCHEMA)
        closing_day = make_db(
            self.root / "v6-closing-day.db",
            sample_rows(
                total_installments=12, loan_bank="Nubank", card_closing_day=20
            ),
            schema=SCHEMA,
        )
        invoices = make_db(
            self.root / "v6-invoices.db",
            sample_rows(
                total_installments=12,
                loan_bank="Nubank",
                card_invoices='{"2027-01": 50000}',
            ),
            schema=SCHEMA,
        )
        changed_invoices = make_db(
            self.root / "v6-invoices-changed.db",
            sample_rows(
                total_installments=12,
                loan_bank="Nubank",
                card_invoices='{"2027-01": 60000}',
            ),
            schema=SCHEMA,
        )
        self.assertEqual(
            db_info(v5, SCHEMA_V5).logical_hash, db_info(base).logical_hash
        )
        hashes = {
            db_info(base).logical_hash,
            db_info(closing_day).logical_hash,
            db_info(invoices).logical_hash,
            db_info(changed_invoices).logical_hash,
        }
        self.assertEqual(len(hashes), 4)

    def test_bank_in_any_table_changes_hash(self):
        base = make_db(self.root / "base.db", sample_rows(), schema=SCHEMA)
        loan_bank = make_db(
            self.root / "loan-bank.db", sample_rows(loan_bank="Nubank"), schema=SCHEMA
        )
        card_bank = make_db(
            self.root / "card-bank.db", sample_rows(card_bank="Itaú"), schema=SCHEMA
        )
        hashes = {
            db_info(base).logical_hash,
            db_info(loan_bank).logical_hash,
            db_info(card_bank).logical_hash,
        }
        self.assertEqual(len(hashes), 3)


    def test_v7_projects_to_v6_hash_only_when_both_ledger_tables_are_empty(self):
        v6 = make_db(self.root / "v6-base.db", sample_rows(), schema=SCHEMA_V6)
        v7 = make_db(self.root / "v7-base.db", sample_rows(), schema=SCHEMA)
        self.assertEqual(
            db_info(v6, SCHEMA_V6).logical_hash,
            db_info(v7).logical_hash,
        )
        with_entries = make_db(
            self.root / "v7-entries.db",
            sample_rows(ledger_entries=make_ledger_rows(SCHEMA)),
            schema=SCHEMA,
        )
        with_accounts = make_db(
            self.root / "v7-accounts.db",
            sample_rows(ledger_accounts=make_ledger_account_rows(SCHEMA)),
            schema=SCHEMA,
        )
        changed_accounts = make_db(
            self.root / "v7-accounts-changed.db",
            sample_rows(ledger_accounts=make_ledger_account_rows(SCHEMA, seed=2)),
            schema=SCHEMA,
        )
        hashes = {
            db_info(v7).logical_hash,
            db_info(with_entries).logical_hash,
            db_info(with_accounts).logical_hash,
            db_info(changed_accounts).logical_hash,
        }
        self.assertEqual(len(hashes), 4)


class LocalApplyTest(TempDirTest):
    def test_applies_snapshot_inside_transaction(self):
        local = make_db(self.root / "local.db", sample_rows(loan_remaining=900))
        snapshot = make_db(self.root / "snapshot.db", sample_rows(loan_remaining=700))
        before = db_info(local).logical_hash
        target = db_info(snapshot).logical_hash
        sync.apply_snapshot_to_local(local, snapshot, before, target, SCHEMA)
        self.assertEqual(db_info(local).logical_hash, target)

    def test_rolls_back_when_expected_hash_does_not_match(self):
        local = make_db(self.root / "local.db", sample_rows(loan_remaining=900))
        snapshot = make_db(self.root / "snapshot.db", sample_rows(loan_remaining=700))
        before = db_info(local).logical_hash
        with self.assertRaises(sync.SyncError):
            sync.apply_snapshot_to_local(local, snapshot, "hash-incorreto", db_info(snapshot).logical_hash, SCHEMA)
        self.assertEqual(db_info(local).logical_hash, before)

    def test_fails_without_partial_write_when_database_is_busy(self):
        local = make_db(self.root / "local.db", sample_rows(loan_remaining=900))
        snapshot = make_db(self.root / "snapshot.db", sample_rows(loan_remaining=700))
        before = db_info(local).logical_hash
        blocker = sqlite3.connect(str(local), isolation_level=None)
        try:
            blocker.execute("BEGIN IMMEDIATE")
            with self.assertRaises(sync.SyncError):
                sync.apply_snapshot_to_local(
                    local,
                    snapshot,
                    before,
                    db_info(snapshot).logical_hash,
                    SCHEMA,
                    busy_timeout_ms=50,
                )
        finally:
            blocker.execute("ROLLBACK")
            blocker.close()
        self.assertEqual(db_info(local).logical_hash, before)

    def test_android_sql_aborts_on_divergence(self):
        main = make_db(self.root / "main.db", sample_rows(loan_remaining=900))
        old = make_db(self.root / "old.db", sample_rows(loan_remaining=800))
        new = make_db(self.root / "new.db", sample_rows(loan_remaining=700))
        before = db_info(main).logical_hash
        script = sync.build_android_apply_sql(SCHEMA, str(old), str(new))
        conn = sqlite3.connect(str(main))
        try:
            with self.assertRaises(sqlite3.Error):
                conn.executescript(script)
        finally:
            conn.close()
        self.assertEqual(db_info(main).logical_hash, before)

    def test_android_sql_applies_only_when_old_snapshot_matches(self):
        main = make_db(self.root / "main.db", sample_rows(loan_remaining=900))
        old = make_db(self.root / "old.db", sample_rows(loan_remaining=900))
        new = make_db(self.root / "new.db", sample_rows(loan_remaining=700))
        target = db_info(new).logical_hash
        script = sync.build_android_apply_sql(SCHEMA, str(old), str(new))
        conn = sqlite3.connect(str(main))
        try:
            conn.executescript(script)
            conn.commit()
        finally:
            conn.close()
        self.assertEqual(db_info(main).logical_hash, target)


class SyncFlowTest(TempDirTest):
    def setUp(self):
        super().setUp()
        self.serial = "ABC123"
        self.state = self.root / "state"
        self.work = self.root / "work"
        self.work.mkdir()
        self.android = self.root / "android" / "clearly.db"
        self.paths = sync.StatePaths(self.serial, self.state)
        self.paths.ensure()

    def run_sync(self, running=False, timeout=0):
        device = FakeAndroid(self.android, self.work, running=running)
        result = sync.sync_once(
            self.serial,
            device,
            SCHEMA,
            state_root=self.state,
            sleep=lambda _: None,
            log=lambda _: None,
            app_close_timeout=timeout,
        )
        return result, device

    def test_initial_import_only_when_local_is_absent(self):
        make_db(self.android, sample_rows())
        result, device = self.run_sync()
        self.assertEqual(result, "importado")
        self.assertTrue(self.paths.local_db.exists())
        android_hash = db_info(self.android).logical_hash
        self.assertEqual(db_info(self.paths.local_db).logical_hash, android_hash)
        baseline = sync.load_baseline(self.paths.baseline, self.serial, SCHEMA)
        self.assertIsNotNone(baseline)
        self.assertEqual(baseline.android_hash, android_hash)
        self.assertEqual(baseline.linux_hash, android_hash)
        self.assertEqual(device.apply_calls, [])
        self.assertEqual(stat.S_IMODE(self.paths.local_db.stat().st_mode), 0o600)
        self.assertEqual(stat.S_IMODE(self.paths.directory.stat().st_mode), 0o700)
        self.assertEqual(stat.S_IMODE(self.paths.baseline.stat().st_mode), 0o600)

    def test_equal_databases_converge_without_baseline(self):
        make_db(self.android, sample_rows())
        make_db(self.paths.local_db, sample_rows())
        result, device = self.run_sync()
        self.assertEqual(result, "iguais")
        self.assertEqual(device.apply_calls, [])
        baseline = sync.load_baseline(self.paths.baseline, self.serial, SCHEMA)
        self.assertIsNotNone(baseline)
        self.assertEqual(baseline.android_hash, baseline.linux_hash)

    def test_equal_databases_do_not_rewrite_correct_baseline(self):
        make_db(self.android, sample_rows())
        make_db(self.paths.local_db, sample_rows())
        self.run_sync()
        baseline_stat = self.paths.baseline.stat()
        baseline_bytes = self.paths.baseline.read_bytes()
        result, _ = self.run_sync()
        self.assertEqual(result, "iguais")
        self.assertEqual(self.paths.baseline.read_bytes(), baseline_bytes)
        self.assertEqual(self.paths.baseline.stat().st_ino, baseline_stat.st_ino)

    def test_wal_sync_cycles_leave_no_temporary_files_in_cache(self):
        make_db(self.android, sample_rows(loan_remaining=900))
        conn = sqlite3.connect(str(self.android))
        try:
            conn.execute("PRAGMA journal_mode = WAL")
        finally:
            conn.close()
        self.run_sync()
        update_db(self.android, "UPDATE loans SET remaining = ?", (800,))
        self.run_sync()
        update_db(self.paths.local_db, "UPDATE loans SET remaining = ?", (700,))
        self.run_sync()
        self.assertEqual(list(self.paths.cache.iterdir()), [])

    def test_android_change_updates_local_with_backup(self):
        make_db(self.android, sample_rows(loan_remaining=900))
        self.run_sync()
        update_db(self.android, "UPDATE loans SET remaining = ?", (800,))
        android_hash = db_info(self.android).logical_hash
        result, device = self.run_sync()
        self.assertEqual(result, "android-para-linux")
        self.assertEqual(db_info(self.paths.local_db).logical_hash, android_hash)
        self.assertEqual(device.apply_calls, [])
        backups = list(self.paths.backups.glob("clearly-local-*.db"))
        self.assertEqual(len(backups), 1)
        baseline = sync.load_baseline(self.paths.baseline, self.serial, SCHEMA)
        self.assertEqual(baseline.android_hash, android_hash)
        self.assertEqual(baseline.linux_hash, android_hash)

    def test_linux_change_pushes_to_android_after_app_closes(self):
        make_db(self.android, sample_rows(loan_remaining=900))
        self.run_sync()
        update_db(self.paths.local_db, "UPDATE loans SET remaining = ?", (700,))
        local_hash = db_info(self.paths.local_db).logical_hash
        result, device = self.run_sync(running=False)
        self.assertEqual(result, "linux-para-android")
        self.assertEqual(db_info(self.android).logical_hash, local_hash)
        self.assertEqual(len(device.apply_calls), 1)
        backups = list(self.paths.backups.glob("clearly-android-*.db"))
        self.assertEqual(len(backups), 1)
        baseline = sync.load_baseline(self.paths.baseline, self.serial, SCHEMA)
        self.assertEqual(baseline.android_hash, local_hash)
        self.assertEqual(baseline.linux_hash, local_hash)

    def test_linux_change_waits_for_open_app_and_does_not_write(self):
        make_db(self.android, sample_rows(loan_remaining=900))
        self.run_sync()
        update_db(self.paths.local_db, "UPDATE loans SET remaining = ?", (700,))
        android_hash = db_info(self.android).logical_hash
        with self.assertRaises(sync.SyncError):
            self.run_sync(running=True, timeout=0)
        self.assertEqual(db_info(self.android).logical_hash, android_hash)

    def test_different_databases_without_baseline_stop(self):
        make_db(self.android, sample_rows(loan_remaining=800))
        make_db(self.paths.local_db, sample_rows(loan_remaining=900))
        local_hash = db_info(self.paths.local_db).logical_hash
        android_hash = db_info(self.android).logical_hash
        with self.assertRaises(sync.SyncError) as caught:
            self.run_sync()
        self.assertTrue(caught.exception.fatal)
        self.assertEqual(db_info(self.paths.local_db).logical_hash, local_hash)
        self.assertEqual(db_info(self.android).logical_hash, android_hash)
        self.assertFalse(self.paths.baseline.exists())

    def test_both_sides_changed_stop_without_overwrite(self):
        make_db(self.android, sample_rows(loan_remaining=900))
        self.run_sync()
        baseline_before = self.paths.baseline.read_bytes()
        update_db(self.android, "UPDATE loans SET remaining = ?", (800,))
        update_db(self.paths.local_db, "UPDATE loans SET remaining = ?", (700,))
        local_hash = db_info(self.paths.local_db).logical_hash
        android_hash = db_info(self.android).logical_hash
        with self.assertRaises(sync.SyncError) as caught:
            self.run_sync()
        self.assertTrue(caught.exception.fatal)
        self.assertEqual(db_info(self.paths.local_db).logical_hash, local_hash)
        self.assertEqual(db_info(self.android).logical_hash, android_hash)
        self.assertEqual(self.paths.baseline.read_bytes(), baseline_before)

    def test_empty_local_is_not_pushed_over_populated_android(self):
        make_db(self.android, sample_rows())
        self.run_sync()
        replace_db(self.paths.local_db, {})
        android_hash = db_info(self.android).logical_hash
        with self.assertRaises(sync.SyncError) as caught:
            self.run_sync()
        self.assertTrue(caught.exception.fatal)
        self.assertEqual(db_info(self.android).logical_hash, android_hash)

    def test_empty_android_is_not_pulled_over_populated_local(self):
        make_db(self.android, sample_rows())
        self.run_sync()
        replace_db(self.android, {})
        local_hash = db_info(self.paths.local_db).logical_hash
        with self.assertRaises(sync.SyncError) as caught:
            self.run_sync()
        self.assertTrue(caught.exception.fatal)
        self.assertEqual(db_info(self.paths.local_db).logical_hash, local_hash)

    def test_setup_only_android_is_not_pulled_over_populated_local(self):
        make_db(self.android, sample_rows())
        self.run_sync()
        replace_db(self.android, {"setup": [{"id": 1}]})
        local_hash = db_info(self.paths.local_db).logical_hash
        with self.assertRaises(sync.SyncError) as caught:
            self.run_sync()
        self.assertTrue(caught.exception.fatal)
        self.assertEqual(db_info(self.paths.local_db).logical_hash, local_hash)

    def test_concurrent_local_edit_after_commit_is_not_overwritten(self):
        make_db(self.android, sample_rows(loan_remaining=900))
        self.run_sync()
        update_db(self.android, "UPDATE loans SET remaining = ?", (800,))
        baseline_before = self.paths.baseline.read_bytes()
        real_apply = sync.apply_snapshot_to_local

        def apply_then_concurrent_edit(*args, **kwargs):
            real_apply(*args, **kwargs)
            update_db(self.paths.local_db, "UPDATE loans SET remaining = ?", (650,))

        with mock.patch.object(sync, "apply_snapshot_to_local", apply_then_concurrent_edit):
            with self.assertRaises(sync.SyncError) as caught:
                self.run_sync()
        self.assertTrue(caught.exception.fatal)
        conn = sqlite3.connect(str(self.paths.local_db))
        try:
            remaining = conn.execute("SELECT remaining FROM loans WHERE id = 1").fetchone()[0]
        finally:
            conn.close()
        self.assertEqual(remaining, 650)
        self.assertEqual(self.paths.baseline.read_bytes(), baseline_before)

    def test_syncs_total_installments_both_directions(self):
        make_db(self.android, sample_rows(total_installments=12))
        result, _ = self.run_sync()
        self.assertEqual(result, "importado")
        self.assertEqual(12, loan_total_installments(self.paths.local_db))

        make_db(self.android, sample_rows(total_installments=24))
        result, _ = self.run_sync()
        self.assertEqual(result, "android-para-linux")
        self.assertEqual(24, loan_total_installments(self.paths.local_db))

        make_db(self.paths.local_db, sample_rows(total_installments=36), schema=SCHEMA)
        result, _ = self.run_sync()
        self.assertEqual(result, "linux-para-android")
        self.assertEqual(36, loan_total_installments(self.android))

    def test_upgrade_from_v3_keeps_compatibility_and_accepts_v3_baseline(self):
        make_db(self.android, sample_rows(), schema=SCHEMA_V3)
        result, _ = self.run_sync()
        self.assertEqual(result, "importado")
        self.assertEqual(3, sync.read_user_version(self.paths.local_db))
        baseline = sync.load_baseline(self.paths.baseline, self.serial, SCHEMA_V3)
        self.assertEqual(baseline.schema_version, 3)
        v3_hash = db_info(self.paths.local_db, SCHEMA_V3).logical_hash

        make_db(self.android, sample_rows(), schema=SCHEMA)
        make_db(self.paths.local_db, sample_rows(), schema=SCHEMA)
        self.assertEqual(v3_hash, db_info(self.android).logical_hash)
        self.assertEqual(v3_hash, db_info(self.paths.local_db).logical_hash)

        result, _ = self.run_sync()
        self.assertEqual(result, "iguais")
        baseline = sync.load_baseline(self.paths.baseline, self.serial, SCHEMA)
        self.assertEqual(baseline.schema_version, 7)
        self.assertEqual(baseline.identity_hash, SCHEMA.identity_hash)

        make_db(self.android, sample_rows(total_installments=10))
        result, _ = self.run_sync()
        self.assertEqual(result, "android-para-linux")
        self.assertEqual(10, loan_total_installments(self.paths.local_db))

    def test_upgrade_from_v4_to_v7_preserves_hash_and_accepts_v4_baseline(self):
        make_db(self.android, sample_rows(total_installments=12), schema=SCHEMA_V4)
        result, _ = self.run_sync()
        self.assertEqual(result, "importado")
        self.assertEqual(4, sync.read_user_version(self.paths.local_db))
        baseline = sync.load_baseline(self.paths.baseline, self.serial, SCHEMA_V4)
        self.assertEqual(baseline.schema_version, 4)
        self.assertEqual(baseline.identity_hash, SCHEMA_V4.identity_hash)
        v4_hash = baseline.android_hash
        self.assertEqual(
            v4_hash, db_info(self.paths.local_db, SCHEMA_V4).logical_hash
        )

        make_db(self.android, sample_rows(total_installments=12), schema=SCHEMA)
        make_db(self.paths.local_db, sample_rows(total_installments=12), schema=SCHEMA)
        self.assertEqual(v4_hash, db_info(self.android).logical_hash)
        self.assertEqual(v4_hash, db_info(self.paths.local_db).logical_hash)

        result, _ = self.run_sync()
        self.assertEqual(result, "iguais")
        baseline = sync.load_baseline(self.paths.baseline, self.serial, SCHEMA)
        self.assertEqual(baseline.schema_version, 7)
        self.assertEqual(baseline.identity_hash, SCHEMA.identity_hash)
        self.assertEqual(baseline.android_hash, v4_hash)

    def test_upgrade_from_v5_to_v7_preserves_hash_and_accepts_v5_baseline(self):
        rows = sample_rows(
            total_installments=12, loan_bank="Nubank", card_bank="Itaú"
        )
        make_db(self.android, rows, schema=SCHEMA_V5)
        result, _ = self.run_sync()
        self.assertEqual(result, "importado")
        self.assertEqual(5, sync.read_user_version(self.paths.local_db))
        baseline = sync.load_baseline(self.paths.baseline, self.serial, SCHEMA_V5)
        self.assertEqual(baseline.schema_version, 5)
        self.assertEqual(baseline.identity_hash, SCHEMA_V5.identity_hash)
        v5_hash = baseline.android_hash
        self.assertEqual(
            v5_hash, db_info(self.paths.local_db, SCHEMA_V5).logical_hash
        )

        make_db(self.android, rows, schema=SCHEMA)
        make_db(self.paths.local_db, rows, schema=SCHEMA)
        self.assertEqual(v5_hash, db_info(self.android).logical_hash)
        self.assertEqual(v5_hash, db_info(self.paths.local_db).logical_hash)

        result, _ = self.run_sync()
        self.assertEqual(result, "iguais")
        baseline = sync.load_baseline(self.paths.baseline, self.serial, SCHEMA)
        self.assertEqual(baseline.schema_version, 7)
        self.assertEqual(baseline.identity_hash, SCHEMA.identity_hash)
        self.assertEqual(baseline.android_hash, v5_hash)

    def test_upgrade_from_v6_to_v7_preserves_hash_and_accepts_v6_baseline(self):
        rows = sample_rows(
            total_installments=12,
            loan_bank="Nubank",
            card_bank="Itaú",
            card_closing_day=20,
            card_invoices='{"2027-01": 50000}',
        )
        make_db(self.android, rows, schema=SCHEMA_V6)
        result, _ = self.run_sync()
        self.assertEqual(result, "importado")
        self.assertEqual(6, sync.read_user_version(self.paths.local_db))
        baseline = sync.load_baseline(self.paths.baseline, self.serial, SCHEMA_V6)
        self.assertEqual(baseline.schema_version, 6)
        self.assertEqual(baseline.identity_hash, SCHEMA_V6.identity_hash)
        v6_hash = baseline.android_hash
        self.assertEqual(
            v6_hash, db_info(self.paths.local_db, SCHEMA_V6).logical_hash
        )

        make_db(self.android, rows, schema=SCHEMA)
        make_db(self.paths.local_db, rows, schema=SCHEMA)
        self.assertEqual(v6_hash, db_info(self.android).logical_hash)
        self.assertEqual(v6_hash, db_info(self.paths.local_db).logical_hash)

        result, _ = self.run_sync()
        self.assertEqual(result, "iguais")
        baseline = sync.load_baseline(self.paths.baseline, self.serial, SCHEMA)
        self.assertEqual(baseline.schema_version, 7)
        self.assertEqual(baseline.identity_hash, SCHEMA.identity_hash)
        self.assertEqual(baseline.android_hash, v6_hash)

    def test_syncs_banks_both_directions(self):
        make_db(
            self.android,
            sample_rows(total_installments=12, loan_bank="Nubank", card_bank="Itaú"),
        )
        result, _ = self.run_sync()
        self.assertEqual(result, "importado")
        self.assertEqual("Nubank", bank_value(self.paths.local_db, "loans"))
        self.assertEqual("Itaú", bank_value(self.paths.local_db, "cards"))

        make_db(
            self.android,
            sample_rows(
                total_installments=12, loan_bank="Santander", card_bank="Bradesco"
            ),
        )
        result, _ = self.run_sync()
        self.assertEqual(result, "android-para-linux")
        self.assertEqual("Santander", bank_value(self.paths.local_db, "loans"))
        self.assertEqual("Bradesco", bank_value(self.paths.local_db, "cards"))

        make_db(
            self.paths.local_db,
            sample_rows(
                total_installments=12,
                loan_bank="Banco do Brasil",
                card_bank="Caixa",
            ),
        )
        result, _ = self.run_sync()
        self.assertEqual(result, "linux-para-android")
        self.assertEqual("Banco do Brasil", bank_value(self.android, "loans"))
        self.assertEqual("Caixa", bank_value(self.android, "cards"))

    def test_syncs_v6_card_billing_and_invoice_changes_both_directions(self):
        make_db(
            self.android,
            sample_rows(
                total_installments=12,
                card_closing_day=20,
                card_invoices='{"2027-01": 50000}',
            ),
        )
        result, _ = self.run_sync()
        self.assertEqual(result, "importado")
        self.assertEqual(
            card_billing_values(self.paths.local_db),
            (20, '{"2027-01": 50000}'),
        )

        make_db(
            self.android,
            sample_rows(
                total_installments=12,
                card_closing_day=20,
                card_invoices='{"2027-01": 60000, "2027-02": 10000}',
            ),
        )
        result, _ = self.run_sync()
        self.assertEqual(result, "android-para-linux")
        self.assertEqual(
            card_billing_values(self.paths.local_db),
            (20, '{"2027-01": 60000, "2027-02": 10000}'),
        )

        make_db(
            self.paths.local_db,
            sample_rows(
                total_installments=12,
                card_closing_day=25,
                card_invoices='{"2027-03": 75000}',
            ),
            schema=SCHEMA,
        )
        result, _ = self.run_sync()
        self.assertEqual(result, "linux-para-android")
        self.assertEqual(
            card_billing_values(self.android),
            (25, '{"2027-03": 75000}'),
        )
        result, _ = self.run_sync()
        self.assertEqual(result, "iguais")

    def test_syncs_ledger_entries_and_accounts_both_directions(self):
        make_db(
            self.android,
            sample_rows(
                ledger_entries=make_ledger_rows(SCHEMA, seed=1),
                ledger_accounts=make_ledger_account_rows(SCHEMA, seed=1),
            ),
        )
        result, _ = self.run_sync()
        self.assertEqual(result, "importado")
        self.assertEqual(
            ledger_values(self.paths.local_db),
            ledger_values(self.android),
        )
        self.assertEqual(
            ledger_account_values(self.paths.local_db),
            ledger_account_values(self.android),
        )

        make_db(
            self.android,
            sample_rows(
                ledger_entries=make_ledger_rows(SCHEMA, seed=2),
                ledger_accounts=make_ledger_account_rows(SCHEMA, seed=2),
            ),
        )
        result, _ = self.run_sync()
        self.assertEqual(result, "android-para-linux")
        self.assertEqual(
            ledger_values(self.paths.local_db),
            ledger_values(self.android),
        )
        self.assertEqual(
            ledger_account_values(self.paths.local_db),
            ledger_account_values(self.android),
        )

        make_db(
            self.paths.local_db,
            sample_rows(
                ledger_entries=make_ledger_rows(SCHEMA, seed=3),
                ledger_accounts=make_ledger_account_rows(SCHEMA, seed=3),
            ),
            schema=SCHEMA,
        )
        result, _ = self.run_sync()
        self.assertEqual(result, "linux-para-android")
        self.assertEqual(
            ledger_values(self.android),
            ledger_values(self.paths.local_db),
        )
        self.assertEqual(
            ledger_account_values(self.android),
            ledger_account_values(self.paths.local_db),
        )
        result, _ = self.run_sync()
        self.assertEqual(result, "iguais")

    def test_syncs_v3_databases_without_upgrading_them(self):
        make_db(self.android, sample_rows(loan_remaining=800), schema=SCHEMA_V3)
        make_db(self.paths.local_db, sample_rows(loan_remaining=800), schema=SCHEMA_V3)
        result, _ = self.run_sync()
        self.assertEqual(result, "iguais")
        self.assertEqual(3, sync.read_user_version(self.paths.local_db))
        baseline = sync.load_baseline(self.paths.baseline, self.serial, SCHEMA_V3)
        self.assertEqual(baseline.schema_version, 3)

        make_db(self.android, sample_rows(loan_remaining=700), schema=SCHEMA_V3)
        result, _ = self.run_sync()
        self.assertEqual(result, "android-para-linux")
        self.assertEqual(3, sync.read_user_version(self.paths.local_db))
        self.assertEqual(db_info(self.android, SCHEMA_V3).logical_hash,
            db_info(self.paths.local_db, SCHEMA_V3).logical_hash)

    def test_divergent_versions_fail_without_writing_or_migrating(self):
        make_db(self.android, sample_rows(), schema=SCHEMA_V3)
        self.run_sync()
        baseline_before = self.paths.baseline.read_bytes()

        make_db(self.android, sample_rows(), schema=SCHEMA)
        android_before = self.android.read_bytes()
        local_before = self.paths.local_db.read_bytes()
        with self.assertRaises(sync.SyncError) as caught:
            self.run_sync()
        self.assertTrue(caught.exception.fatal)
        self.assertIn("abra ambos os apps atualizados", str(caught.exception))
        self.assertEqual(local_before, self.paths.local_db.read_bytes())
        self.assertEqual(android_before, self.android.read_bytes())
        self.assertEqual(self.paths.baseline.read_bytes(), baseline_before)
        self.assertEqual(list(self.paths.backups.iterdir()), [])

        make_db(self.android, sample_rows(), schema=SCHEMA_V3)
        make_db(self.paths.local_db, sample_rows(), schema=SCHEMA)
        android_before = self.android.read_bytes()
        local_before = self.paths.local_db.read_bytes()
        with self.assertRaises(sync.SyncError) as caught:
            self.run_sync()
        self.assertTrue(caught.exception.fatal)
        self.assertIn("abra ambos os apps atualizados", str(caught.exception))
        self.assertEqual(local_before, self.paths.local_db.read_bytes())
        self.assertEqual(android_before, self.android.read_bytes())
        self.assertEqual(self.paths.baseline.read_bytes(), baseline_before)
        self.assertEqual(list(self.paths.backups.iterdir()), [])

    def test_v5_and_v6_divergent_versions_fail_without_writing(self):
        rows = sample_rows(total_installments=12, loan_bank="Nubank")
        make_db(self.android, rows, schema=SCHEMA_V5)
        self.run_sync()
        baseline_before = self.paths.baseline.read_bytes()

        make_db(self.android, rows, schema=SCHEMA)
        android_before = self.android.read_bytes()
        local_before = self.paths.local_db.read_bytes()
        with self.assertRaises(sync.SyncError) as caught:
            self.run_sync()
        self.assertTrue(caught.exception.fatal)
        self.assertIn("abra ambos os apps atualizados", str(caught.exception))
        self.assertEqual(local_before, self.paths.local_db.read_bytes())
        self.assertEqual(android_before, self.android.read_bytes())
        self.assertEqual(self.paths.baseline.read_bytes(), baseline_before)

        make_db(self.android, rows, schema=SCHEMA_V5)
        make_db(self.paths.local_db, rows, schema=SCHEMA)
        android_before = self.android.read_bytes()
        local_before = self.paths.local_db.read_bytes()
        with self.assertRaises(sync.SyncError) as caught:
            self.run_sync()
        self.assertTrue(caught.exception.fatal)
        self.assertIn("abra ambos os apps atualizados", str(caught.exception))
        self.assertEqual(local_before, self.paths.local_db.read_bytes())
        self.assertEqual(android_before, self.android.read_bytes())
        self.assertEqual(self.paths.baseline.read_bytes(), baseline_before)

    def test_instance_lock_blocks_second_execution(self):
        with sync.InstanceLock(self.paths.lock):
            with self.assertRaises(sync.SyncError) as caught:
                with sync.InstanceLock(self.paths.lock):
                    pass
            self.assertTrue(caught.exception.fatal)
        with sync.InstanceLock(self.paths.lock):
            pass

    def test_wait_for_app_closed_reports_timeout(self):
        device = FakeAndroid(self.android, self.work, running=True)
        with self.assertRaises(sync.SyncError):
            sync.wait_for_app_closed(device, sleep=lambda _: None, timeout=0)
        device.running = False
        sync.wait_for_app_closed(device, sleep=lambda _: None, timeout=0)


if __name__ == "__main__":
    unittest.main()
