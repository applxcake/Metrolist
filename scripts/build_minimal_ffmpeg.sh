#!/usr/bin/env bash
# Linux x86_64 first: build FFmpeg, retain the matching release's ABI-compatible JNI glue.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
root="$PWD"
work="$root/build/minimal-ffmpeg"
version=8.1.2-1.5.14
platform=linux-x86_64
[[ "$(uname -sm)" == 'Linux x86_64' ]] || { echo 'This build currently supports Linux x86_64 only.' >&2; exit 1; }
mkdir -p "$work" "$work/tmp"
export TMPDIR="$work/tmp"
export CCACHE_DIR="$work/ccache"
export SOURCE_DATE_EPOCH=1773878400
jobs="${FFMPEG_BUILD_JOBS:-4}"
prefix="$work/install"
fetch() {
    local url="$1" sha="$2" archive="$work/${1##*/}"
    if [[ ! -f "$archive" ]]; then
        curl --fail --location --retry 3 "$url" --output "$archive.part"
        mv "$archive.part" "$archive"
    fi
    printf '%s  %s\n' "$sha" "$archive" | sha256sum --check --status
}
fetch https://ffmpeg.org/releases/ffmpeg-8.1.2.tar.xz 464beb5e7bf0c311e68b45ae2f04e9cc2af88851abb4082231742a74d97b524c
fetch https://www.openssl.org/source/openssl-3.5.7.tar.gz a8c0d28a529ca480f9f36cf5792e2cd21984552a3c8e4aa11a24aa31aeac98e8
fetch https://downloads.videolan.org/pub/videolan/dav1d/1.5.3/dav1d-1.5.3.tar.xz 732010aa5ef461fa93355ed2c6c5fedb48ddc4b74e697eaabe8907eaeb943011
fetch https://zlib.net/zlib-1.3.2.tar.gz bb329a0a2cd0274d05519d61c667c062e06990d72e125ee2dfa8de64f0119d16
fetch https://repo.maven.apache.org/maven2/org/bytedeco/ffmpeg/$version/ffmpeg-$version-$platform.jar 6d0f000c4ddede3b669aa7c5c585e9b71f69b7f621fed7ab28ec01045dc336d0
fetch https://repo.maven.apache.org/maven2/org/bytedeco/ffmpeg/$version/ffmpeg-$version-sources.jar 8f15502bd5651b0814dee9eebc8addbeaf10293456ec058694704ab2a9df18f4
for archive in ffmpeg-8.1.2.tar.xz openssl-3.5.7.tar.gz dav1d-1.5.3.tar.xz zlib-1.3.2.tar.gz; do
    directory="${archive%.tar.*}"
    [[ -d "$work/$directory" ]] || tar -xf "$work/$archive" -C "$work"
done
# Static PIC dependencies become part of LGPL shared FFmpeg libraries; no system codec/TLS dependency.
if [[ ! -f "$prefix/lib/libz.a" ]]; then
    (cd "$work/zlib-1.3.2"
        CFLAGS='-Os -fPIC' ./configure --static --prefix="$prefix"
        make -j"$jobs"
        make install)
fi
if [[ ! -f "$prefix/lib/libssl.a" ]]; then
    (cd "$work/openssl-3.5.7"
        ./Configure linux-x86_64 no-shared no-tests no-apps no-docs no-module no-legacy \
            --prefix="$prefix" --libdir=lib -Os -fPIC
        make -j"$jobs"
        make install_sw)
fi
if [[ ! -f "$prefix/lib/libdav1d.a" ]]; then
    meson setup "$work/dav1d-build" "$work/dav1d-1.5.3" --prefix="$prefix" --libdir=lib \
        --default-library=static --buildtype=minsize -Db_staticpic=true -Denable_tools=false -Denable_tests=false
    meson compile -C "$work/dav1d-build" -j "$jobs"
    meson install -C "$work/dav1d-build"
fi
export PKG_CONFIG_LIBDIR="$prefix/lib/pkgconfig"
flags=(
    --prefix="$prefix" --disable-everything --disable-autodetect
    --disable-programs --disable-doc --disable-debug --disable-static --enable-shared
    --disable-gpl --disable-nonfree --enable-version3 --disable-hwaccels
    --enable-pic --enable-small --optflags=-Os --enable-runtime-cpudetect
    --enable-pthreads --enable-network --enable-openssl --enable-libdav1d --enable-zlib
    --pkg-config-flags=--static --extra-cflags="-I$prefix/include -ffile-prefix-map=$work=."
    --extra-ldflags="-L$prefix/lib"
    --enable-avutil --enable-avcodec --enable-avformat --enable-avfilter --enable-avdevice
    --enable-swresample --enable-swscale
    "--enable-decoder=opus,aac,aac_latm,vorbis,flac,mp3,mp3float,alac"
    "--enable-decoder=pcm_u8,pcm_s16le,pcm_s16be,pcm_s24le,pcm_s24be,pcm_s32le,pcm_s32be,pcm_f32le,pcm_f32be,pcm_f64le,pcm_f64be,pcm_alaw,pcm_mulaw"
    "--enable-decoder=h264,hevc,vp8,vp9,libdav1d,mpeg4,mjpeg,png"
    --enable-encoder=aac "--enable-muxer=ipod,mp4"
    "--enable-demuxer=matroska,mov,hls,mpegts,wav,ogg,flac,mp3,aac"
    "--enable-parser=aac,aac_latm,opus,vorbis,flac,mpegaudio,h264,hevc,vp8,vp9,av1,mpeg4video,png"
    "--enable-protocol=file,pipe,http,https,tcp,tls,crypto,data,udp"
    "--enable-filter=abuffer,abuffersink,atempo,asetrate,aresample,aformat"
    "--enable-bsf=aac_adtstoasc,extract_extradata,h264_mp4toannexb,hevc_mp4toannexb,vp9_superframe_split"
)
printf '%q ' "${flags[@]}" > "$work/configure-flags.txt"
printf '\n' >> "$work/configure-flags.txt"
(cd "$work/ffmpeg-8.1.2"
    ./configure "${flags[@]}"
    python3 - "${flags[@]}" <<'PY'
import pathlib, re, sys
config = pathlib.Path('config_components.h').read_text()
for flag in sys.argv[1:]:
    match = re.fullmatch(r'--enable-(decoder|encoder|demuxer|muxer|parser|protocol|filter|bsf)=(.*)', flag)
    if match:
        kind, names = match.groups()
        for name in names.split(','):
            # Buffer endpoints are unconditional libavfilter APIs, not selectable filters.
            if kind == 'filter' and name in ('abuffer', 'abuffersink'):
                continue
            assert f'#define CONFIG_{name.upper()}_{kind.upper()} 1' in config, f'Disabled {kind}: {name}'
config = pathlib.Path('config.h').read_text()
assert '#define CONFIG_GPL 0' in config and '#define CONFIG_NONFREE 0' in config
assert '#define CONFIG_LGPLV3 1' in config
PY
    make -j"$jobs"
    make install)
