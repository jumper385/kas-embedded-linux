IMAGE_INSTALL:append:beagley-ai = " beagley-edgeai-fw"
IMAGE_INSTALL:append:beagley-ai = " python3-numpy"
IMAGE_INSTALL:append:beagley-ai = " ti-tidl-osrt-dev"
IMAGE_INSTALL:append:beagley-ai = " beagley-edgeai-userspace"
ROOTFS_POSTPROCESS_COMMAND:append:beagley-ai = " beagley_fw_links; beagley_userspace_override;"

beagley_fw_links() {
    fw=${IMAGE_ROOTFS}${nonarch_base_libdir}/firmware
    ln -sf beagley/vx_app_rtos_linux_c7x_1.out  $fw/j722s-c71_0-fw
    ln -sf beagley/vx_app_rtos_linux_c7x_2.out  $fw/j722s-c71_1-fw
    ln -sf beagley/vx_app_rtos_linux_mcu2_0.out $fw/j722s-main-r5f0_0-fw
}

# Replace TI's 11.2 userspace libs and 11_00_08 model zoo with BeagleBoard's matched 11.00 set
# (see recipes-tisdk/beagley-edgeai-userspace). Runs after all packages are installed.
beagley_userspace_override() {
    src=${IMAGE_ROOTFS}${datadir}/beagley-edgeai-userspace
    [ -d $src ] || bbfatal "beagley-edgeai-userspace is not in the rootfs"
    for f in $src/lib/*.so.*; do
        n=$(basename $f)
        mv -f $f ${IMAGE_ROOTFS}${libdir}/$n
        ln -sf $n ${IMAGE_ROOTFS}${libdir}/${n%%.so.*}.so
    done
    rm -rf ${IMAGE_ROOTFS}/opt/model_zoo
    mv $src/model_zoo ${IMAGE_ROOTFS}/opt/model_zoo
    rm -rf $src
}
