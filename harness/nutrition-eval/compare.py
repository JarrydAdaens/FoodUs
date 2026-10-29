"""Nutrition comparison entry point: Python 3.10+, standard library only."""
import sys
if sys.version_info < (3, 10):
    print('FAIL nutrition-compare code=3 reason=PYTHON_3_10_REQUIRED')
    print('{"pass":false,"code":3,"reason":"PYTHON_3_10_REQUIRED"}')
    raise SystemExit(3)
sys.dont_write_bytecode = True
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parent / "offline"))
from cli import main
if __name__ == "__main__":
    raise SystemExit(main("compare"))
