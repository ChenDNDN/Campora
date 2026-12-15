import hashlib
import hmac
import json
import os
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

app = FastAPI(title="Campora API", version="1.0.0")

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
        yield conn
        conn.commit()
    finally:
        conn.close()


def init_db() -> None:
    os.makedirs(os.path.dirname(DB_PATH), exist_ok=True)
    with get_db() as conn:
        conn.execute("PRAGMA journal_mode=WAL;")
        conn.execute("PRAGMA foreign_keys=ON;")
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS users (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                qq_openid TEXT UNIQUE NOT NULL,
                qq_unionid TEXT NOT NULL DEFAULT '',
                nickname TEXT NOT NULL DEFAULT '',
                avatar_url TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL,
                last_login_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """
        )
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
            SELECT u.id, u.qq_openid, u.qq_unionid, u.nickname, u.avatar_url,
                   u.created_at, u.last_login_at, s.expires_at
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


@app.get("/health")
def health():
    return {"status": "ok", "service": "campora-api", "time": int(time.time())}


@app.get("/v1/app/version")
def app_version():
    return {
        "latestVersionName": "1.3.3",
        "latestVersionCode": 97,
        "minSupportedVersionCode": 80,
        "forceUpdate": False,
        "releaseNotes": "Campora 1.3.3：对接 Campora 云端服务（QQ 账户后台同步与云端注销、关于页检查更新、首页活跃公告），并同步上线 campora.cn 官网与法务页面。",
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


@app.post("/v1/auth/qq")
async def login_with_qq(req: QqLoginRequest):
    async with httpx.AsyncClient(timeout=10.0) as client:
        me_resp = await client.get(
            "https://graph.qq.com/oauth2.0/me",
            params={"access_token": req.access_token, "unionid": "1", "fmt": "json"},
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
                "access_token": req.access_token,
                "oauth_consumer_key": QQ_APP_ID,
                "openid": openid,
            },
        )
        nickname = ""
        avatar_url = ""
        try:
            info_data = info_resp.json()
            if info_data.get("ret") == 0:
                nickname = str(info_data.get("nickname", "")).strip()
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

    now = int(time.time())
    expires_at = now + SESSION_TTL_SECONDS
    raw_token = secrets.token_urlsafe(32)
    token_hash = hash_token(raw_token)

    with get_db() as conn:
        existing = conn.execute(
            "SELECT id, nickname, avatar_url FROM users WHERE qq_openid = ?", (openid,)
        ).fetchone()
        if existing:
            user_id = existing["id"]
            final_nick = nickname or existing["nickname"]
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
            cur = conn.execute(
                """
                INSERT INTO users (qq_openid, qq_unionid, nickname, avatar_url, created_at, last_login_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """,
                (openid, unionid, nickname, avatar_url, now, now, now),
            )
            user_id = cur.lastrowid

        conn.execute("DELETE FROM sessions WHERE expires_at <= ?", (now,))
        conn.execute(
            "INSERT INTO sessions (token_hash, user_id, created_at, expires_at) VALUES (?, ?, ?, ?)",
            (token_hash, user_id, now, expires_at),
        )
        user = dict(
            conn.execute(
                "SELECT id, qq_openid, nickname, avatar_url, created_at, last_login_at FROM users WHERE id = ?",
                (user_id,),
            ).fetchone()
        )

    return {"token": raw_token, "expires_at": expires_at, "user": user}


@app.get("/v1/me")
def get_me(auth=Depends(require_user)):
    user, _ = auth
    user.pop("expires_at", None)
    return {"user": user}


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
