import base64
import hashlib
import hmac
import json
import os
import re
import secrets
import sqlite3
import time
from contextlib import contextmanager
from datetime import datetime, timezone
from typing import Optional

import httpx
from fastapi import Depends, FastAPI, Header, HTTPException, Query, Request
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

DB_PATH = os.environ.get("CAMPORA_DB_PATH", "/srv/campora/api/data/campora.db")
BACKUP_DIR = os.environ.get("CAMPORA_BACKUP_DIR", "/srv/campora/backups")
QQ_APP_ID = os.environ.get("CAMPORA_QQ_APP_ID", "1906666851")
SESSION_SECRET = os.environ.get("CAMPORA_SESSION_SECRET", "")
ADMIN_TOKEN = os.environ.get("CAMPORA_ADMIN_TOKEN", "").strip()
SESSION_TTL_SECONDS = 30 * 24 * 3600
PASSWORD_ITERATIONS = 310_000
ADMIN_FAIL_WINDOW_SECONDS = 300
ADMIN_MAX_FAILURES = 6
ACCOUNT_UID_LENGTH = 8
ACCOUNT_UID_RE = re.compile(r"^[1-9][0-9]{7}$")
EMAIL_RE = re.compile(r"^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,63}$")
NOTICE_ID_RE = re.compile(r"^[A-Za-z0-9._:-]{1,64}$")

DEFAULT_APP_VERSION = {
    "latestVersionName": "1.3.6",
    "latestVersionCode": 100,
    "minSupportedVersionCode": 80,
    "forceUpdate": False,
    "releaseNotes": "Campora 1.3.6：经典标签栏恢复原底部渐进模糊，新增「个性化」独立设置菜单，全站小字提示统一前置圆圈感叹号，设置与学校页及子页取消退出滑动位置记忆，日常频道抽屉禁止下滑关闭并改为松手提交排序，并按课程表风格重构考试页面。",
    "downloadUrl": "https://github.com/ChenDNDN/Campora/releases/latest",
}

_admin_failures: dict[str, list[float]] = {}

app = FastAPI(title="Campora API", version="1.2.0")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["https://campora.cn", "https://www.campora.cn"],
    allow_methods=["GET", "POST", "PUT", "DELETE", "OPTIONS"],
    allow_headers=["Authorization", "Content-Type", "X-Admin-Token"],
)


@contextmanager
def get_db():
    conn = sqlite3.connect(DB_PATH, timeout=10.0)
    conn.row_factory = sqlite3.Row
    try:
        conn.execute("PRAGMA foreign_keys=ON;")
        yield conn
        conn.commit()
    finally:
        conn.close()


def _is_trivial_numeric_uid(uid: str) -> bool:
    if len(set(uid)) <= 2:
        return True
    if uid in ("12345678", "23456789", "87654321", "98765432"):
        return True
    return False


def _random_numeric_uid() -> str:
    while True:
        candidate = str(secrets.randbelow(90_000_000) + 10_000_000)
        if not _is_trivial_numeric_uid(candidate):
            return candidate


def normalize_account_uid_query(raw: str) -> str:
    return re.sub(r"[\s-]+", "", (raw or "").strip())


def format_account_uid(raw: str) -> str:
    compact = normalize_account_uid_query(raw)
    if ACCOUNT_UID_RE.match(compact):
        return f"{compact[:4]} {compact[4:]}"
    return (raw or "").strip()


def generate_account_uid(conn: sqlite3.Connection) -> str:
    for _ in range(64):
        candidate = _random_numeric_uid()
        if not conn.execute(
            "SELECT 1 FROM users WHERE account_uid = ?", (candidate,)
        ).fetchone():
            return candidate
    raise RuntimeError("failed_to_allocate_account_uid")


def normalize_email(raw: str) -> str:
    email = raw.strip().lower()
    if len(email) > 128 or not EMAIL_RE.match(email):
        raise HTTPException(status_code=400, detail="invalid_email")
    return email


def hash_password(password: str) -> str:
    if len(password) < 8 or len(password) > 128:
        raise HTTPException(status_code=400, detail="invalid_password_length")
    salt = secrets.token_bytes(16)
    dk = hashlib.pbkdf2_hmac(
        "sha256", password.encode("utf-8"), salt, PASSWORD_ITERATIONS
    )
    return (
        f"pbkdf2_sha256${PASSWORD_ITERATIONS}$"
        f"{base64.b64encode(salt).decode('ascii')}$"
        f"{base64.b64encode(dk).decode('ascii')}"
    )


