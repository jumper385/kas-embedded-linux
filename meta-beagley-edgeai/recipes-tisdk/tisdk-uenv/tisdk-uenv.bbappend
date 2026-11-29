# Keep files/uEnv-sk.txt: TI's j722s SRC_URI still asks for it.
FILESEXTRAPATHS:prepend:beagley-ai := "${THISDIR}/files:"
SRC_URI:append:beagley-ai = " file://uEnv-beagley.txt"

do_deploy:beagley-ai() {
    install -d ${DEPLOYDIR}
    install -m 0644 ${WORKDIR}/uEnv-beagley.txt ${DEPLOYDIR}/uEnv.txt
}
