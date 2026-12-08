package com.zegreatrob.coupling.plugins.deploy

import java.io.File

// A local stand-in for the AWS CLI that stores S3 objects under `objects/` and records each invocation in `commands`.
// It honours `put-object --if-none-match "*"` and requires create-only, SHA-256 `s3 cp --recursive` uploads.
// A `deny-put` file makes every put-object fail with AccessDenied.
internal fun writeFakeAws(directory: File) {
    directory.resolve("aws").apply {
        writeText(
            """
                    #!/bin/sh
                    set -eu
                    printf '%s\n' "${'$'}*" >> "${directory.absolutePath}/commands"
                    if [ "${'$'}1 ${'$'}2 ${'$'}3" = "s3 cp --recursive" ]; then
                      shift
                      case " ${'$'}* " in *" --no-overwrite "*) ;; *) exit 42 ;; esac
                      case " ${'$'}* " in *" --checksum-algorithm SHA256 "*) ;; *) exit 42 ;; esac
                      mkdir -p "${directory.absolutePath}/objects/coupling/shared/assets"
                      for file in "${'$'}3"/*; do
                        object="${directory.absolutePath}/objects/coupling/shared/assets/${'$'}(basename "${'$'}file")"
                        [ -e "${'$'}object" ] || cp "${'$'}file" "${'$'}object"
                      done
                      exit 0
                    fi
                    operation="${'$'}2"
                    shift 2
                    conditional=false
                    while [ "${'$'}#" -gt 0 ]; do
                      case "${'$'}1" in
                        --key) key="${'$'}2"; shift 2 ;;
                        --body) body="${'$'}2"; shift 2 ;;
                        --if-none-match) [ "${'$'}2" = "*" ] && conditional=true; shift 2 ;;
                        --bucket|--content-type|--cache-control|--checksum-mode|--output) shift 2 ;;
                        *) output="${'$'}1"; shift ;;
                      esac
                    done
                    object="${directory.absolutePath}/objects/${'$'}key"
                    case "${'$'}operation" in
                      put-object) [ ! -e "${directory.absolutePath}/deny-put" ] || { echo "An error occurred (AccessDenied) when calling the PutObject operation" >&2; exit 1; }; [ "${'$'}conditional" = false ] || [ ! -e "${'$'}object" ] || { echo PreconditionFailed >&2; exit 1; }; mkdir -p "${'$'}(dirname "${'$'}object")"; cp "${'$'}body" "${'$'}object" ;;
                      get-object) cp "${'$'}object" "${'$'}output"
                      if [ -e "${directory.absolutePath}/require-concurrent-downloads" ]; then
                        mkdir -p "${directory.absolutePath}/downloads"
                        touch "${directory.absolutePath}/downloads/${'$'}(basename "${'$'}key")"
                        count=0
                        while [ "${'$'}(ls "${directory.absolutePath}/downloads" | wc -l)" -lt 2 ]; do
                          count=${'$'}((count + 1)); [ "${'$'}count" -lt 50 ] || exit 43
                          sleep 0.1
                        done
                      fi ;;
                      head-object) if [ -e "${directory.absolutePath}/require-concurrent-heads" ]; then
                        mkdir -p "${directory.absolutePath}/heads"
                        touch "${directory.absolutePath}/heads/${'$'}(basename "${'$'}key")"
                        count=0
                        while [ "${'$'}(ls "${directory.absolutePath}/heads" | wc -l)" -lt 2 ]; do
                          count=${'$'}((count + 1)); [ "${'$'}count" -lt 50 ] || exit 43
                          sleep 0.1
                        done
                      fi
                      checksum=${'$'}(openssl dgst -sha256 -binary "${'$'}object" | openssl base64 -A); [ ! -e "${directory.absolutePath}/composite" ] || checksum="${'$'}checksum-2"; printf '{"ChecksumSHA256":"%s","CacheControl":"public, max-age=31536000, immutable"}' "${'$'}checksum" ;;
                      *) exit 42 ;;
                    esac
            """.trimIndent(),
        )
        setExecutable(true)
    }
}