def verify_password(password: str, stored: str) -> bool:
    if not stored or not stored.startswith("pbkdf2_sha256$"):
        return False
    try:
        _, iters_str, salt_b64, dk_b64 = stored.split("$", 3)
        iters = int(iters_str)
        salt = base64.b64decode(salt_b64)
        expected = base64.b64decode(dk_b64)
        actual = hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), salt, iters)
        return hmac.compare_digest(actual, expected)
    except Exception:
        return False


def format_user(row: dict) -> dict:
    qq_openid = (row.get("qq_openid") or "").strip()
    email = (row.get("email") or "").strip()
    return {
        "id": row["id"],
        "account_uid": format_account_uid(row.get("account_uid") or ""),
        "email": email,
        "qq_bound": bool(qq_openid),
        "qq_openid": qq_openid,
        "nickname": (row.get("nickname") or "").strip(),
        "avatar_url": (row.get("avatar_url") or "").strip(),
        "has_password": bool(row.get("password_hash")),
        "created_at": row["created_at"],
        "last_login_at": row["last_login_at"],
    }


def _migrate_users_table(conn: sqlite3.Connection) -> None:
    cols = {
        r["name"]: r for r in conn.execute("PRAGMA table_info(users)").fetchall()
    }
    if not cols:
        return
    needs_rebuild = (
        "account_uid" not in cols
        or "email" not in cols
        or "password_hash" not in cols
        or (cols.get("qq_openid") and cols["qq_openid"]["notnull"] == 1)
    )
    if not needs_rebuild:
        rows = conn.execute("SELECT id, account_uid FROM users").fetchall()
        for row in rows:
            current = (row["account_uid"] or "").strip()
            if ACCOUNT_UID_RE.match(current):
                continue
            compact = normalize_account_uid_query(current)
            if ACCOUNT_UID_RE.match(compact) and not conn.execute(
                "SELECT 1 FROM users WHERE account_uid = ? AND id != ?",
                (compact, row["id"]),
            ).fetchone():
                new_uid = compact
            else:
                new_uid = generate_account_uid(conn)
            conn.execute(
                "UPDATE users SET account_uid = ? WHERE id = ?",
                (new_uid, row["id"]),
            )
        return

    conn.execute("PRAGMA foreign_keys=OFF;")
    conn.execute(
        """
        CREATE TABLE users_v2 (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            account_uid TEXT UNIQUE NOT NULL,
            email TEXT UNIQUE,
            password_hash TEXT NOT NULL DEFAULT '',
            qq_openid TEXT UNIQUE,
            qq_unionid TEXT NOT NULL DEFAULT '',
            nickname TEXT NOT NULL DEFAULT '',
            avatar_url TEXT NOT NULL DEFAULT '',
            created_at INTEGER NOT NULL,
            last_login_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL
        )
        """
    )
    old_rows = conn.execute("SELECT * FROM users").fetchall()
    used_uids: set[str] = set()
    for r in old_rows:
        r_dict = dict(r)
        uid = normalize_account_uid_query(r_dict.get("account_uid") or "")
        while not ACCOUNT_UID_RE.match(uid) or uid in used_uids:
            uid = _random_numeric_uid()
        used_uids.add(uid)
        qq_openid = (r_dict.get("qq_openid") or "").strip() or None
        email = (r_dict.get("email") or "").strip().lower() or None
        conn.execute(
            """
            INSERT INTO users_v2 (
                id, account_uid, email, password_hash, qq_openid, qq_unionid,
                nickname, avatar_url, created_at, last_login_at, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (
                r_dict["id"],
                uid,
                email,
                r_dict.get("password_hash") or "",
                qq_openid,
                r_dict.get("qq_unionid") or "",
                r_dict.get("nickname") or "",
                r_dict.get("avatar_url") or "",
                r_dict["created_at"],
                r_dict["last_login_at"],
                r_dict["updated_at"],
            ),
        )
    conn.execute("DROP TABLE users;")
    conn.execute("ALTER TABLE users_v2 RENAME TO users;")
    conn.execute("PRAGMA foreign_keys=ON;")


def init_db() -> None:
    os.makedirs(os.path.dirname(DB_PATH), exist_ok=True)
    with get_db() as conn:
        conn.execute("PRAGMA journal_mode=WAL;")
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                account_uid TEXT UNIQUE NOT NULL,
                email TEXT UNIQUE,
                password_hash TEXT NOT NULL DEFAULT '',
                qq_openid TEXT UNIQUE,
                qq_unionid TEXT NOT NULL DEFAULT '',
                nickname TEXT NOT NULL DEFAULT '',
                avatar_url TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                last_login_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """
        )
        _migrate_users_table(conn)
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS sessions (
                token_hash TEXT PRIMARY KEY,
                user_id INTEGER NOT NULL,
                created_at INTEGER NOT NULL,
                expires_at INTEGER NOT NULL,
                FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
            )
            """
        )
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS notices (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                content TEXT NOT NULL,
                level TEXT NOT NULL DEFAULT 'info',
                published_at INTEGER NOT NULL,
                active INTEGER NOT NULL DEFAULT 1
            )
            """
        )
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS app_config (
                key TEXT PRIMARY KEY,
                value TEXT NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """
        )


init_db()


def hash_token(raw_token: str) -> str:
    if not SESSION_SECRET:
        raise RuntimeError("CAMPORA_SESSION_SECRET is not configured")
    return hmac.new(
        SESSION_SECRET.encode("utf-8"),
        raw_token.encode("utf-8"),
        hashlib.sha256,
    ).hexdigest()


def parse_qq_json(text: str) -> dict:
    body = text.strip()
    if body.startswith("callback(") and body.endswith(");"):
        body = body[len("callback(") : -2].strip()
    elif body.startswith("callback(") and body.endswith(")"):
        body = body[len("callback(") : -1].strip()
    return json.loads(body)


async def verify_qq_access_token(access_token: str) -> tuple[str, str, str, str]:
    async with httpx.AsyncClient(timeout=10.0) as client:
        me_resp = await client.get(
            "https://graph.qq.com/oauth2.0/me",
            params={"access_token": access_token, "unionid": "1", "fmt": "json"},
        )
        try:
            me_data = parse_qq_json(me_resp.text)
        except Exception:
            raise HTTPException(status_code=502, detail="qq_me_parse_failed")

        if "error" in me_data or "openid" not in me_data:
            raise HTTPException(status_code=401, detail="qq_token_invalid")
        if str(me_data.get("client_id", "")) != QQ_APP_ID:
            raise HTTPException(status_code=401, detail="qq_app_id_mismatch")

        openid = str(me_data["openid"]).strip()
        unionid = str(me_data.get("unionid", "")).strip()

        info_resp = await client.get(
            "https://graph.qq.com/user/get_user_info",
            params={
                "access_token": access_token,
                "oauth_consumer_key": QQ_APP_ID,
                "openid": openid,
            },
        )
        nickname = ""
        avatar_url = ""
        try:
            info_data = info_resp.json()
            if info_data.get("ret") == 0:
                nickname = str(info_data.get("nickname", "")).strip()[:64]
                raw_avatar = str(
                    info_data.get("figureurl_qq_2")
                    or info_data.get("figureurl_qq_1")
                    or ""
                ).strip()
                if raw_avatar.startswith("http://"):
                    raw_avatar = "https://" + raw_avatar[len("http://") :]
                avatar_url = raw_avatar
        except Exception:
            pass
    return openid, unionid, nickname, avatar_url


def issue_session(conn: sqlite3.Connection, user_id: int, now: int) -> tuple[str, int, dict]:
    expires_at = now + SESSION_TTL_SECONDS
    raw_token = secrets.token_urlsafe(32)
    token_hash = hash_token(raw_token)
    conn.execute("DELETE FROM sessions WHERE expires_at <= ?", (now,))
    conn.execute(
        "INSERT INTO sessions (token_hash, user_id, created_at, expires_at) VALUES (?, ?, ?, ?)",
        (token_hash, user_id, now, expires_at),
    )
    row = conn.execute("SELECT * FROM users WHERE id = ?", (user_id,)).fetchone()
    return raw_token, expires_at, format_user(dict(row))


def require_user(authorization: Optional[str] = Header(default=None)):
    if not authorization or not authorization.startswith("Bearer "):
        raise HTTPException(status_code=401, detail="missing_bearer_token")
    raw_token = authorization[7:].strip()
    if not raw_token:
        raise HTTPException(status_code=401, detail="empty_bearer_token")
    token_hash = hash_token(raw_token)
    now = int(time.time())
    with get_db() as conn:
        row = conn.execute(
            """
            SELECT u.*, s.expires_at
            FROM sessions s
            JOIN users u ON u.id = s.user_id
            WHERE s.token_hash = ?
            """,
            (token_hash,),
        ).fetchone()
        if not row or row["expires_at"] <= now:
            conn.execute("DELETE FROM sessions WHERE token_hash = ?", (token_hash,))
            raise HTTPException(status_code=401, detail="invalid_or_expired_token")
        return dict(row), token_hash


class QqLoginRequest(BaseModel):
    access_token: str = Field(..., min_length=8, max_length=512)


class EmailRegisterRequest(BaseModel):
    email: str = Field(..., min_length=5, max_length=128)
    password: str = Field(..., min_length=8, max_length=128)
    nickname: str = Field(default="", max_length=64)


class EmailLoginRequest(BaseModel):
    identifier: str = Field(..., min_length=3, max_length=128)
    password: str = Field(..., min_length=1, max_length=128)


class BindEmailRequest(BaseModel):
    email: str = Field(..., min_length=5, max_length=128)
    password: str = Field(..., min_length=8, max_length=128)


class UpdateProfileRequest(BaseModel):
    nickname: str = Field(..., min_length=1, max_length=64)


@app.get("/health")
def health():
    return {"status": "ok", "service": "campora-api", "time": int(time.time())}


def load_app_version(conn: sqlite3.Connection) -> dict:
    row = conn.execute(
        "SELECT value FROM app_config WHERE key = 'app_version'"
    ).fetchone()
    if not row:
        return dict(DEFAULT_APP_VERSION)
    try:
        parsed = json.loads(row["value"])
        if not isinstance(parsed, dict):
            return dict(DEFAULT_APP_VERSION)
        merged = dict(DEFAULT_APP_VERSION)
        merged.update(parsed)
        return merged
    except Exception:
        return dict(DEFAULT_APP_VERSION)


def _client_ip(request: Request) -> str:
    xff = (request.headers.get("x-forwarded-for") or "").split(",")[0].strip()
    if xff:
        return xff[:64]
    real_ip = (request.headers.get("x-real-ip") or "").strip()
    if real_ip:
        return real_ip[:64]
    return request.client.host if request.client else "unknown"


def require_admin(
    request: Request,
    x_admin_token: Optional[str] = Header(default=None, alias="X-Admin-Token"),
) -> bool:
    if len(ADMIN_TOKEN) < 24:
        raise HTTPException(status_code=503, detail="admin_not_configured")
    ip = _client_ip(request)
    now = time.time()
    recent = [t for t in _admin_failures.get(ip, []) if now - t < ADMIN_FAIL_WINDOW_SECONDS]
    if len(recent) >= ADMIN_MAX_FAILURES:
        _admin_failures[ip] = recent
        raise HTTPException(status_code=429, detail="too_many_admin_attempts")
    provided = (x_admin_token or "").strip()
    if not provided or not hmac.compare_digest(provided, ADMIN_TOKEN):
        recent.append(now)
        _admin_failures[ip] = recent
        raise HTTPException(status_code=401, detail="invalid_admin_token")
    _admin_failures.pop(ip, None)
    return True


def _db_total_bytes() -> int:
    total = 0
    for suffix in ("", "-wal", "-shm"):
        path = DB_PATH + suffix
        if os.path.exists(path):
            total += os.path.getsize(path)
    return total


def _list_backups() -> list[dict]:
    if not os.path.isdir(BACKUP_DIR):
        return []
    items = []
    for name in sorted(os.listdir(BACKUP_DIR), reverse=True):
        if not name.endswith(".db"):
            continue
        full = os.path.join(BACKUP_DIR, name)
        if not os.path.isfile(full):
            continue
        st = os.stat(full)
        items.append(
            {
                "name": name,
                "size_bytes": st.st_size,
                "modified_at": int(st.st_mtime),
            }
        )
    return items[:30]


class AdminNoticeRequest(BaseModel):
    id: str = Field(..., min_length=1, max_length=64)
    title: str = Field(..., min_length=1, max_length=120)
    content: str = Field(..., min_length=1, max_length=500)
    level: str = Field(default="info", max_length=16)
    active: bool = True


class AdminAppVersionRequest(BaseModel):
    latestVersionName: str = Field(..., min_length=1, max_length=32)
    latestVersionCode: int = Field(..., ge=1, le=999999)
    minSupportedVersionCode: int = Field(default=80, ge=0, le=999999)
    forceUpdate: bool = False
    releaseNotes: str = Field(default="", max_length=1000)
    downloadUrl: str = Field(..., min_length=10, max_length=512)


@app.get("/v1/app/version")
def app_version():
    with get_db() as conn:
        return load_app_version(conn)


@app.get("/v1/notices")
def list_notices():
    with get_db() as conn:
        rows = conn.execute(
            """
            SELECT id, title, content, level, published_at
            FROM notices
            WHERE active = 1
            ORDER BY published_at DESC
            LIMIT 20
            """
        ).fetchall()
    return {"items": [dict(r) for r in rows]}


@app.post("/v1/auth/register")
def register_with_email(req: EmailRegisterRequest):
    email = normalize_email(req.email)
    pw_hash = hash_password(req.password)
    nickname = req.nickname.strip()[:64] or email.split("@", 1)[0][:32]
    now = int(time.time())

    with get_db() as conn:
        if conn.execute("SELECT 1 FROM users WHERE email = ?", (email,)).fetchone():
            raise HTTPException(status_code=409, detail="email_already_registered")
        account_uid = generate_account_uid(conn)
        cur = conn.execute(
            """
            INSERT INTO users (
                account_uid, email, password_hash, qq_openid, qq_unionid,
                nickname, avatar_url, created_at, last_login_at, updated_at
            ) VALUES (?, ?, ?, NULL, '', ?, '', ?, ?, ?)
            """,
            (account_uid, email, pw_hash, nickname, now, now, now),
        )
        raw_token, expires_at, user = issue_session(conn, cur.lastrowid, now)

    return {"token": raw_token, "expires_at": expires_at, "user": user}


@app.post("/v1/auth/login")
def login_with_email_or_uid(req: EmailLoginRequest):
    ident = req.identifier.strip()
    now = int(time.time())
    with get_db() as conn:
        if "@" in ident:
            row = conn.execute(
                "SELECT * FROM users WHERE email = ?", (ident.lower(),)
            ).fetchone()
        else:
            compact_uid = normalize_account_uid_query(ident)
            row = conn.execute(
                "SELECT * FROM users WHERE UPPER(account_uid) = ?",
                (compact_uid.upper(),),
            ).fetchone()
        if not row or not verify_password(req.password, row["password_hash"]):
            raise HTTPException(status_code=401, detail="invalid_credentials")
        conn.execute(
            "UPDATE users SET last_login_at = ?, updated_at = ? WHERE id = ?",
            (now, now, row["id"]),
        )
        raw_token, expires_at, user = issue_session(conn, row["id"], now)

    return {"token": raw_token, "expires_at": expires_at, "user": user}


@app.post("/v1/auth/qq")
async def login_with_qq(req: QqLoginRequest):
    openid, unionid, nickname, avatar_url = await verify_qq_access_token(
        req.access_token
    )
    now = int(time.time())

    with get_db() as conn:
        existing = conn.execute(
            "SELECT * FROM users WHERE qq_openid = ?", (openid,)
        ).fetchone()
        if existing:
            user_id = existing["id"]
            final_nick = existing["nickname"] or nickname
            final_avatar = avatar_url or existing["avatar_url"]
            conn.execute(
                """
                UPDATE users
                SET qq_unionid = COALESCE(NULLIF(?, ''), qq_unionid),
                    nickname = ?,
                    avatar_url = ?,
                    last_login_at = ?,
                    updated_at = ?
                WHERE id = ?
                """,
                (unionid, final_nick, final_avatar, now, now, user_id),
            )
        else:
            account_uid = generate_account_uid(conn)
            cur = conn.execute(
                """
                INSERT INTO users (
                    account_uid, email, password_hash, qq_openid, qq_unionid,
                    nickname, avatar_url, created_at, last_login_at, updated_at
                ) VALUES (?, NULL, '', ?, ?, ?, ?, ?, ?, ?)
                """,
                (account_uid, openid, unionid, nickname, avatar_url, now, now, now),
            )
            user_id = cur.lastrowid

        raw_token, expires_at, user = issue_session(conn, user_id, now)

    return {"token": raw_token, "expires_at": expires_at, "user": user}


@app.post("/v1/account/bind/email")
def bind_email(req: BindEmailRequest, auth=Depends(require_user)):
    user_row, _ = auth
    email = normalize_email(req.email)
    pw_hash = hash_password(req.password)
    now = int(time.time())

    with get_db() as conn:
        conflict = conn.execute(
            "SELECT id FROM users WHERE email = ? AND id != ?",
            (email, user_row["id"]),
        ).fetchone()
        if conflict:
            raise HTTPException(status_code=409, detail="email_already_bound")
        conn.execute(
            """
            UPDATE users
            SET email = ?, password_hash = ?, updated_at = ?
            WHERE id = ?
            """,
            (email, pw_hash, now, user_row["id"]),
        )
        updated = conn.execute(
            "SELECT * FROM users WHERE id = ?", (user_row["id"],)
        ).fetchone()
    return {"user": format_user(dict(updated))}


@app.post("/v1/account/bind/qq")
async def bind_qq(req: QqLoginRequest, auth=Depends(require_user)):
    user_row, _ = auth
    openid, unionid, nickname, avatar_url = await verify_qq_access_token(
        req.access_token
    )
    now = int(time.time())

    with get_db() as conn:
        conflict = conn.execute(
            "SELECT id FROM users WHERE qq_openid = ? AND id != ?",
            (openid, user_row["id"]),
        ).fetchone()
        if conflict:
            raise HTTPException(status_code=409, detail="qq_already_bound")
        final_nick = user_row["nickname"] or nickname
        final_avatar = user_row["avatar_url"] or avatar_url
        conn.execute(
            """
            UPDATE users
            SET qq_openid = ?,
                qq_unionid = COALESCE(NULLIF(?, ''), qq_unionid),
                nickname = ?,
                avatar_url = ?,
                updated_at = ?
            WHERE id = ?
            """,
            (openid, unionid, final_nick, final_avatar, now, user_row["id"]),
        )
        updated = conn.execute(
            "SELECT * FROM users WHERE id = ?", (user_row["id"],)
        ).fetchone()
    return {"user": format_user(dict(updated))}


@app.delete("/v1/account/bind/email")
def unbind_email(auth=Depends(require_user)):
    user_row, _ = auth
    if not (user_row.get("qq_openid") or "").strip():
        raise HTTPException(status_code=400, detail="cannot_unbind_last_method")
    now = int(time.time())
    with get_db() as conn:
        conn.execute(
            "UPDATE users SET email = NULL, password_hash = '', updated_at = ? WHERE id = ?",
            (now, user_row["id"]),
        )
        updated = conn.execute(
            "SELECT * FROM users WHERE id = ?", (user_row["id"],)
        ).fetchone()
    return {"user": format_user(dict(updated))}


@app.delete("/v1/account/bind/qq")
def unbind_qq(auth=Depends(require_user)):
    user_row, _ = auth
    if not (user_row.get("email") or "").strip() or not user_row.get("password_hash"):
        raise HTTPException(status_code=400, detail="cannot_unbind_last_method")
    now = int(time.time())
    with get_db() as conn:
        conn.execute(
            "UPDATE users SET qq_openid = NULL, qq_unionid = '', updated_at = ? WHERE id = ?",
            (now, user_row["id"]),
        )
        updated = conn.execute(
            "SELECT * FROM users WHERE id = ?", (user_row["id"],)
        ).fetchone()
    return {"user": format_user(dict(updated))}


@app.post("/v1/account/profile")
def update_profile(req: UpdateProfileRequest, auth=Depends(require_user)):
    user_row, _ = auth
    nickname = req.nickname.strip()[:64]
    if not nickname:
        raise HTTPException(status_code=400, detail="invalid_nickname")
    now = int(time.time())
    with get_db() as conn:
        conn.execute(
            "UPDATE users SET nickname = ?, updated_at = ? WHERE id = ?",
            (nickname, now, user_row["id"]),
        )
        updated = conn.execute(
            "SELECT * FROM users WHERE id = ?", (user_row["id"],)
        ).fetchone()
    return {"user": format_user(dict(updated))}


@app.get("/v1/me")
def get_me(auth=Depends(require_user)):
    user, _ = auth
    return {"user": format_user(user)}


@app.post("/v1/auth/logout")
def logout(auth=Depends(require_user)):
    _, token_hash = auth
    with get_db() as conn:
        conn.execute("DELETE FROM sessions WHERE token_hash = ?", (token_hash,))
    return {"ok": True}


@app.delete("/v1/me")
def delete_me(auth=Depends(require_user)):
    user, _ = auth
    with get_db() as conn:
        conn.execute("DELETE FROM users WHERE id = ?", (user["id"],))
    return {"deleted": True}


# ---------------------------------------------------------------------------
# Admin API (protected by CAMPORA_ADMIN_TOKEN + per-IP failure rate limiting)
# ---------------------------------------------------------------------------


@app.get("/v1/admin/overview")
def admin_overview(_: bool = Depends(require_admin)):
    now = int(time.time())
    day_ago = now - 86400
    week_ago = now - 7 * 86400
    with get_db() as conn:
        total_users = conn.execute("SELECT COUNT(*) FROM users").fetchone()[0]
        email_users = conn.execute(
            "SELECT COUNT(*) FROM users WHERE email IS NOT NULL AND email != ''"
        ).fetchone()[0]
        qq_users = conn.execute(
            "SELECT COUNT(*) FROM users WHERE qq_openid IS NOT NULL AND qq_openid != ''"
        ).fetchone()[0]
        dual_users = conn.execute(
            "SELECT COUNT(*) FROM users WHERE email IS NOT NULL AND email != '' AND qq_openid IS NOT NULL AND qq_openid != ''"
        ).fetchone()[0]
        active_24h = conn.execute(
            "SELECT COUNT(*) FROM users WHERE last_login_at >= ?", (day_ago,)
        ).fetchone()[0]
        new_7d = conn.execute(
            "SELECT COUNT(*) FROM users WHERE created_at >= ?", (week_ago,)
        ).fetchone()[0]
        active_sessions = conn.execute(
            "SELECT COUNT(*) FROM sessions WHERE expires_at > ?", (now,)
        ).fetchone()[0]
        active_notices = conn.execute(
            "SELECT COUNT(*) FROM notices WHERE active = 1"
        ).fetchone()[0]
        total_notices = conn.execute("SELECT COUNT(*) FROM notices").fetchone()[0]
        version_cfg = load_app_version(conn)
    backups = _list_backups()
    return {
        "server_time": now,
        "users": {
            "total": total_users,
            "email_bound": email_users,
            "qq_bound": qq_users,
            "dual_bound": dual_users,
            "active_24h": active_24h,
            "new_7d": new_7d,
        },
        "active_sessions": active_sessions,
        "notices": {"active": active_notices, "total": total_notices},
        "db_bytes": _db_total_bytes(),
        "backups": {
            "count": len(backups),
            "latest": backups[0] if backups else None,
        },
        "app_version": version_cfg,
    }


@app.get("/v1/admin/users")
def admin_list_users(
    q: str = Query(default="", max_length=64),
    limit: int = Query(default=50, ge=1, le=200),
    offset: int = Query(default=0, ge=0),
    _: bool = Depends(require_admin),
):
    now = int(time.time())
    term = q.strip()
    with get_db() as conn:
        if term:
            like = f"%{term}%"
            compact_term = normalize_account_uid_query(term)
            uid_like = f"%{compact_term}%" if compact_term else like
            total = conn.execute(
                """
                SELECT COUNT(*) FROM users
                WHERE UPPER(account_uid) LIKE UPPER(?)
                   OR LOWER(COALESCE(email, '')) LIKE LOWER(?)
                   OR LOWER(nickname) LIKE LOWER(?)
                """,
                (uid_like, like, like),
            ).fetchone()[0]
            rows = conn.execute(
                """
                SELECT u.*, (
                    SELECT COUNT(*) FROM sessions s
                    WHERE s.user_id = u.id AND s.expires_at > ?
                ) AS active_sessions
                FROM users u
                WHERE UPPER(u.account_uid) LIKE UPPER(?)
                   OR LOWER(COALESCE(u.email, '')) LIKE LOWER(?)
                   OR LOWER(u.nickname) LIKE LOWER(?)
                ORDER BY u.id DESC
                LIMIT ? OFFSET ?
                """,
                (now, uid_like, like, like, limit, offset),
            ).fetchall()
        else:
            total = conn.execute("SELECT COUNT(*) FROM users").fetchone()[0]
            rows = conn.execute(
                """
                SELECT u.*, (
                    SELECT COUNT(*) FROM sessions s
                    WHERE s.user_id = u.id AND s.expires_at > ?
                ) AS active_sessions
                FROM users u
                ORDER BY u.id DESC
                LIMIT ? OFFSET ?
                """,
                (now, limit, offset),
            ).fetchall()
    items = []
    for r in rows:
        rd = dict(r)
        formatted = format_user(rd)
        formatted["active_sessions"] = rd.get("active_sessions", 0)
        items.append(formatted)
    return {"total": total, "items": items}


@app.post("/v1/admin/users/{user_id}/kick")
def admin_kick_user(user_id: int, _: bool = Depends(require_admin)):
    with get_db() as conn:
        if not conn.execute("SELECT 1 FROM users WHERE id = ?", (user_id,)).fetchone():
            raise HTTPException(status_code=404, detail="user_not_found")
        cur = conn.execute("DELETE FROM sessions WHERE user_id = ?", (user_id,))
    return {"revoked_sessions": cur.rowcount}


@app.delete("/v1/admin/users/{user_id}")
def admin_delete_user(user_id: int, _: bool = Depends(require_admin)):
    with get_db() as conn:
        cur = conn.execute("DELETE FROM users WHERE id = ?", (user_id,))
        if cur.rowcount == 0:
            raise HTTPException(status_code=404, detail="user_not_found")
    return {"deleted": True}


@app.get("/v1/admin/notices")
def admin_list_notices(_: bool = Depends(require_admin)):
    with get_db() as conn:
        rows = conn.execute(
            """
            SELECT id, title, content, level, published_at, active
            FROM notices
            ORDER BY active DESC, published_at DESC
            LIMIT 100
            """
        ).fetchall()
    return {"items": [dict(r) for r in rows]}


@app.post("/v1/admin/notices")
def admin_upsert_notice(req: AdminNoticeRequest, _: bool = Depends(require_admin)):
    nid = req.id.strip()
    if not NOTICE_ID_RE.match(nid):
        raise HTTPException(status_code=400, detail="invalid_notice_id")
    level = req.level.strip().lower()
    if level not in ("info", "warn", "error"):
        level = "info"
    now = int(time.time())
    with get_db() as conn:
        existing = conn.execute(
            "SELECT published_at FROM notices WHERE id = ?", (nid,)
        ).fetchone()
        published_at = existing["published_at"] if existing else now
        conn.execute(
            """
            INSERT OR REPLACE INTO notices (id, title, content, level, published_at, active)
            VALUES (?, ?, ?, ?, ?, ?)
            """,
            (nid, req.title.strip(), req.content.strip(), level, published_at, 1 if req.active else 0),
        )
        row = conn.execute(
            "SELECT id, title, content, level, published_at, active FROM notices WHERE id = ?",
            (nid,),
        ).fetchone()
    return {"notice": dict(row)}


@app.post("/v1/admin/notices/{notice_id}/toggle")
def admin_toggle_notice(notice_id: str, _: bool = Depends(require_admin)):
    with get_db() as conn:
        row = conn.execute(
            "SELECT active FROM notices WHERE id = ?", (notice_id,)
        ).fetchone()
        if not row:
            raise HTTPException(status_code=404, detail="notice_not_found")
        next_active = 0 if row["active"] else 1
        conn.execute(
            "UPDATE notices SET active = ? WHERE id = ?", (next_active, notice_id)
        )
        updated = conn.execute(
            "SELECT id, title, content, level, published_at, active FROM notices WHERE id = ?",
            (notice_id,),
        ).fetchone()
    return {"notice": dict(updated)}


@app.delete("/v1/admin/notices/{notice_id}")
def admin_delete_notice(notice_id: str, _: bool = Depends(require_admin)):
    with get_db() as conn:
        cur = conn.execute("DELETE FROM notices WHERE id = ?", (notice_id,))
        if cur.rowcount == 0:
            raise HTTPException(status_code=404, detail="notice_not_found")
    return {"deleted": True}


@app.get("/v1/admin/app-version")
def admin_get_app_version(_: bool = Depends(require_admin)):
    with get_db() as conn:
        return load_app_version(conn)


@app.put("/v1/admin/app-version")
def admin_put_app_version(req: AdminAppVersionRequest, _: bool = Depends(require_admin)):
    url = req.downloadUrl.strip()
    if not url.startswith("https://") or "@" in url.split("/", 3)[2]:
        raise HTTPException(status_code=400, detail="invalid_download_url")
    payload = {
        "latestVersionName": req.latestVersionName.strip(),
        "latestVersionCode": req.latestVersionCode,
        "minSupportedVersionCode": req.minSupportedVersionCode,
        "forceUpdate": bool(req.forceUpdate),
        "releaseNotes": req.releaseNotes.strip(),
        "downloadUrl": url,
    }
    now = int(time.time())
    with get_db() as conn:
        conn.execute(
            """
            INSERT OR REPLACE INTO app_config (key, value, updated_at)
            VALUES ('app_version', ?, ?)
            """,
            (json.dumps(payload, ensure_ascii=False), now),
        )
    return payload


@app.get("/v1/admin/backups")
def admin_list_backups(_: bool = Depends(require_admin)):
    return {"items": _list_backups()}


@app.post("/v1/admin/backups")
def admin_create_backup(_: bool = Depends(require_admin)):
    os.makedirs(BACKUP_DIR, exist_ok=True)
    stamp = datetime.now(timezone.utc).strftime("%Y%m%d-%H%M%S")
    name = f"campora-{stamp}.db"
    dst_path = os.path.join(BACKUP_DIR, name)
    with get_db() as src_conn:
        dst_conn = sqlite3.connect(dst_path)
        try:
            src_conn.backup(dst_conn)
        finally:
            dst_conn.close()
    # Keep newest 30 backups
    all_files = sorted(
        f for f in os.listdir(BACKUP_DIR) if f.endswith(".db")
    )
    for stale in all_files[:-30]:
        try:
            os.remove(os.path.join(BACKUP_DIR, stale))
        except OSError:
            pass
    st = os.stat(dst_path)
    return {
        "backup": {
            "name": name,
            "size_bytes": st.st_size,
            "modified_at": int(st.st_mtime),
        },
        "items": _list_backups(),
    }
