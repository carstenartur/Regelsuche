export OPENBLAS_NUM_THREADS=1 OMP_NUM_THREADS=1 MKL_NUM_THREADS=1 NUMEXPR_NUM_THREADS=1 VECLIB_MAXIMUM_THREADS=1 BLIS_NUM_THREADS=1
export PYTHONPATH=$PWD/ext:${PYTHONPATH:-}
repo=${REPO:-../r}
CP="$PWD/classes"
for m in core measurement-core egraph search validation math-algorithms; do CP="$CP:$(realpath "$repo")/regelsuche-$m/target/classes"; done
export CP
mkdir -p classes results work
