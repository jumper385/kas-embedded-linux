# These benchmarks fetch files from git.ti.com matrix-gui-v2-apps, which is
# flaky / has stale checksums. Not needed for Edge AI.
RDEPENDS:${PN}:remove = "arm-ddr-bandwidth openssl-perf"
