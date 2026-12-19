#!/usr/bin/env python3
"""Sincronização bidirecional simples do banco local do Clearly.

O script usa apenas a biblioteca padrão do Python 3 e o adb já instalado no
Linux. Ele não pareia dispositivos, não instala nada e não registra conteúdo
das tabelas.
"""

from __future__ import annotations

import argparse
import fcntl
import hashlib
import json
import os
import re
import sqlite3
import subprocess
import sys
import tempfile
import time
import uuid
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import Callable, Optional, Sequence

APP_ID = "com.clearly"
REMOTE_DB = "databases/clearly.db"
SCHEMA_RELATIVE = Path("app/schemas/com.clearly.data.ClearlyDatabase/3.json")
DEFAULT_INTERVAL_SECONDS = 30
ADB_TIMEOUT_SECONDS = 60
APP_CLOSE_TIMEOUT_SECONDS = 120
SERIAL_PATTERN = re.compile(r"^[A-Za-z0-9]+$")
NON_FINANCIAL_TABLES = frozenset({"setup"})


class SyncError(Exception):
    """Falha de sincronização. ``fatal`` interrompe o modo contínuo."""

    def __init__(self, message: str, fatal: bool = False) -> None:
        super().__init__(message)
        self.fatal = fatal


@dataclass(frozen=True)
class TableSchema:
    name: str
    columns: tuple[str, ...]
    create_sql: str


@dataclass(frozen=True)
class Schema:
    version: int
    identity_hash: str
    tables: tuple[TableSchema, ...]


@dataclass(frozen=True)
class DatabaseInfo:
    logical_hash: str
    empty: bool


@dataclass(frozen=True)
class Baseline:
    serial: str
    schema_version: int
    identity_hash: str
    android_hash: str
    linux_hash: str


def load_schema(path: Optional[Path] = None) -> Schema:
    schema_path = path or Path(__file__).resolve().parents[1] / SCHEMA_RELATIVE
    try:
        payload = json.loads(schema_path.read_text(encoding="utf-8"))
        database = payload["database"]
        tables = tuple(
            TableSchema(
                entity["tableName"],
                tuple(field["columnName"] for field in entity["fields"]),
                entity["createSql"],
            )
            for entity in database["entities"]
        )
    except (OSError, KeyError, TypeError, ValueError) as exc:
        raise SyncError(f"não foi possível ler o schema Room em {schema_path}: {exc}", fatal=True) from exc
    if database.get("version") != 3:
        raise SyncError("o schema Room esperado é a versão 3", fatal=True)
    if not tables:
        raise SyncError("o schema Room não contém tabelas", fatal=True)
    return Schema(int(database["version"]), str(database["identityHash"]), tables)


def quote_ident(name: str) -> str:
    return '"' + name.replace('"', '""') + '"'


def sql_literal(value: str) -> str:
    return "'" + value.replace("'", "''") + "'"


def _canonical_value(value: object) -> bytes:
    if value is None:
        return b"N"
    if isinstance(value, bool):
        return b"I" + (b"1" if value else b"0")
    if isinstance(value, int):
        return b"I" + str(value).encode("ascii")
    if isinstance(value, float):
        return b"F" + value.hex().encode("ascii")
    if isinstance(value, str):
        return b"T" + value.encode("utf-8")
    if isinstance(value, bytes):
        return b"B" + value.hex().encode("ascii")
    raise SyncError(f"tipo de valor SQLite não suportado: {type(value).__name__}", fatal=True)


def _canonical_row(row: Sequence[object]) -> bytes:
    parts = []
    for value in row:
        encoded = _canonical_value(value)
        parts.append(str(len(encoded)).encode("ascii") + b":" + encoded)
    return b"".join(parts)


