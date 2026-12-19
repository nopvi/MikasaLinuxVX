# Proposed F-Droid submission

Use this text for a Request for Packaging after the v1.0.2 tag is available. It is a submission draft, not evidence of acceptance.

## MikasaLinuxVX

- Application ID: `dev.nopvi.mikasa`
- License: GPL-3.0-only
- Source: https://github.com/nopvi/MikasaLinuxVX
- Release: https://github.com/nopvi/MikasaLinuxVX/releases/tag/v1.0.2
- Proposed recipe: https://github.com/nopvi/MikasaLinuxVX/blob/main/fdroid/metadata/dev.nopvi.mikasa.yml
- Build flavor: `fdroid`
- Donation verification: https://github.com/nopvi/MikasaLinuxVX/blob/main/.github/FUNDING.yml

MikasaLinuxVX provides a native Android terminal and a rooted Linux chroot manager. It supports multiple PTYs, resumable rootfs downloads, archive verification, managed mounts and English/Indonesian settings. A local Android shell works without root; the published Linux rootfs images require ARM64 and root access.

The F-Droid flavor uses original GPL artwork and distro initials instead of the standard flavor's imported artwork. The recipe removes the standard artwork and historical screenshots before scanning. Rootfs downloads require explicit confirmation and explain that the executable software is outside F-Droid's review. No private signing keys, proprietary SDKs or store-specific accounts are required to build the app.

The project is newly published. Please assess eligibility under the public-development rule; download counters alone are not claimed as evidence of existing users. The recipe still needs a build and dependency review in the official F-Droid buildserver, followed by the usual inclusion review.

An eventual F-Droid build is expected to use F-Droid's signing certificate. Upstream signing keys remain private; no reproducible-build or shared-signature claim is made.
