IMAGE_INSTALL:append:beagley-ai = " beagley-edgeai-fw"
IMAGE_INSTALL:append:beagley-ai = " python3-numpy"
IMAGE_INSTALL:append:beagley-ai = " ti-tidl-osrt-dev"
ROOTFS_POSTPROCESS_COMMAND:append:beagley-ai = " beagley_fw_links;"

beagley_fw_links() {
    fw=${IMAGE_ROOTFS}${nonarch_base_libdir}/firmware
    ln -sf beagley/vx_app_rtos_linux_c7x_1.out  $fw/j722s-c71_0-fw
    ln -sf beagley/vx_app_rtos_linux_c7x_2.out  $fw/j722s-c71_1-fw
    ln -sf beagley/vx_app_rtos_linux_mcu2_0.out $fw/j722s-main-r5f0_0-fw
}