python3 - "$work" "$platform" "$version" <<'PY'
import pathlib, shutil, subprocess, sys, zipfile
work, platform, version = pathlib.Path(sys.argv[1]), sys.argv[2], sys.argv[3]
stage = work / 'stage'
shutil.rmtree(stage, ignore_errors=True)
natives = stage / 'org/bytedeco/ffmpeg' / platform
natives.mkdir(parents=True)
with zipfile.ZipFile(work / f'ffmpeg-{version}-{platform}.jar') as stock:
    for name in stock.namelist():
        if name.startswith(f'org/bytedeco/ffmpeg/{platform}/libjni') and name.endswith('.so'):
            (natives / pathlib.Path(name).name).write_bytes(stock.read(name))
        elif name.startswith('META-INF/') and ('LICENSE' in name or 'NOTICE' in name):
            target = stage / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(stock.read(name))
for lib in sorted((work / 'install/lib').glob('lib*.so.*')):
    # Include the SONAME once, not the unversioned and fully versioned duplicates.
    if lib.is_symlink():
        shutil.copyfile(lib, natives / lib.name)
for lib in natives.iterdir():
    subprocess.run(['strip', '--strip-unneeded', str(lib)], check=True)
    subprocess.run(['patchelf', '--set-rpath', '$ORIGIN', str(lib)], check=True)
    print(f'{lib.name}: {lib.stat().st_size} bytes')
# Resolve every JNI reference now, not only symbols exercised by the audio tests.
import os
for lib in natives.glob('*.so*'):
    result = subprocess.run(['ldd', '-r', str(lib)], env={**os.environ, 'LD_LIBRARY_PATH': str(natives)},
                            text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, check=True)
    if 'not found' in result.stdout or 'undefined symbol:' in result.stdout:
        raise SystemExit(result.stdout)
notice = stage / 'META-INF/metrolist-ffmpeg'
notice.mkdir(parents=True, exist_ok=True)
for source in [work / 'ffmpeg-8.1.2/COPYING.LGPLv3', work / 'ffmpeg-8.1.2/COPYING.GPLv3',
               work / 'openssl-3.5.7/LICENSE.txt', work / 'dav1d-1.5.3/COPYING',
               work / 'zlib-1.3.2/LICENSE',
               work / 'configure-flags.txt', work / 'ffmpeg-8.1.2/config.h',
               work / 'ffmpeg-8.1.2/config_components.h']:
    shutil.copyfile(source, notice / source.name)
shutil.copyfile(work.parent.parent / 'docs/minimal-ffmpeg.md', notice / 'BUILD-NOTES.md')
output = work / f'ffmpeg-{version}-{platform}-minimal.jar'
temporary = output.with_suffix('.jar.part')
with zipfile.ZipFile(temporary, 'w', compression=zipfile.ZIP_DEFLATED, compresslevel=9) as jar:
    for path in sorted(stage.rglob('*')):
        if path.is_file():
            entry = zipfile.ZipInfo(path.relative_to(stage).as_posix(), (2026, 3, 19, 0, 0, 0))
            entry.compress_type = zipfile.ZIP_DEFLATED
            entry.external_attr = 0o100644 << 16
            jar.writestr(entry, path.read_bytes(), compresslevel=9)
temporary.replace(output)
print(f'{output}: {output.stat().st_size} bytes')
PY
# Publish this bundle beside the binary: exact unmodified sources, configuration, and rebuilding instructions.
sources="$work/source-bundle-layout"
mkdir -p "$sources/scripts" "$sources/docs" "$sources/build/minimal-ffmpeg"
cp "$work/ffmpeg-8.1.2.tar.xz" "$work/openssl-3.5.7.tar.gz" "$work/dav1d-1.5.3.tar.xz" \
    "$work/zlib-1.3.2.tar.gz" "$work/ffmpeg-$version-sources.jar" "$work/configure-flags.txt" \
    "$sources/build/minimal-ffmpeg/"
cp "$root/scripts/build_minimal_ffmpeg.sh" "$sources/scripts/"
cp "$root/docs/minimal-ffmpeg.md" "$sources/docs/"
tar --sort=name --mtime="@$SOURCE_DATE_EPOCH" --owner=0 --group=0 --numeric-owner \
    -cf "$work/ffmpeg-$version-minimal-sources.tar" -C "$sources" .
sha256sum "$work/ffmpeg-$version-$platform-minimal.jar" "$work/ffmpeg-$version-minimal-sources.tar"
