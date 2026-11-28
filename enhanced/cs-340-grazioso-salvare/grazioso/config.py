"""Connection settings read from environment variables.

The original CS-340 module hard-coded the database user and password in two
places (the CRUD module and the dashboard notebook). This module replaces
both with environment variables so that no credential is ever written into
source code or committed to Git.

Variables
---------
AAC_MONGO_URI      Full connection string. If set, the variables below are
                   not used.
AAC_DB_USER        Database user (required unless AAC_MONGO_URI is set).
AAC_DB_PASSWORD    Database password (required unless AAC_MONGO_URI is set).
AAC_DB_HOST        Default: localhost
AAC_DB_PORT        Default: 27017
AAC_AUTH_SOURCE    Database that holds the user. Default: admin
AAC_DB_NAME        Default: aac
AAC_COLLECTION     Default: animals

A local ``.env`` file is read if python-dotenv is installed. ``.env`` is listed
in ``.gitignore``; ``.env.example`` shows the format without real values.
"""

from __future__ import annotations

import os
from dataclasses import dataclass, field
from typing import Mapping, Optional
from urllib.parse import quote_plus


class ConfigError(RuntimeError):
    """Raised when required settings are missing or invalid."""


@dataclass(frozen=True)
class Settings:
    uri: str = field(repr=False)  # contains the password, so never printed
    db_name: str = "aac"
    collection_name: str = "animals"
    user: Optional[str] = None
    host: str = "localhost"

    def __repr__(self) -> str:  # explicit, so the URI can never leak
        return (f"Settings(user={self.user!r}, host={self.host!r}, "
                f"db_name={self.db_name!r}, collection_name={self.collection_name!r})")


def _load_dotenv() -> None:
    try:
        from dotenv import load_dotenv
    except ImportError:  # optional dependency
        return
    load_dotenv(override=False)


def load_settings(env: Optional[Mapping[str, str]] = None, prefix: str = "AAC_") -> Settings:
    """Build Settings from ``env`` (defaults to os.environ plus a .env file).

    ``prefix`` lets the admin scripts read a separate set of variables
    (``AAC_ADMIN_``) so the dashboard never needs administrator rights.
    """
    if env is None:
        _load_dotenv()
        env = os.environ

    def get(name: str, default: Optional[str] = None) -> Optional[str]:
        value = env.get(prefix + name, default)
        return value.strip() if isinstance(value, str) else value

    db_name = get("DB_NAME", "aac") or "aac"
    collection = get("COLLECTION", "animals") or "animals"

    uri = get("MONGO_URI")
    if uri:
        return Settings(uri=uri, db_name=db_name, collection_name=collection)

    user = get("DB_USER")
    password = env.get(prefix + "DB_PASSWORD")  # not stripped: spaces may be real
    missing = [n for n, v in (("DB_USER", user), ("DB_PASSWORD", password)) if not v]
    if missing:
        names = ", ".join(prefix + n for n in missing)
        raise ConfigError(
            f"Missing {names}. Set {prefix}MONGO_URI, or set {prefix}DB_USER and "
            f"{prefix}DB_PASSWORD (see .env.example).")

    host = get("DB_HOST", "localhost") or "localhost"
    port_text = get("DB_PORT", "27017") or "27017"
    try:
        port = int(port_text)
    except ValueError:
        raise ConfigError(f"{prefix}DB_PORT must be a number, got {port_text!r}") from None
    if not 0 < port < 65536:
        raise ConfigError(f"{prefix}DB_PORT must be between 1 and 65535, got {port}")
    auth_source = get("AUTH_SOURCE", "admin") or "admin"

    # quote_plus: a password containing @, :, or / would otherwise break the
    # URI (the original used '%s:%s@' string formatting with no escaping).
    uri = (f"mongodb://{quote_plus(user)}:{quote_plus(password)}@{host}:{port}/"
           f"?authSource={quote_plus(auth_source)}")
    return Settings(uri=uri, db_name=db_name, collection_name=collection,
                    user=user, host=host)
