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

**R3. Use this format for every instruction.** Name the machine in the STEP title when it changes
(`ollama-srv` = build host, `board` = BeagleY-AI, `PC` = CachyOS) — the user works on all three. Labels are normal markdown text. Only the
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

## Current status (last updated 2026-11-30 00:07 AWST)
- **MILESTONE (2026-11-30 00:07): the Yocto image runs models on the C7x out of the box.**
  Fresh flash, no LD_LIBRARY_PATH, no /root/libs: `tidl-bench.py` regNetx-200mf → **C7x 5.94 ms (168.5 fps) vs CPU
  72.86 ms, 12.3x**, 103/103 nodes offloaded, no VX_ZONE_ERROR. /opt/model_zoo = BB zoo (11 models, TIDL tools 11_00_00_00).
- **What makes it work:** `:edgeai` override NOT set; image adds ti-tidl-osrt-dev (python onnxruntime/tflite_runtime),
  python3-numpy, beagley-edgeai-fw (BB C7x/R5F firmware, RTOS 11.00.00.06), and beagley-edgeai-userspace (BB's
  matching libtivision_apps.so.11.0.0 + TIDL runtime libs + model zoo, extracted from BB's 11.00.00.08 image and moved
  over TI's 11.2 files by `beagley_userspace_override`).
- **Current step given to user:** STEP 32 — commit + push the configuration (meta-beagley-edgeai, yml) and AGENTS.md.
- **Tools are NOT in the repo (user decision 00:15)** — kept outside git for later: tidl-bench.py, beagley-ai-check.sh,
  sde-demo.c, ppm2png.py (user's PC; board copies in /root are lost on reflash). Their behaviour is documented in this file.
- **Open items (not blocking):**
  1. Stereo demo colour scaling (side quest, resume at S18).
  2. TI's /opt/vision_apps apps on the image still link libtivision_apps.so.11.2.0 (mismatched) — use BB headers +
     11.0.0 lib for anything built against vision_apps (see sde-demo).
  3. Own models: compile with edgeai-tidl-tools **11_00_00_00**-compatible settings for C7x firmware 11_00_00_00
     (BB zoo was compiled with tools 11_00_00_00; tools 11_00_08 artifacts are rejected).
  4. ai-check.sh --model still prefers edgeai-gst-apps / tidl_test; tidl-bench.py is the real model test.
- **Queue:** STEP 28 build `beagley-edgeai-userspace` alone + list package contents → STEP 29 dry run + image build →
  verify rootfs (libs + zoo) → flash → `tidl-bench.py` with no LD_LIBRARY_PATH.
- **Then:** package BB libs (+ zoo if needed) as a binary recipe in meta-beagley-edgeai, replacing ti-vision-apps /
  ti-tidl / ti-tidl-osrt library files; gate per R4; rebuild; flash; re-run tidl-bench without LD_LIBRARY_PATH.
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

## Stereo depth (SDE) / optical flow (DOF) — notes
- AM67A has a Depth and Motion Processing Accelerator (DMPAC) with SDE (stereo disparity) and DOF engines.
- Our R5F firmware (`vx_app_rtos_linux_mcu2_0.out`) registers TIOVX targets DMPAC_SDE / DMPAC_DOF
  (kernels com.ti.hwa.dmpac_sde / dmpac_dof); C7x not involved.
- TI demo: vision_apps `app_stereo` (`/opt/vision_apps/run_app_stereo.sh`, `app_stereo.cfg`, output to display).
  Must use vision_apps binaries that match the 11.0 userspace (i.e. BeagleBoard's /opt/vision_apps), not TI's 11.2 build.
- BB image: has app_stereo.cfg + run_app_stereo.sh but NOT `vx_app_stereo_depth.out` at /opt/vision_apps, and NO
  Stereo0001 test data (cfg expects Stereo0001/{left,right}, 263 frames, 1280x720, 8-bit). Test data comes from TI's
  PSDK RTOS test data set (separate download).
- BB `/opt/vision_apps` programs: arm_ipc/mem/remote_log, c7x_kernel, conformance (+_core/_hwa/_tidl/_video_io),
  heap_stats, heterogeneous, load_test, viss, fd_exchange. **No vx_app_stereo_depth / vx_app_dof.**
  Quick HW check: `vx_app_conformance_hwa.out --filter=*Sde*` / `*Dof*`. Full stereo demo needs building vision_apps
  app_stereo (ollama-srv has an earlier `~/bb-vision-apps` checkout — review later) + TI test data.
- S5 (2026-11-29): `vx_app_conformance_hwa.out --filter=*Sde*` with BB libs: SDE runs on the hardware; 53 pass,
  144 fail. ALL failures = `Can't open image file: left_rect.bmp` (TIOVX conformance test data missing).
  The 53 synthetic-input tests pass → SDE hardware path works. Next: provide TIOVX test data (VX_TEST_DATA_PATH).
- Test data source: TI PSDK RTOS J722S 11.00.00.06 download page, "SOC generic TI sample input data set":
  https://dr-download.ti.com/software-development/software-development-kit-sdk/MD-1bSfTnVt5d/11.00.00.06/psdk_rtos_ti_data_set_11_00_00.tar.gz
  (~2.6 GB; dr-download may need a TI login). Also `psdk_rtos_ti_data_set_11_00_00_j722s.tar.gz` (~20 MB, J722S TIDL
  models for OpenVX tests). Not in tiovx git (checked master/main/11.2.x_tiovx).
- `sde-demo.c` (tools): reads PGM/PPM pair, runs tivxDmpacSdeNode on TIVX_TARGET_DMPAC_SDE (search 0..63, median on,
  app_stereo.cfg settings), prints ms/frame, writes <prefix>_disp.ppm (jet colour), _disp.pgm, _conf.pgm.
  Must `#include <TI/hwa_dmpac_sde.h>` explicitly (hwa_kernels.h does not pull it in).
  Must compile against headers matching libtivision_apps.so.11.0.0 (BB image's /usr/include/processor_sdk);
  11.2 headers give a tivx_dmpac_sde_params_t the 11.0 kernel rejects at vxVerifyGraph.
  Output decode assumed: bit15 sign, bits14..3 disparity (4 frac bits), bits2..0 confidence. Built ON the board
  against 11.2 headers + BB libtivision_apps.so.11.0.0 (rpath /root/libs). Test pair: Middlebury Tsukuba 384x288,
  scene1.row3.col3.ppm (left) / col4 (right), https://vision.middlebury.edu/stereo/data/scenes2001/data/tsukuba/
- **Measured (2026-11-29):** SDE 384x288, search 0..63, median on: **1.54 ms/frame (650 fps)** incl. OpenVX overhead.
  Built against BB headers (`/root/bb-include`, sizeof(tivx_dmpac_sde_params_t) = 44). A few pixels decode to
  255.75 px (top code); >1% exceed the 0..63 search range → demo marks d > 63 as invalid (black) and scales
  colours to the 99th percentile of 0..63. Long files → ollama-srv as gzip+base64 heredoc, then scp (md5-checked).
- Viewing results on the PC: `python3 ppm2png.py *.ppm *.pgm` → PNGs (Firefox / any viewer). CachyOS shell is fish
  (no heredocs; wrap bash syntax in `bash -c '…'`).
- Live stereo needs two synchronized cameras + rectification (LDC) tables from calibration.
- Our image does not include edgeai-gst-plugins (tiovxsde/tiovxdof GStreamer elements); that was the dropped :edgeai path.

## How to run a model (ti-tidl-osrt path, no GStreamer apps)
- Models must be precompiled for TIDL ("artifacts"). 20 are already on the board in `/opt/model_zoo/*/artifacts`.
- ONNX: `ort.InferenceSession(model, providers=["TIDLExecutionProvider","CPUExecutionProvider"], provider_options=[{"artifacts_folder": art}, {}])`.
- TFLite: `tflite_runtime.interpreter` + `load_delegate("/usr/lib/libtidl_tfl_delegate.so", {"artifacts_folder": art})`.
- Preprocessing per model: `/opt/model_zoo/<model>/param.yaml` (input size, mean/scale, layout).
- Own models: compile on x86 Linux with TI `edgeai-tidl-tools` matching SDK 11.00; copy model + artifacts to board.
- Verified 20:32: package `ti-tidl-osrt` installs `/usr/lib/python3.12/site-packages/{onnxruntime,tflite_runtime,dlr}`. Needs python3-numpy.

## Copying files to the board
Pasting files into vi over the serial console (ttyS2) can drop characters. Multi-line shell functions with
heredocs also get mangled when pasted; give board commands as one-liners. Always syntax-check after pasting
(`sh -n file.sh`, `python3 -m py_compile file.py`). Prefer `scp file root@<board-ip>:/root/` (board has network;
`ip -4 addr` on the board shows its IP; root login has no password in this debug-tweaks image).

## Measured performance (C7x/TIDL vs A53 CPU, ONNX Runtime, random input)
| Model | C7x ms/frame | CPU ms/frame | Speedup |
|---|---|---|---|
| ONR-CL-6360-regNetx-200mf | 5.97–6.12 | 74–89 | 12–15x |
| ONR-KD-7060-human-pose-yolox-s-640x640 | 43.71 | 3968 | 90.8x |
| ONR-OD-8020-ssd-lite-mobv2-mmdet-coco-512x512 | 17.91 | 814.5 | 45.5x |
(BeagleBoard 11.00.00.08 libs + model zoo, measured 2026-11-29.)

## Performance check (`tidl-bench.py`)
- Runs one `/opt/model_zoo` ONNX model with `TIDLExecutionProvider` (C7x) and with `CPUExecutionProvider` (A53),
  same random input, 3 warm-up + N timed runs. Prints `RESULT` lines: ms/frame, fps, speedup.
- `python3 tidl-bench.py --list` lists usable models; `python3 tidl-bench.py <name> <N>` picks one.
- Fails early with `FAIL: TIDLExecutionProvider not active` if the C7x path is not in use.
- Measures speed only (random input). Accuracy needs real images + the model's `param.yaml` preprocessing.
- Default model: `ONR-CL-6360-regNetx-200mf` (classification).
- Kept outside the repo by user decision (2026-11-30).

## Check script notes (`beagley-ai-check.sh`)
Board copy is at `~/ai-check.sh`. Updated version: ignores all remoteproc lines from the MCU R5F
device; `--model` order is edgeai-gst-apps → TFLite+TIDL delegate python test (needs
`tflite_runtime` + a model with `artifacts/`) → tidl_test; tidl_test with no testvecs = WARN.
