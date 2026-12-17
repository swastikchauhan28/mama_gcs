#!/usr/bin/env python3
"""Print bounded, path-free local inputs for a future compile-only ESP32 build.

This reads package manifests and named headers. It never invokes PlatformIO,
opens a serial port, installs a package, writes a file or uploads firmware.
Review the output before sharing because hashes can identify a private build.
"""

from __future__ import annotations

import argparse
import configparser
import hashlib
import importlib.metadata
import json
import os
from pathlib import Path
import re
import shlex
import shutil
from typing import Dict, List, Optional, Tuple


MAX_MANIFEST_BYTES = 64 * 1024
MAX_HEADER_BYTES = 2 * 1024 * 1024
VERSION_PATTERN = r"[0-9]{1,8}(?:\.[0-9]{1,8}){1,5}"
SAFE_VERSION = re.compile(VERSION_PATTERN + r"\Z")
SAFE_PLATFORM_PIN = re.compile(r"espressif32@" + VERSION_PATTERN + r"\Z")


def safe_version(value: object) -> str:
    return value if isinstance(value, str) and SAFE_VERSION.fullmatch(value) else "UNAVAILABLE"


def manifest_version(path: Path) -> str:
    try:
        if path.stat().st_size > MAX_MANIFEST_BYTES:
            return "UNAVAILABLE"
        data = json.loads(path.read_text(encoding="utf-8"))
        return safe_version(data.get("version")) if isinstance(data, dict) else "UNAVAILABLE"
    except (OSError, UnicodeError, ValueError):
        return "UNAVAILABLE"


def file_sha256(path: Path) -> str:
    try:
        if path.stat().st_size > MAX_HEADER_BYTES:
            return "UNAVAILABLE"
        digest = hashlib.sha256()
        total = 0
        with path.open("rb") as stream:
            for block in iter(lambda: stream.read(65536), b""):
                total += len(block)
                if total > MAX_HEADER_BYTES:
                    return "UNAVAILABLE"
                digest.update(block)
        return digest.hexdigest()
    except OSError:
        return "UNAVAILABLE"


def flag_tokens(flags: str) -> List[str]:
    # Parse flags as data; never execute them or print their path values.
    try:
        return shlex.split(flags, posix=os.name != "nt")
    except ValueError:
        return []


def mavlink_include_root(flags: str) -> Optional[Path]:
    tokens = flag_tokens(flags)
    for index, flag_part in enumerate(tokens):
        candidate = (
            tokens[index + 1] if flag_part == "-I" and index + 1 < len(tokens)
            else flag_part[2:] if flag_part.startswith("-I") else ""
        )
        candidate = candidate.strip("\"'")
        if candidate and Path(candidate).parts[-2:] == ("mavlink", "v2.0"):
            return Path(candidate)
    return None


def motor_build_flag(flags: str) -> str:
    assignments = []
    tokens = flag_tokens(flags)
    for index, flag_part in enumerate(tokens):
        assignment = (
            tokens[index + 1] if flag_part == "-D" and index + 1 < len(tokens)
            else flag_part[2:] if flag_part.startswith("-D") else ""
        )
        assignment = assignment.strip("\"'")
        if assignment == "ENABLE_PHYSICAL_MOTORS" or assignment.startswith("ENABLE_PHYSICAL_MOTORS="):
            assignments.append(assignment)
    if not assignments:
        return "NOT_SET"
    enabled = ("ENABLE_PHYSICAL_MOTORS", "ENABLE_PHYSICAL_MOTORS=1", "ENABLE_PHYSICAL_MOTORS=true")
    disabled = ("ENABLE_PHYSICAL_MOTORS=0", "ENABLE_PHYSICAL_MOTORS=false")
    if any(value in enabled for value in assignments):
        return "ENABLED_OR_CONFLICTING"
    if all(value in disabled for value in assignments):
        return "DISABLED"
    return "CUSTOM_OR_UNKNOWN"


