# F-Droid preparation

`fdroid/metadata/dev.nopvi.mikasa.yml` is a proposed recipe for the `fdroid` flavor in v1.0.2. Inclusion and publication in the official F-Droid repository require review by its maintainers.

## Artwork flavors

The `standard` flavor retains the imported wallpaper and distribution marks in `app/src/standard/`. The `fdroid` flavor has a separately rendered, original GPL-3.0-only wallpaper, distribution initials instead of logos, an original fallback terminal symbol and Lucide's ISC-licensed send icon for the Telegram link. Both flavors share the new GPL line logo and adaptive launcher. The F-Droid recipe removes the standard artwork, reference documents, import tool and historical screenshots before its source scan.

Editable artwork is in `artwork/`. To regenerate PNGs, install CairoSVG and Pillow in a development environment and run `python3 tools/render_artwork.py`. These tools are not needed to build the app: the rendered PNGs and Android vectors are committed. User-selected wallpapers remain local to the device and are not bundled or uploaded.

## Prepared

- Public GPL-3.0-only source and command-line Gradle builds, using JDK 21 in the current F-Droid buildserver and NDK 27.2.12479018. Java bytecode targets version 17.
- English and Indonesian Fastlane descriptions, changelogs and an original store icon.
- Equal Cancel and Download actions before starting or resuming a rootfs download. The prompt explains that executable rootfs contents are outside F-Droid's review. No transfer starts before confirmation.
- A flavor-specific recipe, source cleanup rules and version-tag update configuration.
- The same Saweria donation URL in the app, recipe and `.github/FUNDING.yml`.

The JNI PTY is built from vendored source. `com.github.luben:zstd-jni:1.5.6-9@aar` is fetched from Maven Central; its POM declares BSD-2-Clause and a matching source artifact is available there. Its native libraries and provenance still need the normal F-Droid dependency review. No blanket scanner exceptions are used.

## Validate and submit

In a checkout of `fdroid/fdroiddata`, copy `fdroid/metadata/dev.nopvi.mikasa.yml` to `metadata/dev.nopvi.mikasa.yml`, then run:

```sh
fdroid readmeta
fdroid rewritemeta dev.nopvi.mikasa
fdroid lint dev.nopvi.mikasa
fdroid build dev.nopvi.mikasa
```

The build must run in the official buildserver environment. Resolve the recipe's release tag to its full commit hash when preparing the fdroiddata submission. Local metadata lint, source scanning and Gradle builds alone do not establish acceptance or publication. Store metadata is read from the release tag, not automatically from the latest main-branch commit. Only screenshots from the `fdroid` flavor should be added to Fastlane.

After a successful build, submit the metadata through a merge request to `fdroid/fdroiddata`, or open a Request for Packaging, using an authenticated GitLab account. The project is newly published: the current inclusion policy normally requires six months of public development, with exceptions such as evidence of existing users. Include that evidence or discuss eligibility with maintainers.

## Signing

An upstream APK signature does not prove that an F-Droid build is reproducible. The recipe has no `Binaries` or `AllowedAPKSigningKeys` claim. F-Droid normally signs its own builds; sharing the GitHub signing certificate would require a separately verified reproducible-build setup. Private signing keys and passwords remain outside the repository and must not be sent with an F-Droid submission.

The two flavors use the same application ID. Switching between an upstream-signed APK and an eventual F-Droid-signed APK may require backing up app data and uninstalling the existing version first.

## References

- [Inclusion Policy](https://f-droid.org/docs/Inclusion_Policy/)
- [Submitting to F-Droid](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/)
- [Build Metadata Reference](https://f-droid.org/docs/Build_Metadata_Reference/)
- [Descriptions, graphics and screenshots](https://f-droid.org/docs/All_About_Descriptions_Graphics_and_Screenshots/)
- [fdroiddata contributing instructions](https://gitlab.com/fdroid/fdroiddata/-/blob/master/CONTRIBUTING.md)
