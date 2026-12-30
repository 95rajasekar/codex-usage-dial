'use strict';
const fs=require('node:fs'), os=require('node:os'), path=require('node:path');
const tls=require('node:tls'), crypto=require('node:crypto'), cp=require('node:child_process');
const readline=require('node:readline'), QR=require('qrcode-terminal/vendor/QRCode');
const platform=require('./platform.cjs');
const root=process.platform==='win32' && process.env.LOCALAPPDATA
  ? path.join(process.env.LOCALAPPDATA,'UsageDial') : path.join(os.homedir(),'.usage-dial');
const file=n=>path.join(root,n);
function limits(result){
  const b=result.rateLimitsByLimitId?.codex ?? result.rateLimits;
  if (!b) throw Error('limits');
  const out={};
  for (const w of [b.primary,b.secondary]){
    if (!w||![300,10080].includes(w.windowDurationMins)||!Number.isFinite(w.usedPercent)||w.usedPercent<0||w.usedPercent>100) continue;
    const reset=Number.isSafeInteger(w.resetsAt)&&w.resetsAt>0&&w.resetsAt<1e11?w.resetsAt:0;
    out[w.windowDurationMins]={left:Math.round(100-w.usedPercent),reset};
  }
  if(!Object.keys(out).length) throw Error('limits');
  return out;
}
// A separate, local stdio process. Its protocol and credentials are never served over the network.
function readCodex(bin){
  return new Promise((resolve,reject)=>{
    const app=cp.spawn(bin[0],[...bin.slice(1),'app-server'],{cwd:root,windowsHide:true,stdio:['pipe','pipe','ignore']});
    let done=false;
    const timer=setTimeout(()=>finish('timeout'),18000);
    function finish(error,data){
      if(done)return;done=true;clearTimeout(timer);
      app.stdin.end();app.kill();
      if(error)reject(Error(error));else resolve(data);
    }
    app.on('error',()=>finish('cli'));app.stdin.on('error',()=>finish('cli'));
    app.on('exit',()=>finish('login'));
    function send(message){app.stdin.write(JSON.stringify(message)+'\n')}
    readline.createInterface({input:app.stdout}).on('line',line=>{
      let msg;try{msg=JSON.parse(line)}catch{return}
      if(done||!msg)return;
      if(msg.id===1){
        if(msg.error)return finish('cli');
        send({method:'initialized'});
        send({id:2,method:'account/rateLimits/read'});
      }else if(msg.id===2){
        if(msg.error||!msg.result)return finish('login');
        try{finish(null,limits(msg.result))}catch{finish('limits')}
      }
    });
    send({id:1,method:'initialize',params:{clientInfo:{name:'usage_dial',title:'Usage Dial',version:'1.1.0'},capabilities:{experimentalApi:false}}});
  });
}
function page(code){
  let qr=new QR(-1,0);qr.addData(code);qr.make();
  let n=qr.getModuleCount(),d='';
  for(let i=0;i<n;i++)for(let j=0;j<n;j++)if(qr.isDark(i,j))d+='M'+j+' '+i+'h1v1h-1z';
  return `<!DOCTYPE html><meta charset="utf-8"><title>Pair Usage Dial</title><style>body{font:17px/1.5 system-ui;background:#101319;color:white;text-align:center;margin:6vh auto;max-width:580px}h1{letter-spacing:-1px;margin:0}svg{width:min(380px,80vw);background:white;border-radius:18px}p{color:#b3bfcb}b{color:#67efd0}code{overflow-wrap:anywhere;user-select:all;display:block;background:#202834;padding:14px;border-radius:12px}small{color:#98a5ba}</style><b>USAGE DIAL</b><h1>Pair your Android widget</h1><p>On your home network, scan this QR code with your phone camera. Copy the text and paste it into Usage Dial, then tap <b>Connect</b>.</p><svg viewBox="-4 -4 ${n+8} ${n+8}" shape-rendering="crispEdges"><path d="${d}"/></svg><p>Or transfer this private pairing code to your phone.</p><code>${code}</code><p><small>Keep this code private. Close this page after pairing.<br>Keep your computer awake and the helper running.</small></p>`;
}
function start(){
  if(process.platform!=='win32')process.umask(0o077);
  fs.mkdirSync(root,{recursive:true,mode:0o700});
  const bin=platform.cli();
  if(cp.spawnSync(bin[0],[...bin.slice(1),'--version'],{stdio:'ignore',windowsHide:true,timeout:10000}).status!==0)throw Error('Install Codex CLI and sign in with codex login first.');
  const ips=platform.addresses(os.networkInterfaces());
  const ip=process.argv[2]||ips[0];
  if(!ips.includes(ip))throw Error('Join a private Wi-Fi network. Available private addresses: '+ips.join(', '));
  if(!['cert.pem','key.pem','secret'].every(n=>fs.existsSync(file(n)))){
    platform.identity(file);
  }
  const cert=fs.readFileSync(file('cert.pem')),key=fs.readFileSync(file('key.pem'));
  const fingerprint=crypto.createHash('sha256').update(new crypto.X509Certificate(cert).raw).digest('base64url');
  const secret=fs.readFileSync(file('secret'));
  if(!/^[a-zA-Z0-9_-]{32}$/.test(secret.toString()))throw Error('Invalid pairing files. See README.md to reset the helper.');
  const code=['UD1',ip,fingerprint,secret.toString()].join(':');
  let loading=null,cache=null,updated=0;
  function fetchLimits(){
    if(cache&&Date.now()-updated<20000&&Date.now()>=updated)return Promise.resolve(cache);
    if(!loading) loading=readCodex(bin).then(x=>{cache=x;updated=Date.now();return x}).finally(()=>{loading=null});
    return loading;
  }
  const server=tls.createServer({cert,key,minVersion:'TLSv1.2',handshakeTimeout:5000},socket=>{
    socket.on('error',()=>{});socket.setTimeout(24000,()=>socket.destroy());
    let s='';socket.setEncoding('ascii');
    function authenticate(chunk){
      s+=chunk;
      if(s.length>33)return socket.destroy();
      if(!s.includes('\n'))return;
      socket.removeListener('data',authenticate);
      const given=Buffer.from(s.trim());
      if(given.length!==secret.length||!crypto.timingSafeEqual(given,secret))return socket.destroy();
      fetchLimits().then(w=>socket.end(JSON.stringify({windows:w,at:updated})+'\n'),
        e=>socket.end(JSON.stringify({error:['cli','login','timeout','limits'].includes(e.message)?e.message:'login'})+'\n'));
    }
    socket.on('data',authenticate);
  });
  server.maxConnections=8;
  server.on('error',e=>{console.error('Cannot start helper:',e.code,'Check for another copy.');process.exitCode=1});
  server.listen(48761,ip,()=>{
    fs.writeFileSync(file('pair.html'),page(code));
    console.log('Usage Dial on '+ip+'. Keep this window open. Ctrl+C stops it.');
    console.log('Private pairing page: '+file('pair.html'));
    if(ips.length>1)console.log('Other addresses: '+ips.filter(x=>x!==ip).join(', ')+'. To choose one: node bridge.cjs <IP>');
    platform.pairingPage(file('pair.html'));
    fetchLimits().then(()=>console.log('Ready. Usage limits received.'),e=>console.error('No limits yet ('+e.message+'). Check your connection and codex login status. The helper will retry on the next request.'));
  });
}
module.exports={limits,readCodex,page};
if(require.main===module){try{start()}catch(e){console.error(e.message);process.exitCode=1}}
