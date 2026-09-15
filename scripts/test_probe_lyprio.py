#!/usr/bin/env python3
"""Minimal checks for the stdlib Lyprio live probe."""
import base64
import json
import ssl
from unittest.mock import patch

import probe_lyprio

KEY = b"01234567890123456789012345678901"
ENCODED_KEY = base64.b64encode(KEY).decode()


def expect_failure(function, stage):
    try:
        function()
    except probe_lyprio.ProbeFailure as error:
        assert error.stage == stage
        assert str(error) == stage
    else:
        raise AssertionError


def check_configuration():
    assert probe_lyprio.load_config(
        {"LYPRIO_BASE_URL": "https://lyrics.example.com", "LYPRIO_HMAC_KEY": ENCODED_KEY}
    ) == ("lyrics.example.com", 443, KEY, "")
    assert probe_lyprio.load_config(
        {"LYPRIO_BASE_URL": "https://lyrics.example.com/lyprio/", "LYPRIO_HMAC_KEY": ENCODED_KEY}
    ) == ("lyrics.example.com", 443, KEY, "/lyprio")
    assert probe_lyprio.load_config(
        {"LYPRIO_BASE_URL": "https://lyrics.example.com", "LYPRIO_HMAC_KEY": ENCODED_KEY.rstrip("=")}
    ) == ("lyrics.example.com", 443, KEY, "")
    expect_failure(
        lambda: probe_lyprio.load_config(
            {"LYPRIO_BASE_URL": "https://lyrics.example.com", "LYPRIO_HMAC_KEY": ENCODED_KEY + "="}
        ),
        "configuration",
    )
    for origin in (
        "http://lyrics.example.com",
        "https://lyrics.example.com:444",
        "https://lyrics.example.com:0",
        "https://user@lyrics.example.com",
        "https://lyrics.example.com?query",
        "https://lyrics.example.com#fragment",
        "https://lyrics.example.com:",
        "https://lyrics.example.com\\invalid",
    ):
        expect_failure(
            lambda origin=origin: probe_lyprio.load_config(
                {"LYPRIO_BASE_URL": origin, "LYPRIO_HMAC_KEY": ENCODED_KEY}
            ),
            "configuration",
        )
    expect_failure(lambda: probe_lyprio.load_config({}), "configuration")


def check_probe_sequence(base_path):
    responses = [
        (200, b'{"providers":[]}'),
        (204, b""),
        (200, b'{"providers":[{"provider":"LRCLIB","hasLyrics":false}]}'),
        (401, b"rejected"),
        (401, b"rejected"),
    ]
    calls = []
    probe_video_id = None

    def transport(host, port, path, body, timestamp, request_signature):
        nonlocal probe_video_id
        index = len(calls)
        parsed = json.loads(body)
        assert host == "lyrics.example.com"
        assert port == 443
        if index == 1:
            assert path == base_path + probe_lyprio.REPORT_PATH
            assert parsed["videoId"] == probe_video_id
            assert parsed["results"] == [{"provider": "LRCLIB", "hasLyrics": False}]
        else:
            assert path == base_path + probe_lyprio.QUERY_PATH
            if probe_video_id is None:
                probe_video_id = parsed["videoId"]
                assert probe_video_id.startswith("metrolist_lyprio_probe_")
            else:
                assert parsed["videoId"] == probe_video_id
        signed_body = body[:-1] if index == 4 else body
        assert request_signature == probe_lyprio.signature(KEY, timestamp, signed_body)
        if index == 3:
            assert timestamp == 1_799_999_400
        calls.append(None)
        return responses[index]

    with patch.object(probe_lyprio.time, "time", return_value=1_800_000_000), patch.object(
        probe_lyprio.secrets, "token_hex", return_value="0123456789abcdef0123456789abcdef"
    ):
        probe_lyprio.run_probe(("lyrics.example.com", 443, KEY, base_path), transport=transport)
    assert len(calls) == 5


def check_transport_boundaries():
    class Response:
        status = 302

        def __init__(self, body=b""):
            self.body = body
            self.read_limit = None

        def read(self, limit):
            self.read_limit = limit
            return self.body[:limit]

    class Connection:
        instances = []
        response = Response()

        def __init__(self, host, port, timeout, context):
            self.host = host
            self.port = port
            self.timeout = timeout
            self.context = context
            self.requests = []
            self.closed = False
            self.__class__.instances.append(self)

        def request(self, method, path, body, headers):
            self.requests.append((method, path, body, headers))

        def getresponse(self):
            return self.response

        def close(self):
            self.closed = True

    with patch.object(probe_lyprio.http.client, "HTTPSConnection", Connection):
        status, body = probe_lyprio.post("lyrics.example.com", 443, "/probe", b"{}", 1, "signature")
    connection = Connection.instances[0]
    assert status == 302 and body == b""
    assert len(Connection.instances) == 1 and len(connection.requests) == 1
    method, path, request_body, headers = connection.requests[0]
    assert (method, path, request_body) == ("POST", "/probe", b"{}")
    assert headers == {
        "Content-Type": "application/json",
        "X-Lyprio-Timestamp": "1",
        "X-Lyprio-Signature": "signature",
    }
    assert connection.timeout == probe_lyprio.REQUEST_TIMEOUT_SECONDS
    assert connection.context.verify_mode == ssl.CERT_REQUIRED
    assert connection.response.read_limit == probe_lyprio.MAX_RESPONSE_BYTES + 1
    assert connection.closed

    Connection.instances.clear()
    Connection.response = Response(b"x" * (probe_lyprio.MAX_RESPONSE_BYTES + 1))
    with patch.object(probe_lyprio.http.client, "HTTPSConnection", Connection):
        expect_failure(
            lambda: probe_lyprio.post("lyrics.example.com", 443, "/probe", b"{}", 1, "signature"),
            "transport",
        )
    assert Connection.instances[0].closed


def main():
    check_configuration()
    check_probe_sequence("")
    check_probe_sequence("/lyprio")
    check_transport_boundaries()
    print("lyprio-probe-checks: ok")


if __name__ == "__main__":
    main()
