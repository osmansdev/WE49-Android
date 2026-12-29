#!/bin/sh
# Fetches the pinned Play! core (BSD-2-Clause) and its dependencies into engine/ps2_core/play.
set -e
DIR="$(cd "$(dirname "$0")/.." && pwd)/engine/ps2_core/play"
COMMIT=fcca0c4ad8dc6cbc4f182194a067247a9c564f7c
[ -d "$DIR/.git" ] || git init -q "$DIR"
cd "$DIR"
git remote get-url origin >/dev/null 2>&1 || git remote add origin https://github.com/jpd002/Play-.git
git fetch -q --depth 1 origin $COMMIT
git checkout -q FETCH_HEAD
git submodule update --init --depth 1 deps/Framework deps/CodeGen deps/Dependencies deps/Nuanceur deps/libchdr
git -C deps/Dependencies submodule update --init --depth 1
