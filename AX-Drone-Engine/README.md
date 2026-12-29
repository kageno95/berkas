# AX Drone Engine

Standalone Android app scaffold. GitHub Actions builds a debug APK whenever files in this directory change.

Download the APK from the Actions workflow run under Artifacts.

Current build includes a native Compose dashboard and local-only zoom presets. It does not modify Mobile Legends camera/POV. The supplied AxManager plugin depends on privileged AxManager APIs; its obfuscated engine has not been executed or integrated.


## Native POV control (v0.2.0)

The Android app uses a native root-shell bridge to call the installed AxManager plugin at `cheos_drone_horizontal/patch.sh`. The AxManager plugin must already be enabled and its service running. Select POV 1–5 to invoke the module's verified download/install flow; OFF removes the installed `mini_patch` folder. Root access is requested through KernelSU/Magisk. This app does not bypass anti-cheat.

Build trigger: native POV bridge stabilized in source commit 264fcbf.
