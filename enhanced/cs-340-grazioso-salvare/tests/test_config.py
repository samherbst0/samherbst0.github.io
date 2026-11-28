import re

import pytest

from grazioso.config import ConfigError, load_settings


def test_missing_password_is_a_clear_error():
    with pytest.raises(ConfigError, match="AAC_DB_PASSWORD"):
        load_settings({"AAC_DB_USER": "aacdashboard"})


def test_missing_everything_names_both_variables():
    with pytest.raises(ConfigError, match="AAC_DB_USER, AAC_DB_PASSWORD"):
        load_settings({})


def test_uri_escapes_special_characters():
    s = load_settings({"AAC_DB_USER": "aac user", "AAC_DB_PASSWORD": "p@ss:w/rd",
                       "AAC_AUTH_SOURCE": "aac"})
    assert s.uri == "mongodb://aac+user:p%40ss%3Aw%2Frd@localhost:27017/?authSource=aac"


def test_password_never_appears_in_repr():
    s = load_settings({"AAC_DB_USER": "u", "AAC_DB_PASSWORD": "SuperSecret123"})
    assert "SuperSecret123" not in repr(s)
    assert "SuperSecret123" not in str(s)


def test_full_uri_takes_priority():
    s = load_settings({"AAC_MONGO_URI": "mongodb://h:1/", "AAC_DB_USER": "ignored"})
    assert s.uri == "mongodb://h:1/" and s.user is None


def test_defaults_and_overrides():
    s = load_settings({"AAC_DB_USER": "u", "AAC_DB_PASSWORD": "p", "AAC_DB_HOST": "db",
                       "AAC_DB_PORT": "27018", "AAC_DB_NAME": "x", "AAC_COLLECTION": "y"})
    assert "@db:27018/" in s.uri and s.db_name == "x" and s.collection_name == "y"


@pytest.mark.parametrize("port", ["abc", "0", "70000"])
def test_bad_port(port):
    with pytest.raises(ConfigError, match="AAC_DB_PORT"):
        load_settings({"AAC_DB_USER": "u", "AAC_DB_PASSWORD": "p", "AAC_DB_PORT": port})


def test_admin_prefix_is_separate():
    env = {"AAC_DB_USER": "dash", "AAC_DB_PASSWORD": "p"}
    with pytest.raises(ConfigError, match="AAC_ADMIN_DB_USER"):
        load_settings(env, prefix="AAC_ADMIN_")


def test_no_credentials_in_source_code():
    from pathlib import Path
    root = Path(__file__).resolve().parents[1]
    for path in list((root / "grazioso").glob("*.py")) + list((root / "dashboard").glob("*.py")):
        text = path.read_text()
        assert "PASS =" not in text, path
        # A literal user:password@ in a connection string (f-string
        # placeholders such as {quote_plus(user)} are fine).
        assert not re.search(r"mongodb://[^\s'\"{}]+:[^\s'\"{}]+@", text), path
