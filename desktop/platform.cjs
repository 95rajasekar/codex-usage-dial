'use strict';
const crypto=require('node:crypto');
const path=require('node:path');
const fs=require('node:fs');
const cp=require('node:child_process');

function identity(file) {
  // Create a local TLS identity without requiring a separate OpenSSL install.
  const forge=require('node-forge');
  const pair=crypto.generateKeyPairSync('rsa',{
    modulusLength:2048,
    publicKeyEncoding:{type:'spki',format:'pem'},
    privateKeyEncoding:{type:'pkcs8',format:'pem'}
  });
  const certificate=forge.pki.createCertificate();
  certificate.publicKey=forge.pki.publicKeyFromPem(pair.publicKey);
  certificate.serialNumber='01'+crypto.randomBytes(15).toString('hex');
  certificate.validity.notBefore=new Date(Date.now()-300000);
  certificate.validity.notAfter=new Date(Date.now()+730*86400000);
  const name=[{name:'commonName',value:'Usage Dial'}];
  certificate.setSubject(name);certificate.setIssuer(name);
  certificate.setExtensions([
    {name:'basicConstraints',cA:false},
    {name:'keyUsage',digitalSignature:true,keyEncipherment:true},
    {name:'extKeyUsage',serverAuth:true}
  ]);
  certificate.sign(forge.pki.privateKeyFromPem(pair.privateKey),forge.md.sha256.create());
  fs.writeFileSync(file('key.pem'),pair.privateKey,{mode:0o600});
  fs.writeFileSync(file('cert.pem'),forge.pki.certificateToPem(certificate),{mode:0o600});
  fs.writeFileSync(file('secret'),crypto.randomBytes(24).toString('base64url'),{mode:0o600});
}
function selectCli(folders) {
  for(const dir of [...new Set(folders.filter(Boolean))]){
    if(!path.isAbsolute(dir))continue;
    const native=path.join(dir,'codex.exe');
    if(fs.existsSync(native))return [native];
    // npm installs a .cmd shim. Invoke the official JS entry with Node directly.
    const entry=path.join(dir,'node_modules','@openai','codex','bin','codex.js');
    if(fs.existsSync(entry))return [process.execPath,entry];
  }
  throw Error('Codex CLI missing. In Command Prompt run npm install -g @openai/codex and then codex login.');
}
function cli(){
  if(process.env.USAGE_DIAL_CODEX)return [process.env.USAGE_DIAL_CODEX];
  if(process.platform!=='win32')return ['codex'];
  const dirs=(process.env.PATH||'').split(';').map(x=>x.replace(/^"|"$/g,''));
  if(process.env.APPDATA)dirs.push(path.join(process.env.APPDATA,'npm'));
  if(process.env.USERPROFILE)dirs.push(path.join(process.env.USERPROFILE,'.local','bin'));
  return selectCli(dirs);
}
function pairingPage(filename){
  if(process.platform==='darwin'&&!process.env.USAGE_DIAL_HEADLESS)cp.spawnSync('/usr/bin/open',[filename]);
  if(process.platform==='win32'&&!process.env.USAGE_DIAL_HEADLESS){
    const explorer=path.join(process.env.SystemRoot||'C:\\Windows','explorer.exe');
    cp.spawn(explorer,[filename],{windowsHide:true,stdio:'ignore',detached:true})
      .on('error',()=>console.log('Open the pairing page shown above in a browser.')).unref();
  }
}
function addresses(interfaces){
  const list=[];
  for(const [label,records] of Object.entries(interfaces)){
    for(const rec of records||[]){
      if(rec.family!=='IPv4'||rec.internal||!/^(10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)/.test(rec.address))continue;
      const rank=/vethernet|virtual|vmware|hyper-v|vpn|tunnel|tailscale|wsl|docker|host.only|bluetooth/i.test(label)?3:
        /wi-?fi|wireless|wlan/i.test(label)?0:/ethernet/i.test(label)?1:2;
      list.push({rank,ip:rec.address});
    }
  }
  return [...new Set(list.sort((a,b)=>a.rank-b.rank).map(x=>x.ip))];
}
module.exports={identity,cli,selectCli,pairingPage,addresses};
