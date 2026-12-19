package dev.nopvi.mikasa.engine

/** POSIX-shell mountinfo queries also work on Android releases without an awk applet. */
internal object MountTable {
    val functions = """
        mount_record() {
          while IFS=' ' read -r mount_id mount_parent mount_device mount_root mount_path mount_rest; do
            if [ "${'$'}mount_path" = "${'$'}1" ]; then
              printf '%s:%s\n' "${'$'}mount_id" "${'$'}mount_path"
              return 0
            fi
          done < /proc/self/mountinfo
          return 1
        }
        has_mounts() {
          while IFS=' ' read -r mount_id mount_parent mount_device mount_root mount_path mount_rest; do
            case "${'$'}mount_path" in "${'$'}1"/*) return 0;; esac
          done < /proc/self/mountinfo
          return 1
        }
    """.trimIndent()
}
