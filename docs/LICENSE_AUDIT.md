# 1.3.25 scanner

Added `io.github.zxing-cpp:android:3.1.1` ([source and Android wrapper](https://github.com/zxing-cpp/zxing-cpp/tree/v3.1.1/wrappers/android), Apache-2.0). The wrapper declares AndroidX Camera Core and disables barcode writers. Updated the bundled license page. Review the CI runtime inventory and distributed binaries before any separate compliance sign-off.

---

# 1.2.1 license and policy refresh

- Reviewed current app/build.gradle.kts direct runtime dependencies against in-app notices; no dependency change in this release. 1.2.0 Build #113 succeeded and generated Runtime-license-inventory-1.2.0 (artifact 16622442744). The artifact existence was confirmed; full resolved inventory contents and APK resource-level rights were not re-audited in this task.
- Preserved embedded Apache-2.0 text and existing upstream MIT/Glasmio notices verbatim. Clarified actual direct AndroidX modules, Coil modules, commercial SDK and independent school/Apple/map assets; no claim of new redistribution rights.
- Version footers use BuildConfig.VERSION_NAME, never stale hard-coded release numbers. Terms/privacy reflect capability gates, local-only scoped academic results, explicit backup viewer and real permission behavior.
- Public release remains subject to verified operator identity/contact, school authorizations, full transitive/embedded notice review and separate artwork rights. Review actual SDK behavior and applicable legal requirements before public release.

# 1.1.1 license review
- Direct runtime declarations reviewed in app/build.gradle.kts. AndroidX, Glasmio original code, kotlinx.coroutines, Retrofit, OkHttp, Coil, ZXing Embedded/ZXing: Apache-2.0; jsoup: MIT. QQ SDK 3.5.20 is third-party, not OSS. JUnit 4.13.2 (EPL-1.0) is test-only.
- Glasmio pinned source 611819ef9d62a65ebe7cff01275d234a450bf958: original license, THIRD_PARTY_NOTICES.md and capture NOTICE inspected and reproduced in the app. Apple CoreGlyphs, Tapback and listening mode artwork have separate terms; this review does NOT establish redistribution rights. Compact generated SFCompose assets remain in the upstream library build. Obtain permission or remove all such assets and verify the built APK before public distribution.
- School emblem sources and existing MIT notices are included; emblem rights are separate. Map asset origin/redistribution remains unverified.
- Automatic resolved-module/POM license inventory runs in CI; actual transitive versions and missing licenses must be reviewed from the generated report. Do not treat missing metadata as a license grant. APK resource and embedded notice audit is still required.
- Privacy and terms text reflects inspected app implementation; owner must supply verified operator identity and reachable privacy contact, review Tencent SDK behavior, school authorization, retention and applicable legal obligations before public release. The GitHub feedback repository is private and is not a verified public support channel.
