"""Bake the four sky sculptures from the black source sheet, like firmament_ivory."""
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from .common import ASSETS, PREVIEWS, save_png, write_json


def build():
    env = ASSETS/'textures/environment'
    sheet = Image.open(Path(__file__).with_name('sky_monuments.png')).convert('RGB')
    board = Image.new('RGB',(1024,1024))
    for i,name in enumerate(('treasury','banquet','garden','slumber')):
        x,y = i%2*512,i//2*512
        rgb = sheet.crop((x,y,x+512,y+512))
        light = np.asarray(rgb).max(axis=2).astype(float)
        alpha = Image.fromarray(np.uint8(np.clip((light-6)*16,0,255)))
        if name=='banquet':
            # The abyss must stay opaque even where the throat reaches pure black.
            ImageDraw.Draw(alpha).ellipse((95,95,415,410),255)
        rgb.putalpha(alpha)
        relief = Image.new('RGBA',(512,512))
        relief.alpha_composite(rgb.resize((484,484), Image.Resampling.LANCZOS),(14,14))
        path=env/(name+'_monument.png')
        save_png(relief,path)
        write_json(path.with_suffix('.png.mcmeta'),{'texture':{'blur':True,'clamp':True}})
        sky=Image.open(env/(name+'_sky.png')).convert('RGB')
        if i==0: sky=Image.fromarray(np.roll(np.asarray(sky),sky.width//2,axis=1))
        sky=sky.resize((2048,1024)).crop((768,48,1280,560))
        sky.paste(relief,(0,0),relief)
        board.paste(sky,(x,y))
        if not i: save_png(sky,PREVIEWS/'treasury_sky.png')
    save_png(board,PREVIEWS/'sky_monuments.png')
