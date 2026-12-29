# Original module audit

Source: https://github.com/kageno95/berkas

The source is an AxManager plugin. Its WebUI calls AxManager-specific JavaScript and shell interfaces. The main engine script is obfuscated and assembles an eval payload from string fragments. The payload has not been executed; runtime behavior is not verified.

The standalone scaffold deliberately does not execute the original shell scripts. No anti-ban or anti-detection guarantee is made.
