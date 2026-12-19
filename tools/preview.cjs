/** Backward-compatible entry point. Desktop drawing now uses standard Java2D. */
const path=require('node:path'),cp=require('node:child_process');
const r=cp.spawnSync('bash',[path.join(__dirname,'preview.sh'),...process.argv.slice(2)],{stdio:'inherit'});
if(r.error)throw r.error;
process.exitCode=r.status??1;
