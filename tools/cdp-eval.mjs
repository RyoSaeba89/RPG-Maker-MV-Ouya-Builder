// Evaluate a JS expression in the game running on the OUYA (DEBUG APK only: remote debugging is off in release).
// Setup: adb forward tcp:9222 localabstract:<package.id>_devtools_remote
// Usage: node tools/cdp-eval.mjs "Graphics.isWebGL()"   (Node 22+, built-in WebSocket)
const [{ webSocketDebuggerUrl }] = await (await fetch("http://127.0.0.1:9222/json")).json();
const ws = new WebSocket(webSocketDebuggerUrl);
ws.onopen = () => ws.send(JSON.stringify({ id: 1, method: "Runtime.evaluate",
  params: { expression: process.argv[2], returnByValue: true } }));
ws.onmessage = (m) => {
  const r = JSON.parse(m.data);
  if (r.id !== 1) return;
  const res = r.result?.result;
  console.log(r.result?.exceptionDetails ? "EXC " + JSON.stringify(r.result.exceptionDetails) :
    typeof res?.value === "string" ? res.value : JSON.stringify(res?.value ?? res, null, 1));
  ws.close();
};
