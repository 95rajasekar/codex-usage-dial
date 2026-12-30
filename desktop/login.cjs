'use strict';
const cp = require('node:child_process');
try {
  const [exe, ...args] = require('./platform.cjs').cli();
  const result = cp.spawnSync(exe, [...args, 'login'], {stdio:'inherit'});
  if (result.error) throw result.error;
  process.exitCode = result.status ?? 1;
} catch (error) {
  console.error(error.message);
  process.exitCode = 1;
}
