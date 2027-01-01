# Golden-file quality gates

`tools/check_gates.py` validates generated artifacts against a small JSON baseline. It is suitable for local checks and can be invoked by a future CI job without importing project-specific code.

## Usage

```powershell
python tools/check_gates.py --golden-dir path/to/golden --baseline path/to/baseline.json
python tools/check_gates.py --golden-dir path/to/golden --baseline path/to/baseline.json --warn-only
```

The checker reports every issue with its file and gate type. It returns `0` when all gates pass, `1` for a missing or invalid artifact or a gate violation, and `2` when the baseline or checker inputs are invalid. `--warn-only` keeps the readable warnings and returns `0` for artifact violations. An invalid baseline still returns `2` because the checks cannot be evaluated.

## Baseline format

The baseline must contain a non-empty `files` object. File names are relative to `--golden-dir`.

```json
{
  "files": {
    "artifact.bin": {
      "sha256": "0000000000000000000000000000000000000000000000000000000000000000",
      "size": 1024
    },
    "metrics.json": {
      "size": {"min": 1, "max": 65536},
      "metrics": {
        "metrics.latency_ms": {"max": 50},
        "metrics.score": {"min": 0.95, "max": 1.0}
      }
    }
  }
}
```

`sha256` compares the file's SHA-256 digest. `size` accepts an exact non-negative integer or a `min`/`max` object. `metrics` applies to UTF-8 JSON files and uses dot-separated object paths. Numeric thresholds accept an exact number or a `min`/`max` object. Array indexes can be used as numeric path components.

The parser is also available to other Python checks through `load_baseline(path)`, and `check_gates(golden_dir, baseline)` returns structured findings for callers that need their own report.

## Integration

The repository-wide `tools/check_all.py` and `.github/workflows/ci.yml` are intentionally unchanged by this task. A later integration step can add the following command after its golden artifacts and baseline are available.

```powershell
python tools/check_gates.py --golden-dir path/to/golden --baseline path/to/baseline.json
```
