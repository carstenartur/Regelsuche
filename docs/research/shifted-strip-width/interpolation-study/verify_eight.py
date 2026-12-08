"""Compatibility entry point for the original eight-row count check."""
from pathlib import Path
import runpy


if __name__ == "__main__":
    runpy.run_path(str(Path(__file__).with_name("verify_counts.py")), run_name="__main__")
