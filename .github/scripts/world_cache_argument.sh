#!/usr/bin/env bash
# The world cache's size for one job of the nightly, as the Gradle argument that sets it, printed on
# standard output: `-PworldCacheGigabytes=N`, or `-PworldCache=off` when the runner has no disk to
# spare.
#
# The cache (`WorldDiskCache` in the shared test support) is what lets the classes of a tier that
# read the same world make it once: the first stores it under the user's home, and a later one in
# the same job reads it back instead of generating it again, as long as the cache still holds it.
# Past its cap the cache deletes worlds to make room, every world on settings other than the
# defaults before any default one, so a cap smaller than what the tier stores loses some repeats;
# the nightly workflow's comments say how much each tier stores. A world of 2,048 rows is a file of
# about 1.8 GB (a 1,024-row one measured 452 MB, and the 2,048-row grid has four times the cells),
# so the build's default cap of 20 GB can be more than the runner's disk holds, and a full disk
# fails more than the cache. So the cap is what is free under the home directory when the job
# starts, less the allowance below for everything else the job writes there.
#
# Usage: world_cache_argument.sh ALLOWANCE_GIGABYTES
set -euo pipefail

allowance_gigabytes="${1:?usage: world_cache_argument.sh ALLOWANCE_GIGABYTES}"

# For the log: what the runner had when the job began.
df -h "$HOME" >&2

# In gibibytes, rounded up by `df`, and read as gigabytes, each 7% smaller than a gibibyte. The
# rounding can add up to one gibibyte and the 7% takes back more than that once more than about
# 15 GiB is free, so the cap errs small on any disk worth caching on, and on a smaller one can
# take up to a gigabyte of the allowance.
free_gibibytes=$(df --output=avail -BG "$HOME" | tail -n 1 | tr -dc '0-9')
cap_gigabytes=$(( free_gibibytes - allowance_gigabytes ))

if (( cap_gigabytes < 1 )); then
    echo "World cache off: ${free_gibibytes} GiB free, ${allowance_gigabytes} GB kept for the build" >&2
    echo "-PworldCache=off"
else
    echo "World cache capped at ${cap_gigabytes} GB: ${free_gibibytes} GiB free, ${allowance_gigabytes} GB kept for the build" >&2
    echo "-PworldCacheGigabytes=${cap_gigabytes}"
fi
