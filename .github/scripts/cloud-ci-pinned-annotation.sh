#!/usr/bin/env bash
# CI-only fallback for exactly the Maven Central JAR repeatedly throttled during Android
# test packaging. These annotations have no runtime dependencies (only test JUnit in
# the published POM). Do not modify production repositories or dependency versions.
prepare_cloud_annotation_fallback() {
    local root=$1
    local entry=com/google/errorprone/error_prone_annotations/2.11.0/error_prone_annotations-2.11.0.jar
    local hash=721cb91842b46fa056847d104d5225c8b8e1e8b62263b993051e1e5a0137b7ec
    local target="$root/maven/$entry"
    mkdir -p "$(dirname "$target")"
    local origin
    for origin in https://repo1.maven.org/maven2 https://maven-central.storage-download.googleapis.com/maven2; do
        if curl --fail --location --silent --show-error --max-time 25 "$origin/$entry" -o "$target.download" &&
            printf '%s  %s\n' "$hash" "$target.download" | sha256sum --check --status; then
            mv "$target.download" "$target"
            break
        fi
        rm -f "$target.download"
    done
    [[ -f "$target" ]] || return 1
    export CLOUD_PINNED_ANNOTATION_REPO="$root/maven"
    cat > "$root/only-annotations.gradle" <<'GRADLE'
gradle.settingsEvaluated { settings ->
    settings.dependencyResolutionManagement.repositories {
        exclusiveContent {
            forRepository {
                maven {
                    name = 'VerifiedCloudCIErrorProneAnnotations'
                    url = java.nio.file.Paths.get(System.getenv('CLOUD_PINNED_ANNOTATION_REPO')).toUri()
                    metadataSources { artifact() }
                }
            }
            filter {
                includeVersion('com.google.errorprone', 'error_prone_annotations', '2.11.0')
            }
        }
    }
}
GRADLE
    echo "Verified exactly com.google.errorprone:error_prone_annotations:2.11.0 for Android CI"
}
