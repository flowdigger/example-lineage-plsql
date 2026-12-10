#!/usr/bin/env bash
set -euo pipefail

# Bootstrap unpublished release artifacts into Maven local from fixed revisions.
checkout_root="${LINEAGE_BUILD_LOGIC_ROOT:-build/lineage-build-logic}"
mkdir -p "$checkout_root"
checkout_root="$(cd "$checkout_root" && pwd)"

checkout_pinned() {
    local repository="$1"
    local revision="$2"
    local directory="$checkout_root/$repository"
    if [[ -e "$directory" ]]; then
        printf 'Checkout path already exists: %s\n' "$directory" >&2
        exit 1
    fi
    git init --quiet "$directory"
    git -C "$directory" remote add origin "https://github.com/flowdigger/${repository}.git"
    git -C "$directory" fetch --quiet --depth 1 origin "$revision"
    git -C "$directory" checkout --quiet --detach FETCH_HEAD
    if [[ "$(git -C "$directory" rev-parse HEAD)" != "$revision" ]]; then
        printf 'Unexpected revision for %s\n' "$repository" >&2
        exit 1
    fi
}

checkout_pinned flowdigger-gradle 0710c3735f1af07f92225ee5b2757ee5d8d996e0
checkout_pinned xir-sax 76d5921988b4dcff2ce6d6c41c4b618c2bfa8705
checkout_pinned xir-g4 0a247e1d933f7746dd9f7f0e1164fcc3623618f0
checkout_pinned gradle-antlr-plugin 0b4bb3aac44888968b2cb4c1bddc0d43ebdb09c7
checkout_pinned gradle-antlr-java-plugin 14fd1f46f2bc9c24a2bacb4c9a6e7d2742b39967
checkout_pinned gradle-antlr-plsql-plugin 134c099519f6b29df7edfb70ab7a5364e89a3227
checkout_pinned gradle-xml-plugin 4855e5de61a902572d307db6fcd5272173305953
checkout_pinned gradle-ooxml-plugin 1ed128b7c4cb41783bbd8406de701de6cd67731e
checkout_pinned gradle-python-plugin 69fcf08d109553c884c426633394feefa4cadf9a
checkout_pinned gradle-lineage-plugin 6161bdc4247e1c23f9c18ab4c4e42bbef5103de4

for repository in xir-sax xir-g4 gradle-antlr-plugin gradle-antlr-java-plugin \
    gradle-antlr-plsql-plugin gradle-xml-plugin gradle-ooxml-plugin \
    gradle-python-plugin gradle-lineage-plugin; do
    printf '\nPublishing %s to Maven local\n' "$repository"
    (cd "$checkout_root/$repository" && ./gradlew --no-daemon publishToMavenLocal)
done
