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
from typing import Optional

import httpx
from fastapi import Depends, FastAPI, Header, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

DB_PATH = os.environ.get("CAMPORA_DB_PATH", "/srv/campora/api/data/campora.db")
QQ_APP_ID = os.environ.get("CAMPORA_QQ_APP_ID", "1906666851")
SESSION_SECRET = os.environ.get("CAMPORA_SESSION_SECRET", "")
SESSION_TTL_SECONDS = 30 * 24 * 3600
PASSWORD_ITERATIONS = 310_000
UID_ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ"
EMAIL_RE = re.compile(r"^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,63}$")

app = FastAPI(title="Campora API", version="1.1.0")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["https://campora.cn", "https://www.campora.cn"],
    allow_methods=["GET", "POST", "DELETE", "OPTIONS"],
    allow_headers=["Authorization", "Content-Type"],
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


def generate_account_uid(conn: sqlite3.Connection) -> str:
    for _ in range(32):
        part1 = "".join(secrets.choice(UID_ALPHABET) for _ in range(4))
        part2 = "".join(secrets.choice(UID_ALPHABET) for _ in range(4))
        candidate = f"CMP-{part1}-{part2}"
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
        "account_uid": (row.get("account_uid") or "").strip(),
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
        missing_uid_rows = conn.execute(
            "SELECT id FROM users WHERE account_uid IS NULL OR account_uid = ''"
        ).fetchall()
        for row in missing_uid_rows:
            conn.execute(
                "UPDATE users SET account_uid = ? WHERE id = ?",
                (generate_account_uid(conn), row["id"]),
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
        uid = (r_dict.get("account_uid") or "").strip()
        while not uid or uid in used_uids:
            part1 = "".join(secrets.choice(UID_ALPHABET) for _ in range(4))
            part2 = "".join(secrets.choice(UID_ALPHABET) for _ in range(4))
            uid = f"CMP-{part1}-{part2}"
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


@app.get("/v1/app/version")
def app_version():
    return {
        "latestVersionName": "1.3.5",
        "latestVersionCode": 99,
        "minSupportedVersionCode": 80,
        "forceUpdate": False,
        "releaseNotes": "Campora 1.3.5：上线 Campora ID 统一账户体系（邮箱注册/登录、QQ 登录、双向绑定/解绑与首次登录引导），全站顶部/底部渐进模糊 100% 统一，并优化右侧字母索引栏与日常频道长按拖动排序。",
        "downloadUrl": "https://github.com/ChenDNDN/Campora/releases/latest",
    }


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
            row = conn.execute(
                "SELECT * FROM users WHERE UPPER(account_uid) = ?", (ident.upper(),)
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
