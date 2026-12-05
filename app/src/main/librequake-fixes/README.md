# LibreQuake sound fixes

LibreQuake 0.09-beta (the release BoomDroid bundles) is missing five sounds, so Quake prints
"Couldn't load sound/..." and plays nothing for them (LibreQuake issue 387, fixed upstream by
PR 388 but not released yet). Alex chose (2026-12-05) to ship them ourselves until v0.10.

The files come from LibreQuake's main branch, commit b8a85baa94629a5acf5f1b81aa61a1eb3f39812f
(lq1/sound/...), BSD-3-clause like the rest of LibreQuake. The build adds this folder to the APK
assets, so they land beside the release's files in iwads/LibreQuake/id1/sound/.

Remove this folder when the bundled LibreQuake release includes them.

SHA-256:
- player/slimbrn2.wav c3fa62a8ff33b541853e04c958915df67c03f039f0e05970149090d03b006083
- boss2/death.wav     8922907d94f38a5857dad4db87c2a2c71a9f5b815e8b3abaee3758b56b26ffc4
- boss2/idle.wav      430a3fd77b1ee6e7ec0eed4ddcae59866eb48e5841edaf0020a27c8be2bc7cf1
- boss2/pop2.wav      23bf64b9209d3a09100dd3d2522164d9a94ea1d18f8498500431872a0f856c01
- boss2/sight.wav     feb9c452aa4ecca4ad777c131f3b0795f0c15edfa8f82fe8282e691abbdea936