def logical_hash(conn: sqlite3.Connection, schema: Schema, database: str = "main") -> str:
    """Hash lógico das linhas ordenadas de todas as tabelas de dados."""
    digest = hashlib.sha256()
    digest.update(b"clearly-sync-v1\n")
    digest.update(f"schema={schema.version}\n".encode("ascii"))
    for table in schema.tables:
        columns = ", ".join(quote_ident(column) for column in table.columns)
        source = f'{quote_ident(database)}.{quote_ident(table.name)}'
        try:
            rows = conn.execute(f"SELECT {columns} FROM {source}").fetchall()
        except sqlite3.Error as exc:
            raise SyncError(f"falha ao ler a tabela {table.name}: {exc}", fatal=True) from exc
        encoded_rows = sorted(_canonical_row(row) for row in rows)
        digest.update(f"table={table.name}\n".encode("ascii"))
        digest.update(("columns=" + ",".join(table.columns) + "\n").encode("ascii"))
        digest.update(f"rows={len(encoded_rows)}\n".encode("ascii"))
        for encoded in encoded_rows:
            digest.update(str(len(encoded)).encode("ascii") + b":" + encoded)
    return digest.hexdigest()


def is_empty(conn: sqlite3.Connection, schema: Schema) -> bool:
    """Indica se não há dados financeiros; a tabela de setup não conta."""
    try:
        for table in schema.tables:
            if table.name in NON_FINANCIAL_TABLES:
                continue
            count = conn.execute(f"SELECT COUNT(*) FROM {quote_ident(table.name)}").fetchone()[0]
            if count:
                return False
    except sqlite3.Error as exc:
        raise SyncError(f"falha ao contar registros: {exc}", fatal=True) from exc
    return True


def open_readonly(path: Path) -> sqlite3.Connection:
    try:
        uri = Path(path).resolve().as_uri() + "?mode=ro"
        conn = sqlite3.connect(uri, uri=True, isolation_level=None)
        conn.execute("PRAGMA query_only = ON")
        return conn
    except sqlite3.Error as exc:
        raise SyncError(f"não foi possível abrir {path} para leitura: {exc}", fatal=True) from exc


def open_readwrite(path: Path, busy_timeout_ms: int = 5000) -> sqlite3.Connection:
    try:
        conn = sqlite3.connect(str(path), isolation_level=None)
        conn.execute(f"PRAGMA busy_timeout = {int(busy_timeout_ms)}")
        return conn
    except sqlite3.Error as exc:
        raise SyncError(f"não foi possível abrir {path} para escrita: {exc}", fatal=True) from exc


def validate_database(conn: sqlite3.Connection, schema: Schema) -> None:
    try:
        check = [row[0] for row in conn.execute("PRAGMA quick_check").fetchall()]
        if check != ["ok"]:
            raise SyncError("quick_check do SQLite não retornou ok", fatal=True)
        version = conn.execute("PRAGMA user_version").fetchone()[0]
        if version != schema.version:
            raise SyncError(
                f"versão do banco {version} diferente da versão Room {schema.version}",
                fatal=True,
            )
        identity = conn.execute(
            "SELECT identity_hash FROM room_master_table WHERE id = 42"
        ).fetchone()
        if identity is None or identity[0] != schema.identity_hash:
            raise SyncError("hash de identidade do Room não confere", fatal=True)
        for table in schema.tables:
            info = conn.execute(f"PRAGMA table_info({quote_ident(table.name)})").fetchall()
            columns = tuple(row[1] for row in info)
            if columns != table.columns:
                raise SyncError(f"colunas da tabela {table.name} não conferem com o schema", fatal=True)
    except SyncError:
        raise
    except sqlite3.Error as exc:
        raise SyncError(f"banco inválido: {exc}", fatal=True) from exc


def inspect_database(path: Path, schema: Schema) -> DatabaseInfo:
    conn = open_readonly(path)
    try:
        try:
            # Uma única transação de leitura garante que validação, hash e
            # contagem enxerguem o mesmo estado, mesmo com escritores concorrentes.
            conn.execute("BEGIN")
            validate_database(conn, schema)
            return DatabaseInfo(logical_hash(conn, schema), is_empty(conn, schema))
        except sqlite3.Error as exc:
            raise SyncError(f"banco inválido: {exc}", fatal=True) from exc
    finally:
        conn.close()


