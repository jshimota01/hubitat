#!/bin/sh
set -eu
cd /volume1/docker/echos-speak

TARGET="src/server.js"
TMP="src/server.js.direct-test.tmp"
ENDPOINT="src/direct-text-test.route.tmp"

if [ ! -f "$TARGET" ]; then
  echo "ERROR: src/server.js not found in /volume1/docker/echos-speak."
  exit 1
fi
if grep -q "app.post('/api/textCommand-direct'" "$TARGET"; then
  echo "Endpoint already exists; no changes made."
  exit 0
fi
cp "$TARGET" "${TARGET}.before-direct-text-test-install"

grep -q "const commandDispatcher = require('./commandDispatcher');" "$TARGET" || {
  echo "ERROR: Expected import line not found; no changes made."; exit 1;
}
grep -q "// Command API" "$TARGET" || {
  echo "ERROR: Command API marker not found; no changes made."; exit 1;
}

if ! grep -q "const alexaWrapper = require('./alexaWrapper');" "$TARGET"; then
  awk '
    { print }
    /const commandDispatcher = require\('\''\.\/commandDispatcher'\''\);/ {
      print "const alexaWrapper = require('\''./alexaWrapper'\'');"
    }
  ' "$TARGET" > "$TMP"
  mv "$TMP" "$TARGET"
fi

cat > "$ENDPOINT" <<'ROUTE'
// ============================================================
// DIRECT TEXT COMMAND TEST
// Bypasses CommandDispatcher and invokeAlexa()
// Uses the existing authenticated Alexa Remote 2 instance.
// ============================================================

app.post('/api/textCommand-direct', (req, res) => {
  const status = authManager.getStatus();

  if (!status.authenticated) {
    return res.status(401).json({
      success: false,
      error: 'Bridge server is not authenticated with Amazon.',
    });
  }

  const { serialNumber, text } = req.body || {};

  if (!serialNumber || typeof serialNumber !== 'string') {
    return res.status(400).json({
      success: false,
      error: "Missing or invalid 'serialNumber'.",
    });
  }

  if (!text || typeof text !== 'string' || !text.trim()) {
    return res.status(400).json({
      success: false,
      error: "Missing or invalid 'text'.",
    });
  }

  const alexa = alexaWrapper.getAlexa();
  const startedAt = Date.now();

  logger.info(
    `[DirectTextTest] START textCommand for serial [${serialNumber}]`,
    { text }
  );

  try {
    alexa.sendSequenceCommand(
      serialNumber,
      'textCommand',
      text,
      (err, result) => {
        const durationMs = Date.now() - startedAt;

        if (err) {
          logger.error(
            `[DirectTextTest] CALLBACK ERROR for serial [${serialNumber}] after ${durationMs}ms`,
            {
              errorCode: err.code || null,
              error: err.message || String(err),
            }
          );
        } else {
          logger.info(
            `[DirectTextTest] CALLBACK SUCCESS for serial [${serialNumber}] after ${durationMs}ms`,
            {
              resultType: result === null ? 'null' : typeof result,
              hasResult: result !== undefined && result !== null,
            }
          );
        }
      }
    );

    return res.status(202).json({
      success: true,
      serialNumber,
      command: 'textCommand-direct',
      status: 'accepted',
      message: 'Direct Alexa Remote 2 call initiated.',
    });
  } catch (err) {
    logger.error(
      `[DirectTextTest] SYNCHRONOUS ERROR for serial [${serialNumber}]`,
      { error: err.message || String(err) }
    );

    return res.status(500).json({
      success: false,
      error: err.message || String(err),
    });
  }
});

ROUTE

awk -v routefile="$ENDPOINT" '
  /\/\/ Command API/ {
    while ((getline line < routefile) > 0) print line
    close(routefile)
  }
  { print }
' "$TARGET" > "$TMP"

mv "$TMP" "$TARGET"
rm -f "$ENDPOINT"

echo "Installed temporary direct-call endpoint in src/server.js."
echo "Existing /api/command route was not changed."
echo "Do not restart until the edited file has been reviewed."
