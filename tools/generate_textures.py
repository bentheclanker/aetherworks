"""Runs every script in tools/textures. Each one defines generate(). Usage: python tools/generate_textures.py [name ...]"""
import importlib, os, sys
here = os.path.dirname(os.path.abspath(__file__))
sys.path[:0] = [here, os.path.join(here, 'textures')]
sys.dont_write_bytecode = True
names = sys.argv[1:] or sorted(f[:-3] for f in os.listdir(os.path.join(here, 'textures')) if f.endswith('.py'))
for n in names:
    importlib.import_module(n).generate()
    print('generated', n)
