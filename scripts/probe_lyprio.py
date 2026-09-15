#!/usr/bin/env python3
"""Exercise Lyprio's signed availability protocol without logging request data."""
import base64
import binascii
import hashlib
import hmac
import http.client
import json
import os
import secrets
import ssl
import sys
import time
from urllib.parse import urlsplit

MAX_RESPONSE_BYTES = 16 * 1024
REQUEST_TIMEOUT_SECONDS = 3
QUERY_PATH = "/v1/availability/query"
REPORT_PATH = "/v1/availability/report"
PROVIDER = "LRCLIB"


class ProbeFailure(Exception):
    def __init__(self, stage):
        super().__init__(stage)
        self.stage = stage


def load_config(environment=os.environ):
    try:
        origin = environment["LYPRIO_BASE_URL"]
        encoded_key = environment["LYPRIO_HMAC_KEY"]
        parsed = urlsplit(origin)
        port = 443 if parsed.port is None else parsed.port
        key = base64.b64decode(encoded_key + "=" * (-len(encoded_key) % 4), validate=True)
    except (KeyError, TypeError, ValueError, binascii.Error):
        raise ProbeFailure("configuration") from None

    if (
        parsed.scheme != "https"
        or not parsed.hostname
        or port != 443
        or parsed.username is not None
        or parsed.password is not None
        or parsed.query
        or parsed.fragment
        or "?" in origin
        or "#" in origin
        or "\\" in origin
        or parsed.netloc.endswith(":")
        or any(character.isspace() for character in origin)
        or len(key) != 32
    ):
        raise ProbeFailure("configuration")
    return parsed.hostname, port, key, parsed.path.rstrip("/")


def signature(key, timestamp, body):
    return hmac.new(key, f"{timestamp}\n".encode() + body, hashlib.sha256).hexdigest()


def post(host, port, path, body, timestamp, request_signature):
    connection = None
    try:
        connection = http.client.HTTPSConnection(
            host,
            port,
            timeout=REQUEST_TIMEOUT_SECONDS,
            context=ssl.create_default_context(),
        )
        connection.request(
            "POST",
            path,
            body=body,
            headers={
                "Content-Type": "application/json",
                "X-Lyprio-Timestamp": str(timestamp),
                "X-Lyprio-Signature": request_signature,
            },
        )
        response = connection.getresponse()
        response_body = response.read(MAX_RESPONSE_BYTES + 1)
        if len(response_body) > MAX_RESPONSE_BYTES:
            raise ProbeFailure("transport")
        return response.status, response_body
    except ProbeFailure:
        raise
    except Exception:
        raise ProbeFailure("transport") from None
    finally:
        if connection is not None:
            try:
                connection.close()
            except Exception:
                pass


def check(stage, path, payload, timestamp, expected_status, expected_response, tamper, config, transport):
    body = json.dumps(payload, separators=(",", ":")).encode()
    try:
        status, response = transport(
            *config[:2],
            config[3] + path,
            body + (b" " if tamper else b""),
            timestamp,
            signature(config[2], timestamp, body),
        )
        if status != expected_status:
            raise ProbeFailure(stage)
        if isinstance(expected_response, bytes):
            valid_response = response == expected_response
        elif expected_response is not None:
            valid_response = json.loads(response) == expected_response
        else:
            valid_response = True
        if not valid_response:
            raise ProbeFailure(stage)
    except Exception:
        raise ProbeFailure(stage) from None


def run_probe(config, transport=post, mark=lambda _stage: None):
    video_id = f"metrolist_lyprio_probe_{secrets.token_hex(16)}"
    timestamp = int(time.time())
    query = {"videoId": video_id, "providers": [PROVIDER]}
    report = {"videoId": video_id, "results": [{"provider": PROVIDER, "hasLyrics": False}]}
    checks = (
        ("unknown-query", QUERY_PATH, query, timestamp, 200, {"providers": []}, False),
        ("negative-report", REPORT_PATH, report, timestamp, 204, b"", False),
        (
            "readback",
            QUERY_PATH,
            query,
            timestamp,
            200,
            {"providers": [{"provider": PROVIDER, "hasLyrics": False}]},
            False,
        ),
        ("expired-signature", QUERY_PATH, query, timestamp - 600, 401, None, False),
        ("tampered-signature", QUERY_PATH, query, timestamp, 401, None, True),
    )
    for check_args in checks:
        check(*check_args, config=config, transport=transport)
        mark(check_args[0])


def print_status(stage, status, stream=sys.stdout):
    print(f"{stage}: {status}", file=stream)


def main():
    try:
        config = load_config()
    except Exception:
        print_status("configuration", "failed", sys.stderr)
        return 1
    print_status("configuration", "ok")

    try:
        run_probe(config, mark=lambda stage: print_status(stage, "ok"))
    except ProbeFailure as error:
        print_status(error.stage, "failed", sys.stderr)
        return 1
    except Exception:
        print_status("probe", "failed", sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
