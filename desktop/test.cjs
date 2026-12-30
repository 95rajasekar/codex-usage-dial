'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const {limits, page} = require('./bridge.cjs');
const {addresses} = require('./platform.cjs');
test('Map both windows by duration and keep only the public meter data', () => {
  const rateLimits = {
    primary:{windowDurationMins:10080,usedPercent:62,resetsAt:2000000000},
    secondary:{windowDurationMins:300,usedPercent:28},
    credits:{balance:51}
  };
  assert.deepEqual(limits({rateLimitsByLimitId:{codex:rateLimits}}), {
    300:{left:72,reset:0},10080:{left:38,reset:2000000000}
  });
});
test('Missing and invalid allowances never become 100% left', () => {
  assert.throws(()=>limits({rateLimits:{primary:{windowDurationMins:300,usedPercent:101}}}));
  assert.deepEqual(limits({rateLimits:{secondary:{windowDurationMins:10080,usedPercent:100}}}),{10080:{left:0,reset:0}});
});
test('Prefer Wi-Fi to virtual networks and omit public interfaces',()=>{
  const nic = address=>[{family:'IPv4', address}];
  assert.deepEqual(addresses({vEthernet:nic('172.21.0.3'),Other:nic('192.0.2.1'),'Wi-Fi':nic('192.168.1.30')}),['192.168.1.30','172.21.0.3']);
});
test('Pairing page renders its QR locally',()=>{
  const html=page('UD1:demo');
  assert.match(html,/<svg/);
  assert.doesNotMatch(html,/https?:\/\//);
});
