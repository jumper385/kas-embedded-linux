# AGENTS.md — BeagleY-AI Edge AI image (kas / Yocto)

> For AI agents picking this up: read **Current status** first, then the rest for context.
> Keep this file up to date: after every step, update Current status, the log, and any
> fixes/risks, so a fresh session can resume from here. The user runs all commands
> (build host and board) and pastes the output; the agent has no access to either machine.

## Working rules (mandatory for every agent reply)
The user finds option lists, parallel task lists and surprise long waits frustrating. Follow these rules.

**R1. Give one instruction per reply.** One step, one command block. Never give a list of things to run.
Never give "option A or option B". The agent decides. If the agent cannot decide, it gives one short
check that decides, and waits for the result.

**R2. Write in ASD-STE100 style.**
- Use the imperative. Use one action per sentence. Keep sentences to 20 words or fewer.
- Use one word for one thing. Use the exact names of files, recipes and commands.
- Do not use "maybe", "probably", "you could", "should be fine". State the fact or state the check.

**R3. Use this format for every instruction.** Labels are normal markdown text. Only the
command goes in a code block, so the copy button copies a runnable command and nothing else.

> **STEP n: <what this step does, one line>**
> **Where:** build host | board · **Time:** <estimate>
>
> ```sh
> cd /absolute/dir
> <commands only — no labels, no prose>
> ```
>
> **Expect:** <the exact line or condition that means success>
> **If not:** <what to paste back>

After R3, update this file (Current status + Session log) and send it.

**R4. Gate every long process.** A long process is anything over 10 minutes (full image build,
OSRT/onnxruntime/clang builds, flashing). Before a long process, run the cheapest checks that can
make it fail, in this order, one step per reply:
1. Parse check: `bitbake -e <target> | grep` for the variable just changed (under 1 min).
2. Single-recipe build of each recipe that was changed or is new (`bitbake -c cleansstate X && bitbake X`).
3. Dry run: `bitbake -n tisdk-edgeai-image` (shows the task count; catches missing providers).
4. Only then the long process. State the TIME estimate. Tell the user it is safe to walk away.

**R5. Make failures easy to read.** Never use `tail` on a compile log: one compiler line is
thousands of characters, and the real error is often far from the end. Extract only error lines,
cut to 300 characters:
`grep -nE 'FAILED:|error:|undefined reference|fatal error|No such file' "$L" | grep -v -- '-Werror' | cut -c1-300 | head -30`
To find the failing log after any bitbake run, use the path bitbake prints:
`L=$(grep -o 'Logfile of failure stored in: .*' /tmp/stepN.log | head -1 | awk '{print $NF}')`.
`oe-pkgdata-util find-path` takes exactly one path per call.
Package names in pkgdata/recipes can differ from names in the image manifest (debian.bbclass renames packages
that ship one shared library, e.g. ti-tidl-osrt → libonnxruntime1.15.0). Grep manifests for a file-based name too.
When grepping `bitbake -e` output, anchor on `^VAR=` only; `ERROR`/`skipped` also appear inside variable and function dumps.
Never ask the user to scroll through or paste full compiler command lines.

**R6. One change at a time.** Change one thing, verify it, record it here, then change the next thing.

## Current status (last updated 2026-11-29 22:11 AWST)
- **Phase:** NEW APPROACH (user decision 20:13): install only TI's model runtimes (`ti-tidl-osrt`).
  The full `:edgeai` bundle is dropped. Goal: a model runs on the C7x from Python. Nothing else.
- **Why:** the `:edgeai` bundle pulls in camera/GStreamer/demo components that fail to build against
  BeagleBoard's vision_apps (no TI_2A_wrapper). They are not needed to run models.
- **Last result:** STEP 5 passed. `:edgeai` override gone; `ti-tidl-osrt-dev` in IMAGE_INSTALL; ti-tidl-osrt
  recipe parses (PACKAGES = src dbg staticdev dev doc locale + main). Repo changes for STEP 5 are applied on the build host.
- **STEP 7 result (confirmed):** package `ti-tidl-osrt` ships python `onnxruntime`, `tflite_runtime`, `dlr` (+ libonnxruntime.so.1.15.0).
  `ti-tidl-osrt-dev` (in the image) pulls in `ti-tidl-osrt` (standard -dev → ${PN} dependency). RDEPENDS of both are empty,
  so **python3-numpy is not pulled in automatically**. Both runtimes import numpy.
