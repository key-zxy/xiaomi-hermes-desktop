"""Pinned entry point for the independently tested native candidate."""
import os, runpy, sys
from pathlib import Path
base=Path(__file__).resolve().parent
hermes_home=Path(os.environ["HERMES_HOME"]).resolve()
sys.path[:0]=[str(base),str(hermes_home/"hermes-agent")]
os.environ["PYTHONPATH"]=os.pathsep.join([str(base),str(hermes_home/"hermes-agent")])
os.environ["LX04_NATIVE_VOICE"]="1"
runpy.run_path(str(base/"lx04_relay.py"),run_name="__main__")
