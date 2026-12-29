# SPDX-License-Identifier: MIT
"""Compile the optional Android JNI library. Requires a local, pinned TinyASR checkout."""
import argparse
import os
from pathlib import Path
import subprocess

PIN = "ded454fb883c967cbb970a866170ada4b7f85fc9"
TARGETS = {"arm64-v8a": "aarch64-linux-android", "x86_64": "x86_64-linux-android"}


def build(source, ndk, output, abis):
    git = ["git", "-C", source]
    if subprocess.check_output([*git, "rev-parse", "HEAD"], text=True).strip() != PIN:
        raise SystemExit(f"Use TinyASR at {PIN}")
    subprocess.run([*git, "diff", "--quiet", "HEAD", "--", "src", "include", "Cargo.toml"], check=True)
    if (source / "build.rs").exists():
        raise SystemExit("Unexpected TinyASR build script")
    name = "clang.exe" if os.name == "nt" else "clang"
    clang, = (ndk / "toolchains/llvm/prebuilt").glob("*/bin/" + name)
    bridge = Path(__file__).parent / "src/main/c/creator_speech.c"
    target = output / "target"
    env = dict(os.environ, CARGO_TARGET_DIR=str(target), CARGO_PROFILE_RELEASE_LTO="false",
               CARGO_PROFILE_RELEASE_CODEGEN_UNITS="1", CARGO_PROFILE_RELEASE_OPT_LEVEL="2")
    for abi in abis:
        triple = TARGETS[abi]
        subprocess.run(["cargo", "build", "--offline", "--manifest-path", source / "Cargo.toml",
                        "--release", "--lib", "-j", "1", "--features", "c-api", "--target", triple],
                       check=True, env=env)
        artifact = output / "jniLibs" / abi / "libcreator_speech.so"
        artifact.parent.mkdir(parents=True, exist_ok=True)
        subprocess.run([clang, f"--target={triple}28", "-std=c11", "-Wall", "-Wextra", "-Werror",
                        "-fPIC", "-shared", "-O2", "-I", source / "include", bridge,
                        target / triple / "release/libtinyasr.a", "-Wl,--exclude-libs,ALL",
                        "-Wl,--gc-sections", "-Wl,-z,max-page-size=16384", "-Wl,--no-undefined",
                        "-Wl,-soname,libcreator_speech.so", "-Wl,-s", "-ldl", "-llog", "-lm",
                        "-o", artifact], check=True)
        print(artifact)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("tinyasr", type=Path)
    parser.add_argument("ndk", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--abi", choices=TARGETS, action="append", help="Repeat to select specific ABIs")
    args = parser.parse_args()
    build(args.tinyasr.resolve(), args.ndk.resolve(), args.output.resolve(), args.abi or TARGETS)
