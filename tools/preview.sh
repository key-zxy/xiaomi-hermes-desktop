#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out="${1:-$PWD/artifacts}"

mkdir -p "$out"
build="$(mktemp -d)"
export XDG_CACHE_HOME="$build/cache"
mkdir -p "$XDG_CACHE_HOME"
trap 'rm -rf "$build"' EXIT
JVM=(java -Djava.awt.headless=true)
compiler=("${JVM[@]}" -m jdk.compiler/com.sun.tools.javac.Main)
scene=app/java/local/xiaohe/relay/FaceScene.java
"${compiler[@]}" -encoding UTF-8 -d "$build/current" "$scene" tools/RecordScene.java tools/RenderPreview.java
paint() {
  local cp="$1" dest="$2"
  "${JVM[@]}" -cp "$cp" RecordScene |
    "${JVM[@]}" -cp "$build/current" RenderPreview |
    ffmpeg -hide_banner -loglevel error -y -f rawvideo -pix_fmt bgr24 -s 800x480 -r 25 -i - \
      -c:v ffv1 -level 3 -threads 2 -pix_fmt bgr0 "$dest"
}
gif() {
  ffmpeg -hide_banner -loglevel error -y -filter_complex_threads 2 -i "$1" \
    -filter_complex '[0:v]split[a][b];[a]palettegen=stats_mode=diff[p];[b][p]paletteuse=dither=bayer:bayer_scale=4:diff_mode=rectangle' -loop 0 "$2"
}
paint "$build/current" "$build/master.mkv"
gif "$build/master.mkv" "$out/小赫-新版动效.gif"
ffmpeg -hide_banner -loglevel error -y -i "$build/master.mkv" -c:v libx264 -threads 2 -crf 16 -pix_fmt yuv420p -movflags +faststart "$out/小赫-新版动效.mp4"
