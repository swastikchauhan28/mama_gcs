"""Synthetic privacy and availability checks for the read-only build inventory."""

import hashlib
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest


SCRIPT = Path(__file__).parents[1] / "phase302_build_inventory.py"
SPEC = importlib.util.spec_from_file_location("phase302_build_inventory", SCRIPT)
assert SPEC and SPEC.loader
inventory = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(inventory)


class BuildInventoryTest(unittest.TestCase):
    def test_allowlisted_versions_and_header_hashes_without_paths(self):
        with tempfile.TemporaryDirectory(prefix="phase302_private_site_") as root_name:
            root = Path(root_name)
            project = root / "project"
            pio_home = root / "pio-home"
            header_root = root / "private-customer" / "mavlink" / "v2.0"
            (project / "src").mkdir(parents=True)
            (header_root / "common").mkdir(parents=True)
            (pio_home / "platforms" / "espressif32").mkdir(parents=True)
            (pio_home / "packages" / "framework-arduinoespressif32").mkdir(parents=True)
            (pio_home / "packages" / "toolchain-xtensa-esp32").mkdir(parents=True)
            (project / "platformio.ini").write_text(
                "[env:esp32dev]\nplatform = espressif32@6.5.0\nboard = esp32dev\n"
                f"framework = arduino\nbuild_flags = -I {header_root}\n"
                "upload_port = PRIVATE_SERIAL_PORT\n",
                encoding="utf-8",
            )
            source = b"#ifndef ENABLE_PHYSICAL_MOTORS\n#define ENABLE_PHYSICAL_MOTORS false\n#endif\n"
            (project / "src" / "main.cpp").write_bytes(source)
            (header_root / "common" / "mavlink.h").write_bytes(b"synthetic header")
            (header_root / "protocol.h").write_bytes(b"synthetic protocol")
            (pio_home / "platforms" / "espressif32" / "platform.json").write_text(
                '{"version":"6.5.0","url":"PRIVATE_URL"}', encoding="utf-8"
            )
            (pio_home / "packages" / "framework-arduinoespressif32" / "package.json").write_text(
                '{"version":"3.20017.0"}', encoding="utf-8"
            )
            (pio_home / "packages" / "toolchain-xtensa-esp32" / "package.json").write_text(
                '{"version":"8.4.0"}', encoding="utf-8"
            )

            result = inventory.collect(project, pio_home, "6.1.1")
            self.assertEqual(result["platform_requirement"], "espressif32@6.5.0")
            self.assertEqual(result["installed_espressif32_platform_version"], "6.5.0")
            self.assertEqual(result["installed_arduino_framework_version"], "3.20017.0")
            self.assertEqual(result["installed_xtensa_toolchain_version"], "8.4.0")
            self.assertEqual(result["physical_outputs_default_off"], "YES")
            self.assertEqual(result["physical_outputs_off_under_visible_config"], "YES")
            self.assertEqual(result["source_sha256"], hashlib.sha256(source).hexdigest())
            self.assertEqual(result["mavlink_common_header_sha256"], hashlib.sha256(b"synthetic header").hexdigest())
            output = json.dumps(result)
            for private in (root_name, "private-customer", "PRIVATE_SERIAL_PORT", "PRIVATE_URL"):
                self.assertNotIn(private, output)

    def test_custom_platform_and_manifest_version_are_redacted(self):
        with tempfile.TemporaryDirectory(prefix="phase302_private_site_") as root_name:
            root = Path(root_name)
            project = root / "project"
            pio_home = root / "pio-home"
            project.mkdir()
            package = pio_home / "platforms" / "espressif32"
            package.mkdir(parents=True)
            (project / "platformio.ini").write_text(
                "[env:esp32dev]\nplatform = espressif32@https://user:secret@example.test\n"
                "board = esp32dev\nframework = arduino\n",
                encoding="utf-8",
            )
            (package / "platform.json").write_text(
                '{"version":"7.0.0secret"}', encoding="utf-8"
            )
            result = inventory.collect(project, pio_home, "not-a-version /private/secret")
            self.assertEqual(result["platform_requirement"], "CUSTOM_REDACTED")
            self.assertEqual(result["installed_espressif32_platform_version"], "UNAVAILABLE")
            self.assertEqual(result["platformio_core_version_in_this_python"], "UNAVAILABLE")
            self.assertNotIn("secret", json.dumps(result))

    def test_missing_inputs_remain_explicit(self):
        with tempfile.TemporaryDirectory() as root_name:
            root = Path(root_name)
            result = inventory.collect(root / "missing", root / "no-pio", "UNAVAILABLE")
            self.assertEqual(result["platform_requirement"], "UNAVAILABLE")
            self.assertEqual(result["mavlink_protocol_header_sha256"], "UNAVAILABLE")
            self.assertEqual(result["physical_outputs_default_off"], "UNKNOWN")

    def test_large_inputs_are_not_parsed_or_hashed(self):
        with tempfile.TemporaryDirectory() as root_name:
            root = Path(root_name)
            project = root / "project"
            project.mkdir()
            (project / "platformio.ini").write_bytes(b"x" * (inventory.MAX_MANIFEST_BYTES + 1))
            self.assertEqual(inventory.project_spec(project)[0], "UNAVAILABLE")
            header = root / "mavlink.h"
            header.write_bytes(b"x" * (inventory.MAX_HEADER_BYTES + 1))
            self.assertEqual(inventory.file_sha256(header), "UNAVAILABLE")

    def test_build_flag_override_blocks_off_claim(self):
        with tempfile.TemporaryDirectory() as root_name:
            project = Path(root_name) / "project"
            (project / "src").mkdir(parents=True)
            (project / "src" / "main.cpp").write_text(
                "#define ENABLE_PHYSICAL_MOTORS false\n", encoding="utf-8"
            )
            (project / "platformio.ini").write_text(
                "[env:esp32dev]\nplatform = espressif32\nboard = esp32dev\n"
                "framework = arduino\nbuild_flags = -DENABLE_PHYSICAL_MOTORS=true\n",
                encoding="utf-8",
            )
            result = inventory.collect(project, Path(root_name) / "no-pio", "UNAVAILABLE")
            self.assertEqual(result["physical_outputs_default_off"], "YES")
            self.assertEqual(result["physical_output_build_flag"], "ENABLED_OR_CONFLICTING")
            self.assertEqual(result["physical_outputs_off_under_visible_config"], "NO_OR_UNKNOWN")


if __name__ == "__main__":
    unittest.main()
