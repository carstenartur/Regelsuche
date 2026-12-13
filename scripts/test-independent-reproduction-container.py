#!/usr/bin/env python3
"""Exercise the production container verifier with real frozen definitions."""

from pathlib import Path
import runpy
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]
VERIFY = runpy.run_path(str(ROOT / "scripts/verify-independent-reproduction.py"))
SCHEMA = VERIFY["ARTIFACT_V5"]
CONTRACT = VERIFY["environment_contract"](SCHEMA)
DESCRIPTOR_BYTES = (ROOT / CONTRACT["descriptorSource"]).read_bytes()
DESCRIPTOR = VERIFY["checked_descriptor"](DESCRIPTOR_BYTES, SCHEMA)
V5_BYTES = (ROOT / CONTRACT["dockerfile"]).read_bytes()
V5 = V5_BYTES.decode("utf-8")


class ContainerDefinitionTest(unittest.TestCase):
    def check_definition(self, version, text):
        base = DESCRIPTOR["javaImage"] if version == "v5" else VERIFY["BASE_IMAGE"]
        manifest = {"schema": f"regelsuche.independent-reproduction-artifact/{version}",
                    "declaredEnvironment": {"containerDefinitionPath": "environment/Dockerfile.reproduction",
                                            "javaImage": base, "javaImageIndexDigest": base.split("@", 1)[1]}}
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            (root / "environment").mkdir()
            (root / "environment/Dockerfile.reproduction").write_text(text, encoding="utf-8")
            (root / VERIFY["DESCRIPTOR_BUNDLE"]).write_bytes(DESCRIPTOR_BYTES)
            return VERIFY["container_definition_failures"](root, manifest)

    def test_actual_v5_definition_passes_the_production_verifier(self):
        self.assertEqual([], self.check_definition("v5", V5))
        self.assertEqual(DESCRIPTOR["containerDefinitionSha256"],
                         VERIFY["sha256_bytes"](V5_BYTES))

    def test_v5_rejects_external_wrong_forward_unknown_and_shadowed_stages(self):
        base = DESCRIPTOR["javaImage"]
        changed = [
            V5 + "\nFROM ubuntu:latest AS extra\n",
            V5 + "\nfrom ubuntu:latest AS extra\n",
            V5 + "\nFROM\tubuntu:latest AS extra\n",
            V5.replace(base, base.split("@", 1)[0] + "@sha256:" + "0" * 64, 1),
            V5.replace("FROM maven-bootstrap AS build", "FROM missing AS build", 1),
            V5.replace("FROM maven-bootstrap AS build", "FROM independent-reproduction AS build", 1),
            V5.replace("FROM maven-bootstrap AS build", "FROM build AS build", 1),
            V5 + "\nFROM build AS build\n",
            V5 + "\nFROM build AS maven-bootstrap\n",
            V5 + "\nFROM build AS independent-reproduction\n",
        ]
        for index, text in enumerate(changed):
            with self.subTest(case=index):
                self.assertNotEqual(V5, text)
                self.assertTrue(self.check_definition("v5", text))

    def test_historical_definitions_and_external_base_guards_are_preserved(self):
        for version in ("v1", "v2", "v3", "v4"):
            path = "reproduction/Dockerfile.reproduction" if version == "v1" else (
                f"reproduction/environments/{version}/Dockerfile.reproduction")
            text = (ROOT / path).read_text(encoding="utf-8")
            with self.subTest(version=version):
                self.assertEqual([], self.check_definition(version, text))
                self.assertTrue(self.check_definition(version, text + "\nFROM ubuntu:latest AS extra\n"))
                self.assertTrue(self.check_definition(version, text.replace(
                    VERIFY["BASE_IMAGE"], "example/incorrect:latest", 1)))

    def test_rehashing_the_manifest_cannot_replace_the_frozen_definition(self):
        environment = dict(DESCRIPTOR, architecture="linux/amd64",
                           environmentDescriptorSha256=CONTRACT["descriptorSha256"])
        manifest = {"schema": SCHEMA, "declaredEnvironment": environment}
        refs = {VERIFY["ENVIRONMENT_MODULE"]: {}, VERIFY["MAVEN_SOURCE_MODULE"]: {}}
        for path, digest in (
                (VERIFY["DESCRIPTOR_BUNDLE"], CONTRACT["descriptorSha256"]),
                ("environment/Dockerfile.reproduction", DESCRIPTOR["containerDefinitionSha256"]),
                ("schemas/artifact-manifest.schema.json", DESCRIPTOR["artifactSchemaSha256"]),
                ("schemas/reproduction-receipt.schema.json", DESCRIPTOR["receiptSchemaSha256"])):
            refs[path] = {"sha256": digest}
        self.assertEqual([], VERIFY["versioned_environment_failures"](manifest, refs, DESCRIPTOR))
        changed_hash = VERIFY["sha256_bytes"]((V5 + "\nRUN true\n").encode("utf-8"))
        environment["containerDefinitionSha256"] = changed_hash
        refs["environment/Dockerfile.reproduction"]["sha256"] = changed_hash
        failures = VERIFY["versioned_environment_failures"](manifest, refs, DESCRIPTOR)
        self.assertIn("manifest v5 environment differs: containerDefinitionSha256", failures)
        self.assertIn("manifest v5 environment file differs: environment/Dockerfile.reproduction", failures)
        with self.assertRaisesRegex(ValueError, "descriptor bytes differ"):
            VERIFY["checked_descriptor"](DESCRIPTOR_BYTES.replace(
                DESCRIPTOR["containerDefinitionSha256"].encode(), changed_hash.encode()), SCHEMA)


if __name__ == "__main__":
    unittest.main()
