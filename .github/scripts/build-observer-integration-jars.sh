#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
lockstep_root="${OBSERVER_LOCKSTEP_ROOT:-$repo_root/.lockstep}"
core="$lockstep_root/TotemCore"
core_jar="$core/build/libs/totem-core-0.7.25.jar"
wrapper="$core/gradlew"

assert_checkout() {
  local repo="$1" commit="$2" version="$3"
  test "$(sed -n 's/^minecraft_version=//p' "$lockstep_root/$repo/gradle.properties")" = "26.4"
  test "$(git -C "$lockstep_root/$repo" rev-parse HEAD)" = "$commit"
  test "$(sed -n 's/^mod_version=//p' "$lockstep_root/$repo/gradle.properties")" = "$version"
}

assert_production_jar() {
  local archive="$1" mod_id="$2" version="$3"
  local entries

  test -f "$archive"
  case "$archive" in
    */build/libs/*.jar) ;;
    *)
      printf 'Expected a production JAR under build/libs, got %s\n' "$archive" >&2
      return 1
      ;;
  esac
  case "$(basename "$archive")" in
    *-dev.jar|*-sources.jar)
      printf 'Refusing non-production integration artifact %s\n' "$archive" >&2
      return 1
      ;;
  esac

  entries="$(jar tf "$archive")"
  grep -Fxq 'fabric.mod.json' <<< "$entries"
  if grep -Eq '/(gametest|integrationGametest|e2e)/' <<< "$entries"; then
    printf 'Production integration artifact contains test-only classes: %s\n' "$archive" >&2
    return 1
  fi
  unzip -p "$archive" fabric.mod.json \
    | jq -e --arg mod_id "$mod_id" --arg version "$version" \
        '.id == $mod_id and .version == $version' >/dev/null
}

assert_checkout TotemCore 40f14c18fb1261c3530e46bd6355a656b75dd4bb 0.7.25
assert_checkout TotemExcavation e3296d0d3014c5c6e25ac2768ff81d77b48f3459 0.1.17
assert_checkout TotemRemnant 7b614957c96937ae94e2d6ddfb9535f83e417997 0.2.33
assert_checkout TotemAutomata 3d40b56d3762916ea284d7c4fa41a44b3ea8a254 0.1.29
assert_checkout TotemNexus 68a16ffb801173c91effd223dd4903efe5d86f61 0.3.33
assert_checkout TotemVillagers e74eddf5335c95f371d489ded50a299aa30eeb51 0.1.41
assert_checkout TotemLocksmith 527ac76a9de1c432376e5741caf537950dc1c66c 0.1.14

chmod +x "$wrapper"
"$wrapper" -p "$core" jar --no-daemon --stacktrace
assert_production_jar "$core_jar" totem-core 0.7.25

"$wrapper" -p "$lockstep_root/TotemExcavation" \
  -PtotemCoreJar="$core_jar" jar --no-daemon --stacktrace
excavation_jar="$lockstep_root/TotemExcavation/build/libs/totem-excavation-0.1.17.jar"
assert_production_jar "$excavation_jar" totem-excavation 0.1.17

"$wrapper" -p "$lockstep_root/TotemRemnant" \
  -PtotemCoreJar="$core_jar" remapJar --no-daemon --stacktrace
remnant_jar="$lockstep_root/TotemRemnant/build/libs/totem-remnant-0.2.33.jar"
assert_production_jar "$remnant_jar" totem-remnant 0.2.33

"$wrapper" -p "$lockstep_root/TotemAutomata" \
  -PtotemCoreJar="$core_jar" \
  -PtotemExcavationJar="$excavation_jar" \
  -PincludeTotemExcavationRuntime=false jar --no-daemon --stacktrace
assert_production_jar \
  "$lockstep_root/TotemAutomata/build/libs/totem-automata-0.1.29.jar" \
  totem-automata 0.1.29

"$wrapper" -p "$lockstep_root/TotemNexus" \
  -PtotemCoreJar="$core_jar" jar --no-daemon --stacktrace
assert_production_jar \
  "$lockstep_root/TotemNexus/build/libs/totem-nexus-0.3.33.jar" \
  totem-nexus 0.3.33

"$wrapper" -p "$lockstep_root/TotemVillagers" \
  -PtotemCoreJar="$core_jar" -PtotemRemnantJar="$remnant_jar" \
  jar --no-daemon --stacktrace
assert_production_jar \
  "$lockstep_root/TotemVillagers/build/libs/totem-villagers-0.1.41.jar" \
  totem-villagers 0.1.41

"$wrapper" -p "$lockstep_root/TotemLocksmith" \
  -PtotemCoreJar="$core_jar" jar --no-daemon --stacktrace
assert_production_jar \
  "$lockstep_root/TotemLocksmith/build/libs/totem-locksmith-0.1.14.jar" \
  totem-locksmith 0.1.14