def project_spec(project: Path) -> Tuple[str, str, str, Optional[Path], str]:
    parser = configparser.ConfigParser(interpolation=None)
    try:
        config = project / "platformio.ini"
        if config.stat().st_size > MAX_MANIFEST_BYTES:
            return "UNAVAILABLE", "UNAVAILABLE", "UNAVAILABLE", None, "UNKNOWN"
        with config.open(encoding="utf-8") as stream:
            parser.read_file(stream)
    except (OSError, UnicodeError, configparser.Error):
        return "UNAVAILABLE", "UNAVAILABLE", "UNAVAILABLE", None, "UNKNOWN"
    section = "env:esp32dev"
    if not parser.has_section(section):
        return "UNAVAILABLE", "UNAVAILABLE", "UNAVAILABLE", None, "UNKNOWN"
    platform = parser.get(section, "platform", fallback="").strip()
    platform_spec = (
        "UNPINNED" if platform == "espressif32"
        else platform if SAFE_PLATFORM_PIN.fullmatch(platform) else "CUSTOM_REDACTED"
    )
    board = "esp32dev" if parser.get(section, "board", fallback="").strip() == "esp32dev" else "CUSTOM_OR_UNAVAILABLE"
    framework = "arduino" if parser.get(section, "framework", fallback="").strip() == "arduino" else "CUSTOM_OR_UNAVAILABLE"
    flags = parser.get(section, "build_flags", fallback="")
    flag_state = motor_build_flag(flags)
    if (parser.has_option("platformio", "extra_configs") or parser.has_option(section, "extends")
            or parser.has_option(section, "extra_scripts") or parser.has_option("env", "build_flags")
            or os.environ.get("PLATFORMIO_BUILD_FLAGS")):
        flag_state = "CUSTOM_OR_UNKNOWN"
    return platform_spec, board, framework, mavlink_include_root(flags), flag_state


def physical_output_default_off(source: Path) -> str:
    try:
        if source.stat().st_size > MAX_MANIFEST_BYTES:
            return "UNKNOWN"
        body = source.read_text(encoding="utf-8")
    except (OSError, UnicodeError):
        return "UNKNOWN"
    return "YES" if re.search(r"(?m)^\s*#define\s+ENABLE_PHYSICAL_MOTORS\s+false\s*$", body) else "NO_OR_UNKNOWN"


def collect(project: Path, pio_home: Path, core_version: str) -> Dict[str, str]:
    platform_spec, board, framework, mavlink_root, motor_flag = project_spec(project)
    header = mavlink_root / "common" / "mavlink.h" if mavlink_root else None
    protocol = mavlink_root / "protocol.h" if mavlink_root else None
    source_default_off = physical_output_default_off(project / "src" / "main.cpp")
    visible_off = source_default_off == "YES" and motor_flag in ("NOT_SET", "DISABLED")
    return {
        "project_profile": "esp32dev" if board == "esp32dev" else "CUSTOM_OR_UNAVAILABLE",
        "platform_requirement": platform_spec,
        "board": board,
        "framework": framework,
        "physical_outputs_default_off": source_default_off,
        "physical_output_build_flag": motor_flag,
        "physical_outputs_off_under_visible_config": "YES" if visible_off else "NO_OR_UNKNOWN",
        "source_sha256": file_sha256(project / "src" / "main.cpp"),
        "platformio_cli_present": "YES" if shutil.which("pio") or shutil.which("platformio") else "NO",
        "platformio_core_version_in_this_python": safe_version(core_version),
        "installed_espressif32_platform_version": manifest_version(pio_home / "platforms" / "espressif32" / "platform.json"),
        "installed_arduino_framework_version": manifest_version(pio_home / "packages" / "framework-arduinoespressif32" / "package.json"),
        "installed_xtensa_toolchain_version": manifest_version(pio_home / "packages" / "toolchain-xtensa-esp32" / "package.json"),
        "mavlink_common_header_sha256": file_sha256(header) if header else "UNAVAILABLE",
        "mavlink_protocol_header_sha256": file_sha256(protocol) if protocol else "UNAVAILABLE",
    }


def main() -> None:
    parser = argparse.ArgumentParser(description="Read-only, path-free ESP32 build input inventory")
    parser.add_argument("--project", type=Path, default=Path(__file__).parent / "platformio")
    parser.add_argument("--pio-home", type=Path, default=Path(os.environ.get("PLATFORMIO_CORE_DIR", Path.home() / ".platformio")))
    args = parser.parse_args()
    try:
        core_version = importlib.metadata.version("platformio")
    except importlib.metadata.PackageNotFoundError:
        core_version = "UNAVAILABLE"
    print(json.dumps(collect(args.project, args.pio_home, core_version), indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
