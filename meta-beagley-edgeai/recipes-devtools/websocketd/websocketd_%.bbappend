# Upstream 'master' no longer contains the pinned commit; fetch it by hash alone.
SRC_URI:remove = "git://github.com/joewalnes/websocketd.git;protocol=https;branch=master;destsuffix=src/github.com/joewalnes/websocketd"
SRC_URI:append = " git://github.com/joewalnes/websocketd.git;protocol=https;nobranch=1;destsuffix=src/github.com/joewalnes/websocketd"
