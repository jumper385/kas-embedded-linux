# Bake the BeagleY-AI vision_apps memory map into the base device tree.
FILESEXTRAPATHS:prepend := "${THISDIR}/files:"
SRC_URI:append:beagley-ai = " file://k3-am67a-beagley-ai-edgeai.dtsi"

do_configure:prepend:beagley-ai() {
    d=${S}/arch/arm64/boot/dts/ti
    install -m 0644 ${WORKDIR}/k3-am67a-beagley-ai-edgeai.dtsi $d/
    grep -q 'k3-am67a-beagley-ai-edgeai.dtsi' $d/k3-am67a-beagley-ai.dts || \
        echo '#include "k3-am67a-beagley-ai-edgeai.dtsi"' >> $d/k3-am67a-beagley-ai.dts
}
