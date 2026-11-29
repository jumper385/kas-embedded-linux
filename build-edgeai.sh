#!/bin/sh
cd "$(dirname "$0")"
exec env KAS_BUILD_DIR=build-beagley-edgeai kas build beagley-ai-edgeai.yml "$@"
