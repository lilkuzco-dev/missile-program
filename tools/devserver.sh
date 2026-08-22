#!/bin/bash
# Drive a headless dev server through a scripted list of console commands.
#
# Every in-world claim this repo makes is produced by this script, because the alternative -
# screenshots - is not available here (CLAUDE.md rule 6: Screen Recording permission is not
# granted, so screencapture returns wallpaper).
#
# Two dev-server quirks are handled here rather than rediscovered every time, because both fail
# SILENTLY and both have already cost a run:
#
#   1. `pause-when-empty-seconds=0`. A dev server with no players "pauses" after 60 seconds and
#      simply stops executing - piped commands still echo into the log, but nothing behind them
#      runs. The log looks fine.
#   2. `/forceload add` refuses more than 256 chunks with a chat-only message. A 17x17 request is
#      289 and generates nothing at all; the command reports the refusal and the survey that
#      follows honestly reports zero.
#   3. The port. Several sessions share this machine and run their own dev servers; 25599 was
#      already held by another session's warfront server, and the only symptom is FAILED TO BIND
#      followed by a normal-looking BUILD SUCCESSFUL. 25781 is picked to be unusual. If it ever
#      collides, change it here - do NOT go hunting for the process holding it, because a
#      pattern-matched kill on this machine has already killed Jesse's own Minecraft session once
#      (CLAUDE.md rule 1).
#
# Usage:
#   tools/devserver.sh "cmd one" "cmd two" ...
#   DELAY=20 tools/devserver.sh ...        # seconds between commands (default 10)
#   BOOT=60 tools/devserver.sh ...         # seconds to wait for boot (default 45)
#   FRESH=1 tools/devserver.sh ...         # delete the dev world first
set -euo pipefail

cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-$HOME/jdks/jdk-25.0.4+7/Contents/Home}"

RUN_DIR=run-server
DELAY="${DELAY:-10}"
BOOT="${BOOT:-45}"
LOG="${LOG:-$RUN_DIR/devserver.log}"

if [ "${FRESH:-0}" = "1" ]; then
  rm -rf "$RUN_DIR/devworld"
fi

mkdir -p "$RUN_DIR"
printf '# dev server, disposable\neula=true\n' > "$RUN_DIR/eula.txt"
cat > "$RUN_DIR/server.properties" <<'PROPS'
level-seed=missileprogram
level-name=devworld
online-mode=false
server-port=25781
max-tick-time=-1
# Without this the server stops executing after 60 idle seconds and every later command is a no-op.
pause-when-empty-seconds=0
PROPS

# Build the stdin script: wait for boot, then one command per DELAY, then stop.
{
  printf 'BOOT=%s DELAY=%s commands=%s\n' "$BOOT" "$DELAY" "$#" >&2
} 2>/dev/null

#   4. Boot is waited for, not slept through. A fixed sleep was fine until a Minecraft client was
#      running on the same machine: the boot took longer than the sleep, every command landed
#      before the overworld existed and "unexpected error"ed, `stop` was swallowed with them, and
#      the server ran until something killed it. BOOT is now the ceiling (x6) on waiting for the
#      server's own "Done (" line.
perl -e '
  $| = 1;
  my ($boot, $delay, $log, @cmds) = @ARGV;
  my $waited = 0;
  until (-f $log && `grep -c "Done (" "$log"` > 0) {
      sleep 1;
      last if ++$waited > $boot * 6;
  }
  for my $c (@cmds) {
      print "$c\n";
      sleep $delay;
  }
  print "stop\n";
' "$BOOT" "$DELAY" "$LOG" "$@" | ./gradlew runServer --no-daemon --console=plain > "$LOG" 2>&1

echo "--- log: $LOG"
if grep -qiE '\bERROR\b|Exception|Caused by' "$LOG"; then
  echo "!!! errors in the log:"
  grep -iE '\bERROR\b|Exception|Caused by' "$LOG" | head -20
  exit 1
fi
echo "no errors in the log"
