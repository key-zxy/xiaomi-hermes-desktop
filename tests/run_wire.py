"""Run a no-network-provider JVM client against the user's existing unmodified Python relay conversation."""
import argparse,asyncio,importlib.util,pathlib,shutil,tempfile
ROOT=pathlib.Path(__file__).resolve().parents[1]
async def main(file):
 spec=importlib.util.spec_from_file_location('local_relay',file);r=importlib.util.module_from_spec(spec);spec.loader.exec_module(r)
 class Synthetic:
  def transcribe(self,p): assert len(p)>3000;return '你好'
  def reply(self,q,prev): assert q=='你好';return ('你好，小赫','fixture')
  def speak(self,a): assert a=='你好，小赫';return bytes(4800)
 async def handler(reader,writer):
  try:await r.conversation(reader,writer,'fixture-only',Synthetic(),idle=8)
  finally:writer.close();await writer.wait_closed()
 server=await asyncio.start_server(handler,'127.0.0.1',0)
 async with server:
  with tempfile.TemporaryDirectory() as tmp:
   cmd=[shutil.which('javac')] if shutil.which('javac') else ['java','-m','jdk.compiler/com.sun.tools.javac.Main']
   comp=await asyncio.create_subprocess_exec(*cmd,'-d',tmp,str(ROOT/'app/java/Wire.java'),str(ROOT/'tests/WireTest.java'));assert await comp.wait()==0
   run=await asyncio.create_subprocess_exec('java','-cp',tmp,'WireTest',str(server.sockets[0].getsockname()[1]));assert await asyncio.wait_for(run.wait(),18)==0
if __name__=='__main__':
 a=argparse.ArgumentParser();a.add_argument('relay',type=pathlib.Path,help='Path to an existing copy of lx04_relay.py. Uses a fake provider and loopback only.');asyncio.run(main(a.parse_args().relay))