def atomic_write_bytes(path: Path, data: bytes) -> None:
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    fd, temporary_name = tempfile.mkstemp(prefix=".clearly-", suffix=".tmp", dir=path.parent)
    temporary = Path(temporary_name)
    try:
        os.fchmod(fd, 0o600)
        with os.fdopen(fd, "wb") as handle:
            handle.write(data)
            handle.flush()
            os.fsync(handle.fileno())
        os.replace(temporary, path)
        os.chmod(path, 0o600)
        fsync_directory(path.parent)
    finally:
        if temporary.exists():
            temporary.unlink()


def fsync_directory(directory: Path) -> None:
    try:
        fd = os.open(directory, os.O_RDONLY)
    except OSError:
        return
    try:
        os.fsync(fd)
    except OSError:
        pass
    finally:
        os.close(fd)


def write_bytes_private(path: Path, data: bytes) -> None:
    fd = os.open(path, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
    try:
        with os.fdopen(fd, "wb") as handle:
            handle.write(data)
            handle.flush()
            os.fsync(handle.fileno())
    except BaseException:
        try:
            os.close(fd)
        except OSError:
            pass
        if path.exists():
            path.unlink()
        raise
    os.chmod(path, 0o600)


def remove_database_files(path: Path) -> None:
    """Remove um banco temporário e seus sidecars; nunca use no banco vivo."""
    base = Path(path)
    for candidate in (
        base,
        Path(f"{base}-wal"),
        Path(f"{base}-shm"),
        Path(f"{base}-journal"),
    ):
        try:
            candidate.unlink()
        except FileNotFoundError:
            pass


def backup_database(source: Path, destination: Path) -> None:
    destination = Path(destination)
    destination.parent.mkdir(parents=True, exist_ok=True)
    fd = os.open(destination, os.O_CREAT | os.O_EXCL | os.O_RDWR, 0o600)
    os.close(fd)
    completed = False
    src_conn: Optional[sqlite3.Connection] = None
    dst_conn: Optional[sqlite3.Connection] = None
    try:
        src_conn = sqlite3.connect(str(source))
        dst_conn = sqlite3.connect(str(destination))
        src_conn.backup(dst_conn)
        dst_conn.commit()
        completed = True
    except sqlite3.Error as exc:
        raise SyncError(f"falha ao criar backup SQLite: {exc}", fatal=True) from exc
    finally:
        if dst_conn is not None:
            dst_conn.close()
        if src_conn is not None:
            src_conn.close()
        if not completed:
            remove_database_files(destination)
    os.chmod(destination, 0o600)


class StatePaths:
    def __init__(self, serial: str, state_root: Optional[Path] = None) -> None:
        base = Path(state_root) if state_root is not None else Path.home() / ".local" / "share" / "clearly"
        self.root = base
        self.directory = base / serial
        self.local_db = self.directory / "clearly.db"
        self.baseline = self.directory / "baseline.json"
        self.lock = self.directory / "sync.lock"
        self.backups = self.directory / "backups"
        self.cache = self.directory / "cache"

    def ensure(self) -> None:
        for directory in (self.root, self.directory, self.backups, self.cache):
            directory.mkdir(parents=True, exist_ok=True)
            os.chmod(directory, 0o700)
        if self.local_db.exists():
            os.chmod(self.local_db, 0o600)

    def write_temp(self, data: bytes, prefix: str = "snapshot") -> Path:
        fd, name = tempfile.mkstemp(prefix=f"{prefix}-", suffix=".db", dir=self.cache)
        path = Path(name)
        try:
            os.fchmod(fd, 0o600)
            with os.fdopen(fd, "wb") as handle:
                handle.write(data)
                handle.flush()
                os.fsync(handle.fileno())
        except BaseException:
            try:
                os.close(fd)
            except OSError:
                pass
            remove_database_files(path)
            raise
        return path

    def create_snapshot(self, source: Path, prefix: str = "local") -> Path:
        destination = self.cache / f"{prefix}-{uuid.uuid4().hex}.db"
        backup_database(source, destination)
        return destination

    def backup_path(self, side: str) -> Path:
        stamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%SZ")
        return self.backups / f"clearly-{side}-{stamp}-{uuid.uuid4().hex[:8]}.db"


class InstanceLock:
    def __init__(self, path: Path) -> None:
        self.path = Path(path)
        self.fd: Optional[int] = None

    def __enter__(self) -> "InstanceLock":
        self.path.parent.mkdir(parents=True, exist_ok=True)
        self.fd = os.open(self.path, os.O_CREAT | os.O_RDWR, 0o600)
        os.fchmod(self.fd, 0o600)
        try:
            fcntl.flock(self.fd, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError as exc:
            os.close(self.fd)
            self.fd = None
            raise SyncError("outra sincronização está em execução para este dispositivo", fatal=True) from exc
        return self

    def __exit__(self, exc_type, exc, traceback) -> None:
        if self.fd is not None:
            try:
                fcntl.flock(self.fd, fcntl.LOCK_UN)
            finally:
                os.close(self.fd)
                self.fd = None


def load_baseline(path: Path, serial: str, schema: Schema) -> Optional[Baseline]:
    if not Path(path).exists():
        return None
    try:
        data = json.loads(Path(path).read_text(encoding="utf-8"))
    except (OSError, ValueError) as exc:
        raise SyncError(f"baseline inválido: {exc}", fatal=True) from exc
    if (
        data.get("serial") != serial
        or data.get("schema_version") != schema.version
        or data.get("identity_hash") != schema.identity_hash
    ):
        raise SyncError("baseline incompatível com o dispositivo ou schema", fatal=True)
    android_hash = data.get("android_hash")
    linux_hash = data.get("linux_hash")
    if not isinstance(android_hash, str) or not isinstance(linux_hash, str):
        raise SyncError("baseline inválido: hashes ausentes", fatal=True)
    return Baseline(serial, schema.version, schema.identity_hash, android_hash, linux_hash)


def baseline_matches(baseline: Optional[Baseline], android_hash: str, linux_hash: str) -> bool:
    return (
        baseline is not None
        and baseline.android_hash == android_hash
        and baseline.linux_hash == linux_hash
    )


def save_baseline(path: Path, schema: Schema, serial: str, android_hash: str, linux_hash: str) -> None:
    payload = {
        "serial": serial,
        "schema_version": schema.version,
        "identity_hash": schema.identity_hash,
        "android_hash": android_hash,
        "linux_hash": linux_hash,
    }
    atomic_write_bytes(
        Path(path),
        (json.dumps(payload, indent=2, sort_keys=True) + "\n").encode("utf-8"),
    )


def install_local(paths: StatePaths, snapshot: Path) -> None:
    if paths.local_db.exists():
        raise SyncError("o banco local apareceu durante a importação inicial", fatal=True)
    data = Path(snapshot).read_bytes()
    atomic_write_bytes(paths.local_db, data)


@dataclass
class CommandResult:
    returncode: int
    stdout: bytes
    stderr: bytes

    def text(self) -> str:
        return self.stdout.decode("utf-8", "replace").strip()

    def error_text(self) -> str:
        return self.stderr.decode("utf-8", "replace").strip()


class Adb:
    def __init__(self, timeout: int = ADB_TIMEOUT_SECONDS) -> None:
        self.timeout = timeout

    def run(self, args: Sequence[str], stdin: Optional[bytes] = None) -> CommandResult:
        try:
            process = subprocess.run(
                ["adb", *args],
                input=stdin,
                stdout=subprocess.PIPE,
                stderr=subprocess.PIPE,
                timeout=self.timeout,
                check=False,
            )
        except FileNotFoundError as exc:
            raise SyncError("adb não encontrado no PATH", fatal=False) from exc
        except subprocess.TimeoutExpired as exc:
            raise SyncError("adb excedeu o tempo limite", fatal=False) from exc
        return CommandResult(process.returncode, process.stdout, process.stderr)


def discover_target(serial: str, adb: Adb) -> str:
    """Escolhe USB quando disponível; senão usa o serviço mDNS já pareado."""
    listing = adb.run(["devices", "-l"])
    if listing.returncode != 0:
        raise SyncError("falha ao listar dispositivos adb", fatal=False)
    usb: list[str] = []
    mdns: list[str] = []
    for line in listing.stdout.decode("utf-8", "replace").splitlines():
        parts = line.split()
        if len(parts) < 2 or parts[1] != "device":
            continue
        name = parts[0]
        if name == serial:
            usb.append(name)
        elif name.startswith(f"adb-{serial}-") and name.endswith("._adb-tls-connect._tcp"):
            mdns.append(name)
    target = usb[0] if usb else (sorted(mdns)[0] if mdns else None)
    if target is None:
        raise SyncError(
            f"dispositivo {serial} não encontrado por USB nem por mDNS já pareado",
            fatal=False,
        )
    verification = adb.run(["-s", target, "shell", "getprop", "ro.serialno"])
    if verification.returncode != 0:
        raise SyncError("não foi possível confirmar o serial do dispositivo", fatal=False)
    actual = verification.text()
    if actual != serial:
        raise SyncError("o serial informado por getprop ro.serialno não confere", fatal=True)
    return target


class AdbDevice:
    """Acesso ao banco do app debug por ``run-as``, sem copiar sobre o banco ativo."""

    def __init__(self, adb: Adb, target: str) -> None:
        self.adb = adb
        self.target = target

    def _shell(self, command: str, stdin: Optional[bytes] = None) -> CommandResult:
        return self.adb.run(["-s", self.target, "shell", "-T", command], stdin=stdin)

    def _remote_name(self) -> str:
        return f"cache/clearly-sync-{uuid.uuid4().hex}.db"

    def _remove(self, remote: str) -> None:
        try:
            self._shell(
                f"run-as {APP_ID} rm -f {remote} {remote}-wal {remote}-shm {remote}-journal"
            )
        except SyncError:
            pass

    def pull_snapshot(self) -> bytes:
        remote = self._remote_name()
        try:
            backup = self._shell(
                f'run-as {APP_ID} sqlite3 -readonly {REMOTE_DB} ".backup {remote}"'
            )
            if backup.returncode != 0:
                raise SyncError(
                    f"falha ao criar snapshot Android: {backup.error_text() or 'erro desconhecido'}",
                    fatal=False,
                )
            result = self.adb.run(
                ["-s", self.target, "exec-out", "run-as", APP_ID, "cat", remote]
            )
            if result.returncode != 0:
                raise SyncError(
                    f"falha ao ler snapshot Android: {result.error_text() or 'erro desconhecido'}",
                    fatal=False,
                )
            if not result.stdout:
                raise SyncError("snapshot Android vazio", fatal=False)
            return result.stdout
        finally:
            self._remove(remote)

    def _push(self, remote: str, data: bytes) -> None:
        result = self._shell(
            f"run-as {APP_ID} sh -c 'cat > {remote}'",
            stdin=data,
        )
        if result.returncode != 0:
            raise SyncError(
                f"falha ao enviar snapshot para o Android: {result.error_text() or 'erro desconhecido'}",
                fatal=False,
            )

    def apply_snapshots(
        self,
        old_snapshot: bytes,
        new_snapshot: bytes,
        sql_builder: Callable[[str, str], str],
    ) -> None:
        old_remote = self._remote_name()
        new_remote = self._remote_name()
        try:
            self._push(old_remote, old_snapshot)
            self._push(new_remote, new_snapshot)
            script = sql_builder(old_remote, new_remote)
            result = self._shell(
                f"run-as {APP_ID} sqlite3 -bail {REMOTE_DB}",
                stdin=script.encode("utf-8"),
            )
            if result.returncode != 0:
                detail = result.error_text() or "transação não confirmada"
                raise SyncError(
                    f"aplicação no Android abortada (possível divergência): {detail}",
                    fatal=False,
                )
        finally:
            self._remove(old_remote)
            self._remove(new_remote)

    def is_app_running(self) -> bool:
        result = self.adb.run(["-s", self.target, "shell", "pidof", APP_ID])
        if result.returncode == 0:
            return bool(result.stdout.strip())
        if result.returncode == 1:
            return False
        raise SyncError("falha ao verificar se o app está em execução", fatal=False)


def build_android_apply_sql(schema: Schema, old_path: str, new_path: str) -> str:
    """SQL fixo: confere divergência contra o snapshot anterior e troca só dados."""
    lines = [
        f"ATTACH DATABASE {sql_literal(old_path)} AS old;",
        f"ATTACH DATABASE {sql_literal(new_path)} AS new;",
        "BEGIN IMMEDIATE;",
        "CREATE TEMP TABLE clearly_sync_guard (ok INTEGER NOT NULL CHECK (ok = 1));",
    ]
    conditions: list[str] = []
    for table in schema.tables:
        columns = ", ".join(quote_ident(column) for column in table.columns)
        main_table = f"main.{quote_ident(table.name)}"
        old_table = f"old.{quote_ident(table.name)}"
        conditions.append(
            f"EXISTS(SELECT {columns} FROM {main_table} EXCEPT SELECT {columns} FROM {old_table})"
        )
        conditions.append(
            f"EXISTS(SELECT {columns} FROM {old_table} EXCEPT SELECT {columns} FROM {main_table})"
        )
    lines.append(
        "INSERT INTO clearly_sync_guard(ok) SELECT CASE WHEN\n  "
        + "\n  OR ".join(conditions)
        + "\nTHEN 0 ELSE 1 END;"
    )
    for table in schema.tables:
        columns = ", ".join(quote_ident(column) for column in table.columns)
        name = quote_ident(table.name)
        lines.append(f"DELETE FROM main.{name};")
        lines.append(f"INSERT INTO main.{name} ({columns}) SELECT {columns} FROM new.{name};")
    lines.append("COMMIT;")
    return "\n".join(lines) + "\n"


def apply_snapshot_to_local(
    local_path: Path,
    snapshot_path: Path,
    expected_old_hash: str,
    expected_new_hash: str,
    schema: Schema,
    busy_timeout_ms: int = 5000,
) -> None:
    """Aplica o snapshot no banco local dentro de BEGIN IMMEDIATE."""
    conn = open_readwrite(local_path, busy_timeout_ms)
    attached = False
    try:
        try:
            conn.execute("ATTACH DATABASE ? AS src", (str(snapshot_path),))
            attached = True
            conn.execute("BEGIN IMMEDIATE")
        except sqlite3.OperationalError as exc:
            raise SyncError(f"banco local ocupado; tente novamente: {exc}", fatal=False) from exc
        try:
            if logical_hash(conn, schema, "main") != expected_old_hash:
                raise SyncError("o banco local mudou durante a sincronização", fatal=True)
            if logical_hash(conn, schema, "src") != expected_new_hash:
                raise SyncError("o snapshot Android mudou durante a sincronização", fatal=True)
            for table in schema.tables:
                columns = ", ".join(quote_ident(column) for column in table.columns)
                name = quote_ident(table.name)
                conn.execute(f"DELETE FROM main.{name}")
                conn.execute(
                    f"INSERT INTO main.{name} ({columns}) SELECT {columns} FROM src.{name}"
                )
            if logical_hash(conn, schema, "main") != expected_new_hash:
                raise SyncError("o resultado local não confere; desfazendo", fatal=True)
            conn.execute("COMMIT")
        except BaseException:
            try:
                conn.execute("ROLLBACK")
            except sqlite3.Error:
                pass
            raise
    except sqlite3.Error as exc:
        raise SyncError(f"falha ao atualizar o banco local: {exc}", fatal=True) from exc
    finally:
        if attached:
            try:
                conn.execute("DETACH DATABASE src")
            except sqlite3.Error:
                pass
        conn.close()


def wait_for_app_closed(
    device: AdbDevice,
    sleep: Callable[[float], None] = time.sleep,
    timeout: int = APP_CLOSE_TIMEOUT_SECONDS,
    log: Callable[[str], None] = lambda message: None,
) -> None:
    deadline = time.monotonic() + max(0, timeout)
    while device.is_app_running():
        if time.monotonic() >= deadline:
            raise SyncError(
                "o app com.clearly ainda está aberto; feche o app e tente novamente",
                fatal=False,
            )
        log("Aguardando o app com.clearly fechar...")
        sleep(2)


def sync_once(
    serial: str,
    device: AdbDevice,
    schema: Schema,
    state_root: Optional[Path] = None,
    sleep: Callable[[float], None] = time.sleep,
    log: Callable[[str], None] = lambda message: None,
    app_close_timeout: int = APP_CLOSE_TIMEOUT_SECONDS,
) -> str:
    """Executa uma rodada de sincronização e devolve o resultado."""
    paths = StatePaths(serial, state_root)
    paths.ensure()
    with InstanceLock(paths.lock):
        log("Lendo snapshot do Android...")
        android_bytes = device.pull_snapshot()
        android_snapshot = paths.write_temp(android_bytes, "android")
        try:
            android_info = inspect_database(android_snapshot, schema)
            baseline = load_baseline(paths.baseline, serial, schema)

            if not paths.local_db.exists():
                log("Banco local ausente; importando do Android.")
                install_local(paths, android_snapshot)
                local_info = inspect_database(paths.local_db, schema)
                if local_info.logical_hash != android_info.logical_hash:
                    raise SyncError("a importação inicial não conferiu", fatal=True)
                save_baseline(
                    paths.baseline,
                    schema,
                    serial,
                    android_info.logical_hash,
                    android_info.logical_hash,
                )
                log("Importação inicial concluída.")
                return "importado"

            local_info = inspect_database(paths.local_db, schema)
            if local_info.logical_hash == android_info.logical_hash:
                if baseline_matches(
                    baseline, android_info.logical_hash, local_info.logical_hash
                ):
                    log("Bancos iguais.")
                else:
                    save_baseline(
                        paths.baseline,
                        schema,
                        serial,
                        android_info.logical_hash,
                        local_info.logical_hash,
                    )
                    log("Bancos iguais; baseline atualizada.")
                return "iguais"

            if baseline is None:
                raise SyncError(
                    "os bancos estão diferentes e não existe baseline; "
                    "nada foi sobrescrito. Resolva manualmente e tente novamente.",
                    fatal=True,
                )

            android_changed = android_info.logical_hash != baseline.android_hash
            linux_changed = local_info.logical_hash != baseline.linux_hash
            if android_changed and linux_changed:
                raise SyncError(
                    "Android e Linux mudaram desde a última sincronização; "
                    "nada foi sobrescrito. Resolva o conflito manualmente.",
                    fatal=True,
                )
            if not android_changed and not linux_changed:
                raise SyncError(
                    "baseline inconsistente: os bancos diferem, mas nenhum lado mudou. "
                    "Nada foi sobrescrito.",
                    fatal=True,
                )

            if android_changed:
                if android_info.empty and not local_info.empty:
                    raise SyncError(
                        "recusando propagar um banco Android vazio sobre o banco local populado",
                        fatal=True,
                    )
                log("Somente o Android mudou; atualizando o banco local.")
                previous = paths.backup_path("local")
                backup_database(paths.local_db, previous)
                apply_snapshot_to_local(
                    paths.local_db,
                    android_snapshot,
                    local_info.logical_hash,
                    android_info.logical_hash,
                    schema,
                )
                local_after = inspect_database(paths.local_db, schema)
                if local_after.logical_hash != android_info.logical_hash:
                    raise SyncError(
                        "o banco local divergiu após a atualização; "
                        "nada foi restaurado e o baseline não avançou",
                        fatal=True,
                    )
                save_baseline(
                    paths.baseline,
                    schema,
                    serial,
                    android_info.logical_hash,
                    android_info.logical_hash,
                )
                log("Banco local atualizado.")
                return "android-para-linux"

            if local_info.empty and not android_info.empty:
                raise SyncError(
                    "recusando propagar um banco local vazio sobre o Android populado",
                    fatal=True,
                )
            log("Somente o Linux mudou; aguardando o app fechar.")
            wait_for_app_closed(device, sleep=sleep, timeout=app_close_timeout, log=log)
            write_bytes_private(paths.backup_path("android"), android_bytes)
            local_snapshot = paths.create_snapshot(paths.local_db, "local")
            try:
                local_snapshot_info = inspect_database(local_snapshot, schema)
                if local_snapshot_info.logical_hash != local_info.logical_hash:
                    raise SyncError("o snapshot local não conferiu", fatal=True)
                device.apply_snapshots(
                    android_bytes,
                    local_snapshot.read_bytes(),
                    lambda old_name, new_name: build_android_apply_sql(schema, old_name, new_name),
                )
            finally:
                remove_database_files(local_snapshot)

            log("Conferindo o resultado no Android...")
            result_bytes = device.pull_snapshot()
            result_snapshot = paths.write_temp(result_bytes, "result")
            try:
                result_info = inspect_database(result_snapshot, schema)
            finally:
                remove_database_files(result_snapshot)
            if result_info.logical_hash != local_info.logical_hash:
                raise SyncError(
                    "o Android não conferiu após a atualização; baseline não avançou",
                    fatal=True,
                )
            save_baseline(
                paths.baseline,
                schema,
                serial,
                local_info.logical_hash,
                local_info.logical_hash,
            )
            log("Android atualizado.")
            return "linux-para-android"
        finally:
            remove_database_files(android_snapshot)


def parse_args(argv: Optional[Sequence[str]] = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Sincroniza o banco do Clearly entre Android (debug) e Linux.",
    )
    parser.add_argument(
        "--serial",
        required=True,
        help="serial de hardware alfanumérico do dispositivo Android",
    )
    parser.add_argument(
        "--once",
        action="store_true",
        help="executa uma única rodada e encerra",
    )
    parser.add_argument(
        "--interval",
        type=int,
        default=DEFAULT_INTERVAL_SECONDS,
        help="segundos entre rodadas no modo contínuo (padrão: 30)",
    )
    args = parser.parse_args(argv)
    if not SERIAL_PATTERN.fullmatch(args.serial):
        parser.error("--serial deve conter apenas letras e números")
    if args.interval <= 0:
        parser.error("--interval deve ser positivo")
    return args


def main(argv: Optional[Sequence[str]] = None) -> int:
    args = parse_args(argv)
    try:
        schema = load_schema()
    except SyncError as exc:
        print(f"erro: {exc}", file=sys.stderr)
        return 2

    adb = Adb()

    def run_once() -> str:
        target = discover_target(args.serial, adb)
        device = AdbDevice(adb, target)
        return sync_once(
            args.serial,
            device,
            schema,
            log=lambda message: print(message, file=sys.stderr),
        )

    if args.once:
        try:
            run_once()
            return 0
        except SyncError as exc:
            print(f"erro: {exc}", file=sys.stderr)
            return 2 if exc.fatal else 1
        except KeyboardInterrupt:
            return 0

    while True:
        try:
            run_once()
        except KeyboardInterrupt:
            return 0
        except SyncError as exc:
            print(f"erro: {exc}", file=sys.stderr)
            if exc.fatal:
                return 2
        try:
            time.sleep(args.interval)
        except KeyboardInterrupt:
            return 0


if __name__ == "__main__":
    sys.exit(main())