- **STEP 9 result:** full build OK (37 tasks run). Image:
  `build-beagley-edgeai/deploy-ti/images/beagley-ai/tisdk-edgeai-image-beagley-ai.rootfs.wic.xz`.
  Manifest check failed: `find` picked the license manifest. **Deploy dir is `deploy-ti/`, not `tmp-default-glibc/deploy/`**
  (this is also why STEP 8 found no manifest).
- **Image additions in `tisdk-edgeai-image.bbappend`:** beagley-edgeai-fw, python3-numpy, ti-tidl-osrt-dev.
- **STEP 10 result:** manifest has beagley-edgeai-fw, python3-numpy 1.26.4, ti-tidl. `.wic.bmap` and `.wic.xz` exist
  (symlinks to the 20261129123634 build). bmaptool installed on build host (/usr/bin/bmaptool).
  `ti-tidl-osrt` / `-dev` NOT found by name. Likely cause: debian.bbclass package renaming — ti-tidl-osrt ships
  `libonnxruntime.so.1.15.0`, so its packages are renamed `libonnxruntime1.15.0` / `libonnxruntime-dev`
  (the same names seen in deploy/ipk on 11-29 19:28).
- **STEP 10b result (confirmed):** manifest has `libonnxruntime1.15.0` and `libonnxruntime-dev` (1.0-r0_edgeai_4)
  = ti-tidl-osrt renamed. Image is ready to flash.
- **Flash setup (user, 21:58):** ollama-srv is remote. User flashes on a local CachyOS PC with bmaptool installed;
  SD card is `/dev/sdb` (user-stated; the flash step guards on RM=1 before writing).
- **Image files are on the CachyOS PC** (22:02).
- **STEP 12 result:** flashed; board boots to login (22:11).
- **Current step given to user:** STEP 13 — commit + push the known-good build config (image builds and boots;
  inference not yet verified). Then STEP 14: on board `sh ai-check.sh` and `sh ai-check.sh --model`.
- **Queue (agent issues these one at a time, per R4):**
  1. ~~STEP 5: revert + add osrt + parse check~~ — done 20:26.
  2. ~~Build `ti-tidl-osrt` alone; confirm python modules~~ — done 20:32.
  3. ~~STEP 8: numpy + dry run~~ — done 20:35 (35 tasks to run).
  4. ~~Full build~~ — done 21:45. STEP 10: verify manifest. STEP 11: flash SD card.
  5. On board: `sh ai-check.sh` (section 6: TIDLExecutionProvider), then `sh ai-check.sh --model`
     (runs the TFLite + TIDL delegate python test; edgeai-gst-apps absent by design).
