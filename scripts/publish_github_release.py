#!/usr/bin/env python3
"""Creates/updates a GitHub Release and uploads (replacing same-named) release assets.

Usage: GITHUB_TOKEN=... publish_github_release.py <owner/repo> <tag> <title> <body-file> <asset> [asset...]
"""
import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

API = "https://api.github.com"
UPLOADS = "https://uploads.github.com"


def req(method, url, token, data=None, headers=None, timeout=120):
    h = {
        "Authorization": "token " + token,
        "User-Agent": "inkrealm-publish",
        "Accept": "application/vnd.github+json",
    }
    if headers:
        h.update(headers)
    r = urllib.request.Request(url, data=data, headers=h, method=method)
    try:
        with urllib.request.urlopen(r, timeout=timeout) as resp:
            raw = resp.read()
            return resp.status, (json.loads(raw.decode("utf-8")) if raw else None)
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        if e.code == 404:
            return 404, {"error": raw}
        raise RuntimeError("HTTP %s %s %s: %s" % (e.code, method, url, raw[:600]))


def main():
    if len(sys.argv) < 6:
        raise SystemExit(__doc__)
    token = os.environ.get("GITHUB_TOKEN") or os.environ.get("GH_TOKEN")
    if not token:
        raise SystemExit("GITHUB_TOKEN 环境变量未设置")
    repo, tag, title, body_file = sys.argv[1:5]
    assets = sys.argv[5:]
    body = open(body_file, encoding="utf-8").read() if os.path.isfile(body_file) else body_file

    code, rel = req("GET", "%s/repos/%s/releases/tags/%s" % (API, repo, tag), token)
    if code == 404:
        payload = json.dumps({"tag_name": tag, "name": title, "body": body, "draft": False, "prerelease": False}).encode("utf-8")
        _, rel = req("POST", "%s/repos/%s/releases" % (API, repo), token, data=payload,
                     headers={"Content-Type": "application/json"}, timeout=180)
        print("created release", tag, rel.get("html_url"))
    else:
        payload = json.dumps({"name": title, "body": body}).encode("utf-8")
        _, rel = req("PATCH", "%s/repos/%s/releases/%s" % (API, repo, rel["id"]), token, data=payload,
                     headers={"Content-Type": "application/json"})
        print("updated release", tag, rel.get("html_url"))
    rid = rel["id"]

    existing = {a["name"]: a["id"] for a in (rel.get("assets") or [])}
    for path in assets:
        name = os.path.basename(path)
        size = os.path.getsize(path)
        if name in existing:
            req("DELETE", "%s/repos/%s/releases/assets/%s" % (API, repo, existing[name]), token)
            print("removed old asset", name)
        url = "%s/repos/%s/releases/%s/assets?name=%s" % (UPLOADS, repo, rid, urllib.parse.quote(name))
        h = {
            "Authorization": "token " + token,
            "User-Agent": "inkrealm-publish",
            "Content-Type": "application/octet-stream",
            "Content-Length": str(size),
            "Accept": "application/vnd.github+json",
        }
        t0 = time.time()
        with open(path, "rb") as fh:
            r = urllib.request.Request(url, data=fh, headers=h, method="POST")
            with urllib.request.urlopen(r, timeout=1800) as resp:
                data = json.loads(resp.read().decode("utf-8"))
        print("uploaded %s (%d bytes) -> %s in %.1fs" % (name, size, data.get("browser_download_url"), time.time() - t0))


if __name__ == "__main__":
    main()