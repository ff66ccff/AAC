#!/usr/bin/env python3
"""Launch Minecraft 1.8.9 with FMLTweaker or add --optifine for OptiFineTweaker.

Usage:
  python tools/run_forge_1889.py --cp cp.txt --assets <assets dir> --game-dir <dir> --natives <dir> [--offline]
"""

if __package__:
    from .mc_launch_1889 import launch
else:
    from mc_launch_1889 import launch


def main():
    return launch(forge=True)


if __name__ == "__main__":
    raise SystemExit(main())
