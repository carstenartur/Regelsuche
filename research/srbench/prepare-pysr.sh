#!/usr/bin/env bash
# Run in the Python environment that will execute the comparison.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
julia_bin=${PYTHON_JULIAPKG_EXE:-$(command -v julia)}
project="$root/target/srbench-julia"
mkdir -p "$project"
cp "$root"/research/srbench/julia/{Project,Manifest}.toml "$project/"
"$julia_bin" --project="$project" --startup-file=no -e '
    VERSION == v"1.10.10" || error("Use Julia 1.10.10")
    using Pkg
    Pkg.instantiate()
    Pkg.precompile()'
cmp "$root/research/srbench/julia/Manifest.toml" "$project/Manifest.toml"
export PYTHON_JULIAPKG_PROJECT="$project" PYTHON_JULIAPKG_EXE="$julia_bin"
export PYTHON_JULIAPKG_OFFLINE=yes PYTHON_JULIACALL_THREADS=1 PYTHON_JULIACALL_COMPILED_MODULES=yes
python - <<'PY'
import pysr
from pysr.julia_import import jl
print(pysr.__version__, jl.seval("string(Base.pkgversion(SymbolicRegression))"))
PY
