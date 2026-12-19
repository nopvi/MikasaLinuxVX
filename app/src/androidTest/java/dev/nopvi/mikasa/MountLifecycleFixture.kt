package dev.nopvi.mikasa

import android.content.Context
import dev.nopvi.mikasa.engine.ChrootEngine
import dev.nopvi.mikasa.engine.MountTable
import java.io.File

/** Export the production scripts for device-check.sh to exercise as emulator root. */
internal object MountLifecycleFixture {
    fun write(context: Context) {
        val engine = ChrootEngine()
        val base = "/data/local/tmp/mikasa-mount-ci"
        val mount = engine.mountCommand("ci").replace(ChrootEngine.BASE, base)
        val unmount = engine.unmountCommand("ci").replace(ChrootEngine.BASE, base)
        val script = """
            set -eu
            [ "${'$'}(id -u)" = 0 ] || { echo 'Rooted emulator required'; exit 1; }
            [ ! -e '$base' ] || { echo 'Fixture path already exists'; exit 1; }
            mkdir -p '$base/ci'
            touch '$base/ci/.mikasa-installed'
            ${MountTable.functions}
            cleanup() {
              (
                $unmount
              ) || return 1
              rm -rf '$base'
            }
            trap cleanup EXIT
            before_dev=${'$'}(mount_record /dev)
            before_pts=${'$'}(mount_record /dev/pts)
            (
              $mount
            )
            mount_record '$base/ci/proc'
            mount_record '$base/ci/dev/pts'
            before_proc=${'$'}(mount_record '$base/ci/proc')
            (
              $mount
            )
            [ "${'$'}before_proc" = "${'$'}(mount_record '$base/ci/proc')" ]
            (
              $unmount
            )
            ! has_mounts '$base/ci'
            [ "${'$'}before_dev" = "${'$'}(mount_record /dev)" ]
            [ "${'$'}before_pts" = "${'$'}(mount_record /dev/pts)" ]
            echo MOUNT_LIFECYCLE_OK
        """.trimIndent()
        File(context.getExternalFilesDir(null), "mount-check.sh").writeText(script)
    }
}