- **Repo changes to commit (applied on build host 20:26):** remove `DISTROOVERRIDES:append = ":edgeai"` (+ its 2 comment lines) from
  `beagley-ai-edgeai.yml`; delete `edgeai-tiovx-modules.bbappend` and `edgeai-gst-plugins.bbappend`;
  add `IMAGE_INSTALL:append:beagley-ai = " ti-tidl-osrt-dev"` and `" python3-numpy"` to `tisdk-edgeai-image.bbappend`; this file.
  (TI's own image uses `ti-tidl-osrt-dev`; re-check after queue item 2.)

## Session log
| When (AWST) | What happened |
|---|---|
| 11-29 19:22 | First check-script run on board: platform layer good (cores, DT memory map, IPC, firmware). False FAILs fixed in script. |
| 11-29 19:25–19:28 | Traced missing python onnxruntime/tflite_runtime + /opt/edgeai-gst-apps to `EDGEAI_STACK:append:edgeai` not being active. |
| 11-29 19:30 | Proposed `DISTROOVERRIDES:append = ":edgeai"`; user started rebuild. |
| 11-29 19:46 | Rebuild failed: edgeai-tiovx-modules test link (TI_2A_wrapper). No lib provides it → skip test subdir via bbappend. |
| 11-29 19:51 | Added Working rules (one instruction per reply, STE style, gate long processes). Issued STEP 1. |
| 11-29 19:58 | edgeai-tiovx-modules OK. Full build failed at edgeai-gst-plugins do_compile; tail showed no error. Changed R5 to grep errors instead of tail. Issued STEP 2. |
| 11-29 20:03 | User: labels inside the code block made copy-paste unusable. Changed R3: only the command in the code block. Re-issued STEP 2. |
| 11-29 20:04 | STEP 2 result: gsttiovxisp.c undefined TI_2A_wrapper_*. Issued STEP 3 (search all sysroots-components incl. .a). |
| 11-29 20:06 | STEP 3: TI_2A_wrapper defined nowhere. Decided: link-time stubs in edgeai-gst-plugins. Issued STEP 4. |
| 11-29 20:08 | User asked for a step back. Explained layers (platform OK / runtime missing / apps missing). Recorded fallback plan. STEP 4 still pending. |
| 11-29 20:12 | User asked how models run with ti-tidl-osrt only. Explained: precompiled artifacts (/opt/model_zoo) + python ORT TIDLExecutionProvider / TFLite delegate; own models compiled off-target with edgeai-tidl-tools 11.00. STEP 4 still pending. |

## Goal
Custom Yocto image for **BeagleY-AI (TI AM67A / J722S)** running TI's Edge AI stack
(SDK 11.00): TIDL inference on the two C7x DSPs, driven from Linux via vision_apps/TIOVX,
usable from Python (ONNX Runtime / TFLite) and edgeai-gst-apps.

## Setup
- Build host: `chenry@ollama-srv:~/oddesey-yocto` (git repo, pushed, clean)
- kas 5.5, Ubuntu noble. Config: `beagley-ai-edgeai.yml`, build dir `build-beagley-edgeai`
- Image output dir: `build-beagley-edgeai/deploy-ti/images/beagley-ai/` (`*.rootfs.wic.xz`, `*.rootfs.manifest`)
- Build: `./build-edgeai.sh` (= `KAS_BUILD_DIR=build-beagley-edgeai kas build beagley-ai-edgeai.yml`)
- bitbake is NOT on PATH; run it via kas:
  `KAS_BUILD_DIR=build-beagley-edgeai kas shell beagley-ai-edgeai.yml -c '<bitbake cmd>'`
- Layers: TI 11.00 pins (oe-core/meta-ti/meta-arago/meta-tisdk/meta-edgeai scarthgap) +
  `meta-beagle` (machine `beagley-ai`) + own layer `meta-beagley-edgeai`:
  - DT overlay/dtsi with the vision_apps reserved-memory map
  - BeagleBoard 11.00 vision_apps firmware (`beagley-edgeai-fw`), symlinked in
    `tisdk-edgeai-image.bbappend` (`beagley_fw_links` rootfs postprocess)
  - Kernel: TI `linux-ti-staging` 6.12 (forced over beagle BSP), BeagleBoard U-Boot kept
  - Minor recipe fixes (ti-vision-apps DEPENDS, ti-test packagegroup, websocketd)
- Repo also contains `meta-oddesey` / `oddesey.yml` = unrelated STM32MP13 board, ignore.

## Current board state (verified with beagley-ai-check.sh)
19 pass, 4 warn, 0 fail. **Platform layer is good:**
- Kernel 6.12.17-ti, 12 vision_apps reserved-memory nodes, all reserved, 512 MiB carveout heap
- Firmware links → `beagley/vx_app_rtos_linux_*.out`
- C7x 0/1 running, main R5F running, wkup R5F (DM) attached
- 7 rpmsg_chrdev channels, /dev/rpmsg_ctrl0..3
- 20 models in /opt/model_zoo (with `artifacts/`), `libtidl_tfl_delegate.so` and
  `libtidl_onnxrt_EP.so` present

**Not yet proven:** an actual inference on the C7x (IPC init never exercised).

## Findings / non-issues
| Symptom | Verdict |
|---|---|
| remoteproc3 `j722s-mcu-r5f0_0-fw` error -2 | Harmless. MCU R5F (79000000.r5f) has no fw, unused. Check script fixed to ignore it. |
| `psplash-start.service` failed | Cosmetic (boot splash). Optional: `IMAGE_FEATURES:remove = "splash"`. |
| `tidl_test` "Could not open testvecs/config/config_list.txt" | Test vectors not installed → test ran nothing. Not a core/IPC failure. Script now WARNs. |
| python `onnxruntime` / `tflite_runtime` missing, no `/opt/edgeai-gst-apps` | **Real problem — root cause below.** |

## Root cause
`layers/ti-sdk/meta-edgeai/recipes-core/images/tisdk-edgeai-image.bb` adds most of the stack in
`EDGEAI_STACK:append:edgeai` (only `:am62axx` gets it by machine). The `edgeai` override is set
in TI's own SDK config but **not** in our kas yml. MACHINEOVERRIDES is
`bsp-bb_org-6_1:aarch64:ti-soc:k3:j722s:beagley-ai` (j722s is fine; `edgeai` absent).

Missing as a result: `ti-tidl-osrt-*` (TI's TIDL-enabled ONNX Runtime + TFLite incl. Python),
`edgeai-gst-apps-source` (/opt/edgeai-gst-apps), `edgeai-gst-plugins`, `edgeai-dl-inferer`,
`edgeai-tiovx-modules`, `edgeai-init`, `ti-gpio-*`, `edgeai-studio-agent`, `ti-edgeai-firmware`.

Note: meta-arago's `onnxruntime_1.20.1` / `tensorflow-lite_2.18.0` are generic (no TIDL) — don't use.

## Fix tried: full `:edgeai` bundle (HISTORY — dropped 20:13, see Current status)
In `beagley-ai-edgeai.yml` → `local_conf_header`:
```
DISTROOVERRIDES:append = ":edgeai"
```
Verify before building:
```
KAS_BUILD_DIR=build-beagley-edgeai kas shell beagley-ai-edgeai.yml -c 'bitbake -e tisdk-edgeai-image' > /tmp/image-env.txt
grep '^OVERRIDES=' /tmp/image-env.txt | tr ':' '\n' | grep -x edgeai
grep ^IMAGE_INSTALL= /tmp/image-env.txt | tr ' ' '\n' | grep -E 'osrt|gst-apps|edgeai-init'
```
Then `./build-edgeai.sh` (large rebuild; OSRT builds ONNX Runtime/TFLite from source).

## Risks (from the dropped `:edgeai` approach; Risk 1 does not apply to osrt-only)
1. **`ti-edgeai-firmware` now installed** (TI EVM firmware). `beagley_fw_links` runs after
   install with `ln -sf`, so links should still point at `beagley/`. If check section 3 shows
   anything else, the cores boot TI EVM firmware that doesn't match the BeagleY memory map →
   expect hangs/IPC errors. Fix: drop it (`EDGEAI_STACK:remove = "ti-edgeai-firmware"` in bbappend)
   or make the links win.
2. Other meta-edgeai recipes change behaviour under `:edgeai` (e.g. ti-vision-apps) — build
   errors may surface in recipes that built fine before. `BB_DANGLINGAPPENDS_WARNONLY = "1"` is set.
3. `edgeai-init` may start a demo/service at boot that grabs the C7x or a display.

## Build failures hit after enabling `:edgeai` (HISTORY — approach dropped 20:13; fixes removed)
1. **edgeai-tiovx-modules do_compile**: `edgeai-tiovx-modules-test` link fails,
   undefined `TI_2A_wrapper_create/_process/_delete`. No .so in the recipe sysroot defines
   them (checked with readelf) → our vision_apps build doesn't ship the 2A (AE/AWB) wrapper.
   The library itself builds; only the test app fails, and the recipe doesn't install it.
   **Fix:** `meta-beagley-edgeai/recipes-tisdk/edgeai-components/edgeai-tiovx-modules.bbappend`
   removes `add_subdirectory(test)` in `do_configure:prepend`.
   **Watch:** other users of TI_2A_wrapper (likely `edgeai-gst-plugins` ISP/tiovxisp element)
   may fail the same way → either get the 2A wrapper into ti-vision-apps or disable that element.
   Not needed for inference on files / USB camera.
   **Status:** fixed, edgeai-tiovx-modules builds (confirmed 19:58).
2. **edgeai-gst-plugins do_compile**: `FAILED: ext/tiovx/libgsttiovx.so` — `gsttiovxisp.c` undefined
   `TI_2A_wrapper_create/_process/_delete`. tiovxisp = ISP element for raw CSI sensors (e.g. IMX219).
   Not needed for USB camera / file input. No staged library defines TI_2A_wrapper_* (STEP 3).
   **Fix:** `edgeai-gst-plugins.bbappend` compiles `${WORKDIR}/ti2a_stub.c` (3 functions returning -1) in
   `do_configure:prepend` and adds the object via `LDFLAGS:append`. Effect: plugin links; `tiovxisp` element
   fails at runtime. **Root fix (deferred):** build TI imaging `ti_2a_wrapper` into ti-vision-apps, then delete the stub.

## Next steps
See **Current status → Queue** at the top.

## Flashing with bmaptool
bmaptool writes only the blocks that hold data (listed in the `.bmap` file), so a flash takes about a minute
instead of writing the whole card. It also verifies checksums.

**Files** (both in `build-beagley-edgeai/deploy-ti/images/beagley-ai/`):
- `tisdk-edgeai-image-beagley-ai.rootfs.wic.xz` — the image (bmaptool decompresses it on the fly)
- `tisdk-edgeai-image-beagley-ai.rootfs.wic.bmap` — the block map
If the `.bmap` is missing, add `IMAGE_FSTYPES:append = " wic.bmap"` to `local_conf_header` and rebuild (short).

**This user's setup:** build host `ollama-srv` is remote; flash on the local CachyOS PC (bmaptool installed), card = `/dev/sdb`.
Stage on ollama-srv: `cp -L ~/oddesey-yocto/build-beagley-edgeai/deploy-ti/images/beagley-ai/tisdk-edgeai-image-beagley-ai.rootfs.wic.{xz,bmap} ~/`
Copy to the PC: `scp chenry@ollama-srv:~/tisdk-edgeai-image-beagley-ai.rootfs.wic.xz chenry@ollama-srv:~/tisdk-edgeai-image-beagley-ai.rootfs.wic.bmap .`
Flash on the PC: `sudo bmaptool copy --bmap tisdk-edgeai-image-beagley-ai.rootfs.wic.bmap tisdk-edgeai-image-beagley-ai.rootfs.wic.xz /dev/sdb`

**Procedure** (on the machine with the SD card reader; if that is not the build host, copy both files there):
1. Install once: `sudo apt install bmap-tools`.
2. Identify the card. Run `lsblk -d -o NAME,SIZE,RM,TRAN,MODEL` with the card OUT, then with the card IN.
   The new line is the card (RM=1, size = card size, TRAN usb or mmc). Never guess: a wrong device erases that disk.
3. Unmount any auto-mounted partitions: `sudo umount /dev/sdX* 2>/dev/null` (fish-safe; `/dev/mmcblk0p*` for built-in readers).
4. Flash:
   ```sh
   D=build-beagley-edgeai/deploy-ti/images/beagley-ai
   sudo bmaptool copy --bmap $D/tisdk-edgeai-image-beagley-ai.rootfs.wic.bmap \
        $D/tisdk-edgeai-image-beagley-ai.rootfs.wic.xz /dev/sdX
   sync
   ```
   Expect: `bmaptool: info: copying time: ...` and `synchronizing '/dev/sdX'` with no ERROR.
5. Remove the card, insert in the BeagleY-AI, boot, run `sh ai-check.sh`.

## How to run a model (ti-tidl-osrt path, no GStreamer apps)
- Models must be precompiled for TIDL ("artifacts"). 20 are already on the board in `/opt/model_zoo/*/artifacts`.
- ONNX: `ort.InferenceSession(model, providers=["TIDLExecutionProvider","CPUExecutionProvider"], provider_options=[{"artifacts_folder": art}, {}])`.
- TFLite: `tflite_runtime.interpreter` + `load_delegate("/usr/lib/libtidl_tfl_delegate.so", {"artifacts_folder": art})`.
- Preprocessing per model: `/opt/model_zoo/<model>/param.yaml` (input size, mean/scale, layout).
- Own models: compile on x86 Linux with TI `edgeai-tidl-tools` matching SDK 11.00; copy model + artifacts to board.
- Verified 20:32: package `ti-tidl-osrt` installs `/usr/lib/python3.12/site-packages/{onnxruntime,tflite_runtime,dlr}`. Needs python3-numpy.

## Check script notes (`beagley-ai-check.sh`)
Board copy is at `~/ai-check.sh`. Updated version: ignores all remoteproc lines from the MCU R5F
device; `--model` order is edgeai-gst-apps → TFLite+TIDL delegate python test (needs
`tflite_runtime` + a model with `artifacts/`) → tidl_test; tidl_test with no testvecs = WARN.
