SUMMARY = "BeagleY-AI Edge AI userspace (TIDL/TIOVX ARM libs + model zoo) from BeagleBoard's 11.00.00.08 image"
DESCRIPTION = "TI's 11.00 Yocto layers build vision_apps/TIOVX from the 11.2 code line \
(libtivision_apps.so.11.2.0). That does not match the C7x firmware (RTOS 11.00.00.06, beagley-edgeai-fw), \
and the 11_00 model zoo (TIDL tools 11_00_08) is rejected by that firmware. BeagleBoard's prebuilt image \
ships a matched set: libtivision_apps.so.11.0.0, the TIDL runtime libs, and a model zoo compiled with \
TIDL tools 11_00_00_00. This recipe extracts those files from the image. \
tisdk-edgeai-image.bbappend (beagley_userspace_override) moves them into place."
LICENSE = "CLOSED"
COMPATIBLE_MACHINE = "beagley-ai"
PACKAGE_ARCH = "${MACHINE_ARCH}"
INHIBIT_DEFAULT_DEPS = "1"
DEPENDS = "e2fsprogs-native xz-native"

BB_IMG = "beagley-ai-edge-ai-11.00.00.08-2025-09-06.img"
SRC_URI = "https://files.beagle.cc/file/beagleboard-public-2021/images/${BB_IMG}.xz;unpack=0"
SRC_URI[sha256sum] = "15590838f83501a636364199da2f1bf7cda501bbdc918c64beb36f18a92604e6"

# Root filesystem = partition 2, start sector 262145 (x 512 bytes).
BB_ROOTFS_OFFSET = "134218240"

BB_LIBS = "libtivision_apps.so.11.0.0 libvx_tidl_rt.so.1.0 libtidl_onnxrt_EP.so.1.0 \
           libtidl_tfl_delegate.so.1.0 libonnxruntime.so.1.15.0"

S = "${WORKDIR}"
do_configure[noexec] = "1"

# Needs ~10 GB free in WORKDIR while it runs (the image is decompressed, read, then deleted).
do_compile() {
    img=${WORKDIR}/${BB_IMG}
    out=${WORKDIR}/extract
    rm -rf $out
    mkdir -p $out/lib
    xz -dc ${WORKDIR}/${BB_IMG}.xz > $img
    for f in ${BB_LIBS}; do
        debugfs -R "dump /usr/lib/$f $out/lib/$f" "$img?offset=${BB_ROOTFS_OFFSET}"
        [ -s $out/lib/$f ] || bbfatal "Could not extract /usr/lib/$f from ${BB_IMG}"
    done
    debugfs -R "rdump /opt/model_zoo $out" "$img?offset=${BB_ROOTFS_OFFSET}"
    [ -d $out/model_zoo ] || bbfatal "Could not extract /opt/model_zoo from ${BB_IMG}"
    rm -f $img
}

do_install() {
    d=${D}${datadir}/beagley-edgeai-userspace
    install -d $d/lib
    install -m 0755 ${WORKDIR}/extract/lib/* $d/lib/
    cp -R --no-preserve=ownership ${WORKDIR}/extract/model_zoo $d/
}

FILES:${PN} = "${datadir}/beagley-edgeai-userspace"
EXCLUDE_FROM_SHLIBS = "1"
INSANE_SKIP:${PN} = "already-stripped ldflags arch file-rdeps libdir textrel"
INHIBIT_PACKAGE_STRIP = "1"
INHIBIT_PACKAGE_DEBUG_SPLIT = "1"
INHIBIT_SYSROOT_STRIP = "1"
SYSROOT_DIRS_IGNORE += "${datadir}/beagley-edgeai-userspace"
