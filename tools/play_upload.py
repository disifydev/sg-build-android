#!/usr/bin/env python3
"""Выкладка AAB Sguardo в трек Google Play (Android Publisher API v3).

Сервисный аккаунт — только из переменной окружения PLAY_SERVICE_ACCOUNT_JSON (секрет GitHub),
ничего секретного не печатает.

  python play_upload.py check                       # только проверка доступа (правка открывается и удаляется)
  python play_upload.py upload app.aab internal [completed|draft] [заметки]
"""
import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

import jwt

PKG = os.environ.get("PLAY_PACKAGE", "ru.sguardo.app")
API = f"https://androidpublisher.googleapis.com/androidpublisher/v3/applications/{PKG}"
UP = f"https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/{PKG}"


def die(msg):
    print(f"::error::{msg}")
    sys.exit(1)


def access_token():
    raw = os.environ.get("PLAY_SERVICE_ACCOUNT_JSON", "").strip() or die("нет PLAY_SERVICE_ACCOUNT_JSON")
    try:
        sa = json.loads(raw)
    except ValueError:
        die("PLAY_SERVICE_ACCOUNT_JSON: не JSON")
    now = int(time.time())
    assertion = jwt.encode({"iss": sa["client_email"], "scope": "https://www.googleapis.com/auth/androidpublisher",
                            "aud": sa["token_uri"], "iat": now, "exp": now + 3500}, sa["private_key"], algorithm="RS256")
    body = urllib.parse.urlencode({"grant_type": "urn:ietf:params:oauth:grant-type:jwt-bearer", "assertion": assertion}).encode()
    try:
        with urllib.request.urlopen(urllib.request.Request(sa["token_uri"], data=body), timeout=60) as r:
            return json.loads(r.read())["access_token"]
    except urllib.error.HTTPError as e:
        die(f"токен Google: HTTP {e.code}")


TOKEN = access_token()


def call(method, url, body=None, ctype="application/json"):
    data = json.dumps(body).encode() if ctype == "application/json" and body is not None else body
    req = urllib.request.Request(url, method=method, data=data,
                                 headers={"Authorization": f"Bearer {TOKEN}", "Content-Type": ctype})
    try:
        with urllib.request.urlopen(req, timeout=600) as r:
            t = r.read()
            return json.loads(t) if t else {}
    except urllib.error.HTTPError as e:
        try:
            msg = json.loads(e.read()).get("error", {}).get("message", "")
        except Exception:
            msg = ""
        short = url.replace(API, "").replace(UP, "").split("?")[0]
        die(f"{method} {short} -> HTTP {e.code} {msg[:600]}")


def main():
    args = sys.argv[1:] or ["check"]
    edit = call("POST", f"{API}/edits", {})["id"]
    try:
        if args[0] == "check":
            tracks = call("GET", f"{API}/edits/{edit}/tracks").get("tracks", [])
            for t in tracks:
                codes = [c for r in t.get("releases", []) for c in r.get("versionCodes", [])]
                stat = ",".join(sorted({r.get("status", "") for r in t.get("releases", [])}))
                print(f"- трек {t['track']}: versionCodes {codes or '-'} {stat}")
            print("доступ к Google Play: OK")
            return
        if args[0] != "upload" or len(args) < 3:
            die("использование: upload <aab> <track> [completed|draft] [заметки]")
        aab, track = args[1], args[2]
        status = args[3] if len(args) > 3 and args[3] else "completed"
        notes = args[4] if len(args) > 4 and args[4] else ""
        with open(aab, "rb") as f:
            b = call("POST", f"{UP}/edits/{edit}/bundles?uploadType=media", f.read(), "application/octet-stream")
        vc = str(b["versionCode"])
        print(f"AAB загружен, versionCode {vc}")
        release = {"name": f"1.0 ({vc})", "versionCodes": [vc], "status": status}
        if notes:
            release["releaseNotes"] = [{"language": "ru-RU", "text": notes[:500]}]
        call("PUT", f"{API}/edits/{edit}/tracks/{track}", {"track": track, "releases": [release]})
        call("POST", f"{API}/edits/{edit}:commit")
        edit = None
        print(f"выпуск {vc} в трек {track} ({status}): OK")
    finally:
        if edit:
            try:
                req = urllib.request.Request(f"{API}/edits/{edit}", method="DELETE",
                                             headers={"Authorization": f"Bearer {TOKEN}"})
                urllib.request.urlopen(req, timeout=60).close()
            except Exception:
                pass


if __name__ == "__main__":
    main()
