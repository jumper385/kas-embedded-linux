SUMMARY = "BeagleY-AI vision_apps firmware (BeagleBoard 11.00.00.08 build, BeagleY-AI memory map)"
LICENSE = "CLOSED"
COMPATIBLE_MACHINE = "beagley-ai"
PACKAGE_ARCH = "${MACHINE_ARCH}"
INHIBIT_DEFAULT_DEPS = "1"

SRC_URI = "file://vx_app_rtos_linux_c7x_1.out \
           file://vx_app_rtos_linux_c7x_2.out \
           file://vx_app_rtos_linux_mcu2_0.out"
S = "${WORKDIR}"

do_configure[noexec] = "1"
do_compile[noexec] = "1"

do_install() {
    install -d ${D}${nonarch_base_libdir}/firmware/beagley
    install -m 0644 ${WORKDIR}/vx_app_rtos_linux_*.out ${D}${nonarch_base_libdir}/firmware/beagley/
}

FILES:${PN} = "${nonarch_base_libdir}/firmware/beagley"
INSANE_SKIP:${PN} = "arch already-stripped"
INHIBIT_PACKAGE_STRIP = "1"
INHIBIT_PACKAGE_DEBUG_SPLIT = "1"
INHIBIT_SYSROOT_STRIP = "1"
